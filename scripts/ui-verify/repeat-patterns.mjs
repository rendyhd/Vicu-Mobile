// repeat-patterns.mjs: repeats on set days (contract section 27). Throwaway project "RPTV list" with
// `RPTV ` tasks, deleted at the end (also one an earlier run left behind).
//
//   A. Quick add: "every last working day" shows the chip, gives the due date, and the pattern is
//      on the server beside Vikunja's monthly repeat.
//   B. The editor's picker: the quick list in order, "Every weekday" from it.
//   C. The Custom screen: weekdays, the three month tabs, the next dates, "First Monday" saved with
//      the due date moved to it.
//   D. Completing the task sets the next last working day, and the pattern stays.
//   E. A plain repeat picked over a pattern resets the entry.
//
//   node repeat-patterns.mjs [--only A,B,...] [--dark]
import * as d from './droid.mjs'
import { audit } from './a11y.mjs'
import { resolveToken } from './login.mjs'
import * as v from './nav.mjs'

d.setOutDir('repeat-patterns')

const API = 'http://localhost:3456/api/v2'
const TOKEN = resolveToken()
if (!TOKEN) throw new Error('no API token: run the seed script in the vicu repo first')
const onlyAt = process.argv.indexOf('--only')
const ONLY = onlyAt > 0 ? process.argv[onlyAt + 1].split(',') : null
const DARK = process.argv.includes('--dark')

let failures = 0
function check(ok, what, detail = '') {
  console.log(`${ok ? 'PASS' : 'FAIL'} ${what}${detail ? `  (${detail})` : ''}`)
  if (!ok) failures++
}
async function step(name, fn) {
  if (ONLY && !ONLY.includes(name)) return
  try {
    await fn()
  } catch (e) {
    failures++
    console.log(`FAIL ${name}: ${e.message}`)
    try { d.shot(`error-${name}`) } catch { /* ignore */ }
  }
}

async function api(method, path, body) {
  const response = await fetch(`${API}/${path}`, {
    method,
    headers: { Authorization: `Bearer ${TOKEN}`, ...(body ? { 'Content-Type': 'application/json' } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  })
  if (!response.ok) throw new Error(`${method} ${path}: ${response.status}`)
  const text = await response.text()
  return text ? JSON.parse(text) : null
}
const items = (answer) => (Array.isArray(answer) ? answer : answer?.items ?? [])

/** The pattern the server's preferences carrier holds for a task, null for none. */
async function patternOf(id) {
  for (const task of items(await api('GET', 'tasks?per_page=50&q=vicu-prefs'))) {
    const m = /<!--\s*vicu-prefs:v1:([A-Za-z0-9_-]+={0,2})\s*-->/.exec(task.description ?? '')
    if (!m) continue
    const entry = JSON.parse(Buffer.from(m[1], 'base64url').toString('utf8')).entries?.[`repeat_pattern.${id}`]
    if (entry) return entry.value ?? null
  }
  return null
}

async function until(read, pred, ms = 45000) {
  const end = Date.now() + ms
  for (;;) {
    const value = await read()
    if (pred(value) || Date.now() > end) return value
    await d.sleep(1500)
  }
}

// ---- days, counted here and not by the app -------------------------------------------------------

const now = new Date()
const local = (date) => `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
const dueDay = (task) => local(new Date(task.due_date))
function lastWorking(year, month) {
  const day = new Date(year, month + 1, 0)
  while (day.getDay() === 0 || day.getDay() === 6) day.setDate(day.getDate() - 1)
  return local(day)
}
function nextLastWorking(from) {
  const here = lastWorking(from.getFullYear(), from.getMonth())
  return here >= local(from) ? here : lastWorking(from.getFullYear(), from.getMonth() + 1)
}
function firstMonday(from) {
  for (const day = new Date(from); ; day.setDate(day.getDate() + 1)) {
    if (day.getDay() === 1 && day.getDate() <= 7) return local(day)
  }
}
function dayEnd(days) {
  const date = new Date()
  date.setDate(date.getDate() + days)
  date.setHours(23, 59, 59, 0)
  return date.toISOString().replace('.000Z', 'Z')
}

const PROJECT = 'RPTV list'
for (const old of items(await api('GET', 'projects?per_page=200'))) {
  if (old.title === PROJECT) await api('DELETE', `projects/${old.id}`)
}
const project = await api('POST', 'projects', { title: PROJECT })
const tasks = async () => items(await api('GET', `projects/${project.id}/tasks?per_page=100`))
const task = async (title) => (await tasks()).find((t) => t.title === title)

const texts = (nodes = d.dump()) => nodes.map((n) => n.text).filter(Boolean)
async function waitFor(pred, label, ms = 12000) {
  const end = Date.now() + ms
  for (;;) {
    const n = d.dump().find(pred)
    if (n) return n
    if (Date.now() > end) throw new Error(`not on screen: ${label}`)
    await d.sleep(500)
  }
}
const tapNode = (n, wait = 900) => d.tap(n.cx, n.cy, wait)
async function openRow(title) {
  await tapNode(await waitFor((n) => n.text === title, title), 2200)
}
function a11y(name) {
  const found = audit(d.dump())
  check(found.length === 0, `${name}: accessibility`, found.map((f) => `${f.rule} ${f.label ?? f.desc ?? f.text ?? ''}`).slice(0, 6).join('; '))
}
/** Opens the repeat picker from the editor's chip that says `chip`. */
async function openPicker(chip) {
  const n = await waitFor((x) => x.text === chip && x.cy > v.px(80), `${chip} chip`)
  await tapNode(n, 1800)
}

try {
  await api('POST', `projects/${project.id}/tasks`, { title: 'RPTV stand-up', due_date: dayEnd(0) })
  await api('POST', `projects/${project.id}/tasks`, { title: 'RPTV one to one', due_date: dayEnd(0) })
  if (DARK) d.night(true)
  d.stop()
  await v.launch(5000)
  await v.denyPermissionPrompt()
  await d.sleep(4000)
  await v.drawer(PROJECT, 4000).catch(async () => {
    await v.openDrawer()
    const { n } = await v.scrollFind((x) => x.text === 'PROJECTS', 'PROJECTS header')
    await d.tap(n.cx, n.cy, 900)
    const found = await v.scrollFind((x) => x.text === PROJECT, PROJECT)
    await d.tap(found.n.cx, found.n.cy, 4000)
  })

  await step('A', async () => {
    await d.tapDesc('New task', { wait: 1800 })
    await d.clearField()
    await d.typeSlow('RPTV expenses every last working day')
    await d.sleep(1200)
    d.shot('A-quick-add')
    const when = await waitFor((n) => n['content-desc'] === 'Save task', 'Save task')
    const chips = when.cy - v.px(52)
    await d.swipe(v.sc.width * 0.85 | 0, chips, v.sc.width * 0.1 | 0, chips, 400, 900)
    d.shot('A-quick-add-chips')
    check(texts().some((t) => t.includes('Last working day')), 'A: the chip names the repeat')
    await d.tapDesc('Save task', { wait: 2500 })
    const made = await until(() => task('RPTV expenses'), Boolean)
    check(!!made, 'A: the task is made with a clean title')
    check(made.repeat_mode === 1 && made.repeat_after === 0, "A: Vikunja's own repeat is monthly", `${made.repeat_after}/${made.repeat_mode}`)
    check(dueDay(made) === nextLastWorking(now), 'A: due on the last working day', dueDay(made))
    const pattern = await until(() => patternOf(made.id), Boolean)
    check(pattern?.kind === 'monthly-working' && pattern.day === -1, 'A: the pattern is on the server', JSON.stringify(pattern))
    if (!d.hasText(PROJECT)) await d.back()
    await d.sleep(800)
    if (!d.hasText(PROJECT)) await d.back()
  })

  await step('B', async () => {
    await openRow('RPTV stand-up')
    await openPicker('Repeat')
    const shown = texts()
    const order = ['Daily', 'Every weekday', 'Weekly', 'Monthly', 'Last working day', 'Yearly', 'Custom…'].map((t) => shown.indexOf(t))
    check(order.every((at, i) => at >= 0 && (i === 0 || at > order[i - 1])), 'B: the quick list in order', shown.join(' | '))
    d.shot('B-quick-list')
    a11y('B')
    await d.tapText('Every weekday', { wait: 1500 })
    check(texts().includes('Weekdays'), 'B: the editor says Weekdays')
    d.shot('B-editor')
    const made = await until(() => task('RPTV stand-up'), (t) => t.repeat_after === 86400)
    check(made.repeat_after === 86400 && made.repeat_mode === 0, "B: Vikunja's own repeat is daily")
    const pattern = await until(() => patternOf(made.id), Boolean)
    check(pattern?.kind === 'weekly' && pattern.days.join() === '1,2,3,4,5', 'B: the pattern is on the server', JSON.stringify(pattern))
    await v.home().catch(() => {})
    await v.drawer(PROJECT, 2500)
  })

  await step('C', async () => {
    await openRow('RPTV one to one')
    await openPicker('Repeat')
    await d.tapText('Custom…', { wait: 1500 })
    d.shot('C-week')
    a11y('C week')
    await d.tapText('Weekdays', { wait: 900 })
    check(texts().includes('Repeats every weekday'), 'C: Weekdays picks the working week')
    d.shot('C-weekdays')
    await d.tapText('Month', { wait: 900 })
    d.shot('C-month-date')
    a11y('C month date')
    await d.tapText('Working day', { wait: 900 })
    d.shot('C-month-working')
    check(texts().includes('Repeats every month on the last working day'), 'C: the sentence for the last working day')
    await d.tapText('Day of week', { wait: 900 })
    await d.tapText('First', { wait: 600 })
    await d.tapDesc('Monday', { wait: 900 })
    d.shot('C-month-weekday')
    a11y('C month weekday')
    check(texts().includes('Repeats every month on the first Monday'), 'C: the sentence for the first Monday')
    check(texts().some((t) => t.startsWith('Next: ')), 'C: the next dates', texts().find((t) => t.startsWith('Next: ')))
    check(texts().some((t) => t.startsWith('The due date moves to ')), 'C: where the due date goes', texts().find((t) => t.startsWith('The due')))
    await d.tapText('Save', { wait: 1800 })
    check(texts().includes('First Monday'), 'C: the editor says First Monday')
    const made = await until(() => task('RPTV one to one'), (t) => t.repeat_mode === 1)
    check(dueDay(made) === firstMonday(now), 'C: the due date is the first Monday', dueDay(made))
    const pattern = await until(() => patternOf(made.id), Boolean)
    check(pattern?.kind === 'monthly-weekday' && pattern.week === 1 && pattern.weekday === 1, 'C: the pattern is on the server', JSON.stringify(pattern))
    await openPicker('First Monday')
    d.shot('C-again')
    await d.back()
    await v.home().catch(() => {})
    await v.drawer(PROJECT, 2500)
  })

  await step('D', async () => {
    const before = await task('RPTV expenses')
    const row = await waitFor((n) => n.text === 'RPTV expenses', 'the expenses row')
    const box = d.dump().find((n) => n.checkable === 'true' && Math.abs(n.cy - row.cy) < v.px(30)) ?? { cx: v.px(28), cy: row.cy }
    await tapNode(box, 1500)
    const after = await until(() => task('RPTV expenses'), (t) => t.due_date !== before.due_date)
    const from = new Date(before.due_date)
    check(!after.done && dueDay(after) === lastWorking(from.getFullYear(), from.getMonth() + 1), 'D: due on the next last working day', dueDay(after))
    check((await patternOf(after.id))?.kind === 'monthly-working', 'D: the pattern stays')
    await d.sleep(6000)
    d.shot('D-list')
  })

  await step('E', async () => {
    await openRow('RPTV stand-up')
    await openPicker('Weekdays')
    d.shot('E-quick-list')
    await d.tapText('Daily', { wait: 1500 })
    const made = await task('RPTV stand-up')
    const pattern = await until(() => patternOf(made.id), (p) => p === null)
    check(pattern === null, 'E: a plain repeat resets the pattern')
  })
} finally {
  await api('DELETE', `projects/${project.id}`).catch(() => {})
  if (DARK) d.night(false)
}

console.log(failures ? `${failures} check(s) failed` : 'all checks passed')
process.exit(failures ? 1 : 0)
