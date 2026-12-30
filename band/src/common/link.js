// Связь с телефоном: браслет ↔ Gadgetbridge ↔ приложение BandReply. Доставка не гарантирована,
// поэтому приветствие повторяется, пока не придёт список, а ответ, пока не придёт подтверждение.
import interconnect from '@system.interconnect'

let conn = null
let tell = null
let timers = {}

const stop = name => { if (timers[name]) { clearTimeout(timers[name]); timers[name] = null } }
const later = (name, ms, f) => { stop(name); timers[name] = setTimeout(() => { timers[name] = null; f() }, ms) }

function push(o) {
  try { conn.send({ data: o, success: () => {}, fail: () => {} }) } catch (e) {}
}

function got(d) {
  let m = d && d.data !== undefined ? d.data : d
  try { if (typeof m === 'string') m = JSON.parse(m) } catch (e) { return }
  if (m && typeof m === 'object' && tell) tell(m)
}

// on(m) получает сообщения телефона, а ещё { t: 'none' }, если связи нет совсем.
export function open(on) {
  tell = on
  try {
    const x = interconnect.instance ? interconnect : interconnect.default
    conn = x.instance()
    conn.onmessage = got
    conn.onopen = () => { if (timers.hi) hello(0) }
  } catch (e) { conn = null }
  if (!conn) { on({ t: 'none' }); return }
  hello(0)
}

const WAIT = [500, 900, 1500, 3000, 3000, 3000]
// Первый ответ телефона может занять секунды: приложение там сначала просыпается.
export function hello(n) {
  if (!conn) { if (tell) tell({ t: 'none' }); return }
  if (n >= WAIT.length) { stop('hi'); if (tell) tell({ t: 'none' }); return }
  later('hi', WAIT[n], () => hello(n + 1))
  push({ t: 'hi' })
}
export function heard() { stop('hi') }

// Номер n один на все повторы: телефон по нему видит, что это тот же самый ответ, и второй раз не отправит.
export function reply(id, n, text, at) {
  if (!conn) { if (tell) tell({ t: 'late', n: n }); return }
  let k = 0
  const go = () => {
    if (k === 3) { if (tell) tell({ t: 'late', n: n }); return }
    k++
    later('send', 3000, go)
    push({ t: 'send', id: id, n: n, text: text, at: at })
  }
  go()
}
// Убрали из списка на браслете: телефон забывает сообщение и снимает его уведомление.
export function drop(id) { if (conn) push({ t: 'drop', id: id }) }
export function answered() { stop('send') }

export function close() {
  for (const k in timers) stop(k)
  tell = null
}
