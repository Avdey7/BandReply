package com.avdey.bandreply;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CodesTest {
    @Test public void codesStayOnThePhone() {
        for (String s : new String[] {"Your verification code is 482913", "G-482913 is your Google verification code.", "Код подтверждения: 4829", "Никому не сообщайте код 48-29-13",
            "Use 123 456 to sign in", "Ваш пароль для входа 99321", "OTP 7712 valid for 5 min", "Bank: one-time passcode 884201"}) assertTrue(s, Codes.secret(s));
    }
    @Test public void ordinaryMessagesPass() {
        for (String s : new String[] {"Буду через 10 минут", "Call me at 7", "Встречаемся в 18:30", "Dinner was $1250.50", "What's the code?", "Код от двери забыл",
            "Happy 2027!", "Репетиция 12.01 в 19:00", null}) assertFalse(String.valueOf(s), Codes.secret(s));
    }
}
