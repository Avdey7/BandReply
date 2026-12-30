// Декодер свайпа для медленного процессора: пути слов посчитаны заранее (gen3.py),
// а расстояния до точек жеста берутся из маленьких таблиц.
const M = 10
const REC = 10
const REACH2 = 62 * 62
export const KH = 316 / 6
// Шесть строк: пары одного ряда стоят ближе друг к другу, между рядами зазор.
const YS = [27, 75, 132, 180, 237, 285]
const LANGS = {
  ru: { rows: ['йцукенгшщзх', 'фывапролджэ', 'ячсмитьбю'], offs: [0, 0, 1], kw: 198 / 11, size: 44, box: 38, vowels: 'аеиоуыэюя',
    abc: 'абвгдежзийклмнопрстуфхцчшщъыьэюя', code: 'abcdefghijklmnopqrstuvwxyzABCDEF' },
  en: { rows: ['qwertyuiop', 'asdfghjkl', 'zxcvbnm'], offs: [0, 0.5, 1.5], kw: 198 / 10, size: 47, box: 46, vowels: 'aeiou',
    abc: 'abcdefghijklmnopqrstuvwxyz', code: 'abcdefghijklmnopqrstuvwxyz' }
}
// В словаре апострофов нет, возвращаем их при выводе.
const FIX = { im: "I'm", ill: "I'll", ive: "I've", id: "I'd", dont: "don't", cant: "can't", wont: "won't", didnt: "didn't", doesnt: "doesn't",
  isnt: "isn't", wasnt: "wasn't", arent: "aren't", couldnt: "couldn't", wouldnt: "wouldn't", shouldnt: "shouldn't", havent: "haven't",
  hasnt: "hasn't", thats: "that's", whats: "what's", hows: "how's", wheres: "where's", theres: "there's", heres: "here's", youre: "you're",
  youll: "you'll", youve: "you've", theyre: "they're", lets: "let's", i: 'I' }

const ready = {}
export function layout(lang) {
  if (ready[lang]) return ready[lang]
  const L = LANGS[lang]
  const keys = []
  const grid = []
  const pos = {}
  L.rows.forEach((row, y) => {
    for (let i = 0; i < row.length; i++) {
      const col = i + L.offs[y]
      const line = y * 2 + ((col % 1 ? i : col) % 2)
      const k = { c: row[i], x: 7 + (col + 0.5) * L.kw, y: YS[line], vowel: L.vowels.indexOf(row[i]) >= 0 }
      keys.push(k)
      if (!grid[line]) grid[line] = []
      grid[line].push(k)
      pos[L.code[L.abc.indexOf(row[i])]] = k
    }
  })
  if (lang === 'ru') pos[L.code[L.abc.indexOf('ъ')]] = pos[L.code[L.abc.indexOf('ь')]]
  ready[lang] = { keys: keys, grid: grid, pos: pos, dict: null, abc: L.abc, code: L.code, size: L.size, box: L.box, own: {} }
  return ready[lang]
}

// Словарь лежит отдельным файлом common/ru.txt или en.txt (wordfreq, CC BY-SA 4.0): запуску приложения он не нужен.
// Строка: первая и последняя буква, записи (частота, длина пути, 8 точек), табуляция, середины слов.
export function known(lang) { return !!layout(lang).dict }
export function unpack(lang, text) {
  const d = {}
  const rows = text.split('\n')
  for (let i = 0; i < rows.length; i++) {
    const t = rows[i].indexOf('\t')
    if (t > 0) d[rows[i].slice(0, 2)] = [rows[i].slice(2, t), rows[i].slice(t + 1)]
  }
  layout(lang).dict = d
}

export function plain(word) {
  return word.toLowerCase().replace(/ё/g, 'е').replace(/['.,?!]/g, '')
}
export function pretty(word, lang) {
  return lang === 'en' && FIX[word] ? FIX[word] : word
}

function resample(p) {
  let len = 0
  const seg = []
  for (let i = 1; i < p.length; i++) {
    const dx = p[i].x - p[i - 1].x
    const dy = p[i].y - p[i - 1].y
    const d = Math.sqrt(dx * dx + dy * dy)
    seg.push(d)
    len += d
  }
  const out = []
  let j = 0
  let done = 0
  for (let i = 0; i < M; i++) {
    const t = (len * i) / (M - 1)
    while (j < seg.length - 1 && done + seg[j] < t) done += seg[j++]
    const f = seg[j] ? Math.min(1, (t - done) / seg[j]) : 0
    const a = p[j]
    const b = p[j + 1] || a
    out.push({ x: a.x + (b.x - a.x) * f, y: a.y + (b.y - a.y) * f })
  }
  return { q: out, len: len }
}

// Слова пользователя: { слово: сколько раз отправлено }. Та же запись, что делает gen3.py.
export function learn(lang, words) {
  const L = layout(lang)
  L.own = {}
  for (const word in words) {
    let code = ''
    const pts = []
    for (let i = 0; i < word.length; i++) {
      const c = L.code[L.abc.indexOf(word[i])]
      if (!c) { code = ''; break }
      code += c
      if (pts[pts.length - 1] !== L.pos[c]) pts.push(L.pos[c])
    }
    if (code.length < 2 || pts.length < 2) continue
    const r = resample(pts)
    let rec = String.fromCharCode(48 + Math.min(10, 5 + words[word]), 35 + Math.min(90, Math.round(r.len / 16)))
    for (let i = 1; i < M - 1; i++) {
      let y = 0
      for (let k = 1; k < 6; k++) if (Math.abs(YS[k] - r.q[i].y) < Math.abs(YS[y] - r.q[i].y)) y = k
      rec += String.fromCharCode(35 + Math.min(13, Math.floor(r.q[i].x / 15.2)) + 14 * y)
    }
    const key = code[0] + code[code.length - 1]
    const e = L.own[key] || (L.own[key] = ['', ''])
    e[1] += (e[0] ? ' ' : '') + code.slice(1, -1)
    e[0] += rec
  }
}

function near(pos, p) {
  const out = []
  for (const c in pos) {
    const dx = pos[c].x - p.x
    const dy = pos[c].y - p.y
    const d = dx * dx + dy * dy
    if (d < REACH2) out.push({ c: c, d: d })
  }
  return out
}

export function decode(lang, path) {
  const L = layout(lang)
  const g = resample(path)
  const lo = 35 + Math.floor((g.len - (90 + 0.35 * g.len)) / 16)
  const hi = 35 + Math.ceil((g.len + 90 + 0.35 * g.len) / 16)
  // Цена каждой из 84 клеток для точки жеста i: одна таблица на весь жест.
  const table = []
  for (let i = 1; i < M - 1; i++) {
    const p = g.q[i]
    const xs = []
    for (let x = 0; x < 14; x++) { const d = (x + 0.5) * 15.2 - p.x; xs.push(d * d) }
    for (let y = 0; y < 6; y++) {
      const d = (YS[y] - p.y) * 0.8
      const dd = d * d
      for (let x = 0; x < 14; x++) table.push(xs[x] + dd)
    }
  }
  const starts = near(L.pos, path[0])
  const ends = near(L.pos, path[path.length - 1])
  const scale = 1 / (M * 162)
  const best = [] // до четырёх лучших: своё слово может совпасть со словарным
  let worst = 1e9
  for (let a = 0; a < starts.length; a++) {
    for (let b = 0; b < ends.length; b++) {
      const key = starts[a].c + ends[b].c
      const base = (starts[a].d + ends[b].d) * (0.25 * M + 1)
      for (let src = 0; src < 2; src++) {
        const entry = src ? L.own[key] : L.dict && L.dict[key]
        if (!entry) continue
        const geo = entry[0]
        for (let r = 0; r < geo.length; r += REC) {
          const len = geo.charCodeAt(r + 1)
          if (len < lo || len > hi) continue
          const bonus = 0.43 * geo.charCodeAt(r)
          const limit = (worst + bonus) / scale
          let sum = base
          let off = -35
          for (let k = r + 2; k < r + REC; k++) {
            sum += table[off + geo.charCodeAt(k)]
            if (sum > limit) break
            off += 84
          }
          if (sum > limit) continue
          let at = best.length
          const cost = sum * scale - bonus
          while (at > 0 && best[at - 1].cost > cost) at--
          best.splice(at, 0, { cost: cost, key: key, entry: entry, n: r / REC })
          if (best.length > 4) best.pop()
          if (best.length === 4) worst = best[3].cost
        }
      }
    }
  }
  const words = []
  for (let i = 0; i < best.length; i++) {
    const w = best[i].key[0] + best[i].entry[1].split(' ')[best[i].n] + best[i].key[1]
    let s = ''
    for (let k = 0; k < w.length; k++) s += L.abc[L.code.indexOf(w[k])]
    if (words.indexOf(s) < 0 && words.length < 3) words.push(s)
  }
  return words
}
