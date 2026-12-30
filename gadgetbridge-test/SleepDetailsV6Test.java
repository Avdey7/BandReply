package nodomain.freeyourgadget.gadgetbridge.service.devices.xiaomi.activity.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Date;
import java.util.List;

import nodomain.freeyourgadget.gadgetbridge.devices.XiaomiSleepTimeSampleProvider;
import nodomain.freeyourgadget.gadgetbridge.devices.xiaomi.XiaomiSleepSessionProvider;
import nodomain.freeyourgadget.gadgetbridge.entities.XiaomiSleepTimeSample;
import nodomain.freeyourgadget.gadgetbridge.impl.GBDevice;
import nodomain.freeyourgadget.gadgetbridge.model.ActivityKind;
import nodomain.freeyourgadget.gadgetbridge.model.SleepSession;
import nodomain.freeyourgadget.gadgetbridge.model.SleepStage;
import nodomain.freeyourgadget.gadgetbridge.service.devices.xiaomi.activity.XiaomiActivityFileId;
import nodomain.freeyourgadget.gadgetbridge.service.devices.xiaomi.activity.XiaomiActivityParser;
import nodomain.freeyourgadget.gadgetbridge.test.TestBase;
import nodomain.freeyourgadget.gadgetbridge.util.CheckSums;

/** Made-up files in the layout described for the Smart Band 11 in issue 7375 and pull request 7438. */
public class SleepDetailsV6Test extends TestBase {
    private static final int BED = 1_798_600_200, MIN = 60;

    private static byte[] series(final int step, final int count, final int width) {
        final ByteBuffer b = ByteBuffer.allocate(8 + count * width).order(ByteOrder.LITTLE_ENDIAN);
        b.putShort((short) step).putShort((short) count).putInt(BED);
        for (int i = 0; i < count * width; i++) b.put((byte) (50 + i % 40));
        return b.array();
    }

    private static byte[] packet(final int type, final long ts, final int len, final byte[] body) {
        final ByteBuffer b = ByteBuffer.allocate(17 + body.length).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0xfffcfafb).put((byte) 17).putLong(ts).put((byte) 1).put((byte) type).put((byte) (len >> 8)).put((byte) len).put(body);
        return b.array();
    }

    /** light 60, deep 80, light 150, awake 14, REM 156: 460 minutes, 446 of them asleep (7 h 26 min). */
    private static byte[] stages() {
        final int[][] s = {{1, 60}, {2, 80}, {1, 150}, {0, 14}, {3, 156}};
        final ByteBuffer b = ByteBuffer.allocate(s.length * 2);
        for (final int[] x : s) b.putShort((short) (x[0] << 12 | x[1]));
        return b.array();
    }

    private static byte[] summary() {
        return ByteBuffer.allocate(13).put((byte) 0x51).putShort((short) 446).putShort((short) 14).putShort((short) 210)
                .putShort((short) 156).putShort((short) 80).put((byte) 0x14).put((byte) 0).array();
    }

    private static byte[] file(final XiaomiActivityFileId id, final int[] bitmap, final int inBed, final byte[]... series) throws Exception {
        final int wake = BED + 460 * MIN;
        final ByteArrayOutputStream o = new ByteArrayOutputStream();
        final ByteBuffer h = ByteBuffer.allocate(62).order(ByteOrder.LITTLE_ENDIAN);
        h.put(id.toBytes()).put((byte) 0);
        for (final int x : bitmap) h.put((byte) x);
        h.put((byte) 0).putInt(BED).putInt(wake).put((byte) 82).put(new byte[9]).putInt(inBed).putInt(wake);
        assertEquals(38, h.position());
        o.write(h.array());
        for (final byte[] x : series) o.write(x);
        o.write(packet(2, BED, 0x0102, new byte[0]));
        o.write(packet(1, BED * 1000L, 40, new byte[40]));
        o.write(packet(0x0b, BED, 0x7fff, new byte[0]));      // length bytes that are not a length
        o.write(packet(0x14, BED, 6, new byte[6]));
        o.write(packet(0x13, BED, 0x0900, new byte[0]));
        o.write(packet(16, wake, 13, summary()));
        o.write(packet(17, BED, 10, stages()));
        o.write(packet(0x0b, BED, 0x7fff, new byte[0]));
        final byte[] body = o.toByteArray();
        o.write(ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(CheckSums.getCRC32(body, 0, body.length)).array());
        return o.toByteArray();
    }

    private void check(final int[] bitmap, final int inBed, final byte[]... series) throws Exception {
        final GBDevice device = createDummyGDevice("00:11:22:33:44:55");
        final XiaomiActivityFileId id = new XiaomiActivityFileId(new Date(BED * 1000L), -20, 0, 8, 1, 6);
        final XiaomiActivityParser parser = XiaomiActivityParser.create(id);
        assertTrue(parser instanceof SleepDetailsParser);
        assertTrue(parser.parse(getContext(), device, id, file(id, bitmap, inBed, series)));

        final List<XiaomiSleepTimeSample> times = new XiaomiSleepTimeSampleProvider(device, daoSession).getAllSamples(0, Long.MAX_VALUE);
        assertEquals(1, times.size());
        final XiaomiSleepTimeSample t = times.get(0);
        assertEquals(BED * 1000L, t.getTimestamp());
        assertEquals(Long.valueOf((BED + 460L * MIN) * 1000L), t.getWakeupTime());
        assertEquals(Integer.valueOf(446), t.getTotalDuration());
        assertEquals(Integer.valueOf(80), t.getDeepSleepDuration());
        assertEquals(Integer.valueOf(156), t.getRemSleepDuration());
        if (inBed == 0) assertNull(t.getIntoBedTime());

        // What goes to Health Connect
        final List<SleepSession> nights = new XiaomiSleepSessionProvider(device, daoSession).getSleepSessions(BED - 3600, BED + 24 * 3600);
        assertEquals(1, nights.size());
        final List<SleepStage> s = nights.get(0).getStages();
        assertEquals(5, s.size());
        assertEquals(ActivityKind.LIGHT_SLEEP, s.get(0).getKind());
        assertEquals(ActivityKind.DEEP_SLEEP, s.get(1).getKind());
        assertEquals(ActivityKind.AWAKE_SLEEP, s.get(3).getKind());
        assertEquals(ActivityKind.REM_SLEEP, s.get(4).getKind());
        assertEquals((BED + 460L * MIN) * 1000L, nights.get(0).getEndTime());
    }

    @Test public void night() throws Exception {
        check(new int[]{0xdf, 0xff, 0xfc}, BED - 420, series(60, 460, 1), series(60, 460, 1), series(600, 46, 2));
    }

    @Test public void nap() throws Exception {
        check(new int[]{0xc0, 0xff, 0xfc}, 0, series(60, 460, 1), series(60, 460, 1), series(600, 46, 2));
    }

    @Test public void withoutHeartRateVariability() throws Exception {
        check(new int[]{0xdf, 0x00, 0x10}, BED - 420, series(60, 460, 1));
    }

    @Test public void withFourSeries() throws Exception {
        check(new int[]{0xdf, 0xff, 0xf4}, BED - 420, series(60, 460, 1), series(600, 46, 1), series(60, 460, 1), series(600, 46, 2));
    }
}
