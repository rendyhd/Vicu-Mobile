// row-dates.mjs (issues 137 and 144, design-system sections 3 and 4, `rowDates` and `priority` in
// design-tokens-v1.json): a row's date is always right aligned, on the title's last line, or on the
// line under it when it does not fit there; the priority dot has a place of its own after it, so it
// never moves a date. Throwaway project "RDPV list" with `RDPV ` tasks, deleted at the end (also one
// an earlier run left behind). --comfortable sets Task rows to Comfortable and back to Compact at the end.
//
//   A. In a project: every date ends at the same distance from the edge, and the dots at theirs; a
//      date beside the title leaves it room; one that would fit there is not under it.
//   B. The same in landscape, where every title fits on one line, so every date is beside it.
//   C. The same with the system font at 1.3.
//
//   node row-dates.mjs [--comfortable] [--dark] [--out NAME]
import * as d from './droid.mjs'
import { resolveToken } from './login.mjs'
import * as v from './nav.mjs'

const named = process.argv.indexOf('--out')
d.setOutDir(named > 0 ? process.argv[named + 1] : 'row-dates')

const API = 'http://localhost:3456/api/v2'
const TOKEN = resolveToken()
if (!TOKEN) throw new Error('no API token: run the seed script in the vicu repo first')

let failures = 0
function check(ok, what, detail = '') {
  console.log(`${ok ? 'PASS' : 'FAIL'} ${what}${detail ? `  (${detail})` : ''}`)
  if (!ok) failures++
}

async function step(name, fn) {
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

/** A local wall-clock time `days` from today; without one, the way a date-only due date is stored. */
function at(days, hh = 23, mm = 59, ss = 59) {
  const date = new Date()
  date.setDate(date.getDate() + days)
  date.setHours(hh, mm, ss, 0)
  return date.toISOString().replace('.000Z', 'Z')
}

const PROJECT = 'RDPV list'
const LEASE = 'RDPV Send the signed lease back to the landlord and ask when the deposit comes back'
// `date` matches the date's text in English; a `short` one is on the title's line in Compact, whatever the title.
const TASKS = [
  { title: 'RDPV Call Sam', start_date: at(0, 22, 0, 0), end_date: at(0, 22, 15, 0), date: /\d–\d|[AP]M–/ },
  { title: 'RDPV Mount some acoustic panels in here', due_date: at(0), priority: 3, date: /^Today$/, short: true },
  { title: 'RDPV Personally invite people to show', start_date: at(0, 18, 30, 0), end_date: at(0, 18, 45, 0), priority: 5, date: /\d–\d|[AP]M–/ },
  { title: 'RDPV Flights', due_date: at(1, 15, 0, 0), priority: 1, reminders: [{ reminder: at(1, 12, 0, 0) }], date: /^Tomorrow, / },
  { title: LEASE, due_date: at(-2), priority: 2, date: /ago$|^Yesterday$/, short: true },
  { title: 'RDPV Water', due_date: at(0), date: /^Today$/, short: true },
]
const DOTS = { 1: 'Low priority', 2: 'Medium priority', 3: 'High priority', 5: 'Do now priority' }

for (const old of items(await api('GET', 'projects?per_page=200'))) {
  if (old.title === PROJECT) await api('DELETE', `projects/${old.id}`)
}
const project = await api('POST', 'projects', { title: PROJECT })
try {
  for (const { date: _date, short: _short, ...task } of TASKS) await api('POST', `projects/${project.id}/tasks`, task)

  /** Settings, General, Task rows. */
  async function density(name) {
    await v.drawer('Settings', 3000)
    const { n } = await v.scrollFind((x) => x.text === name, name, 0.6)
    await d.tap(n.cx, n.cy, 900)
    d.back()
    await d.sleep(1500)
  }
  const COMFORTABLE = process.argv.includes('--comfortable')

  const texts = (nodes) => nodes.filter((n) => n.text?.startsWith('RDPV ') && n.text !== PROJECT)
  /** The screen once it shows rows that stand still and satisfy `ready` (a busy computer needs time). */
  async function settled(label, ready = () => true) {
    let before = ''
    for (let i = 0; i < 20; i++) {
      await d.sleep(2000)
      const nodes = d.dump()
      const now = JSON.stringify(texts(nodes).map((n) => [n.text, n.x1, n.y1, n.x2, n.y2]))
      if (texts(nodes).length > 0 && now === before && ready(nodes)) {
        await d.sleep(1500) // the screen's fade is not in the dump
        return nodes
      }
      before = now
    }
    throw new Error(`${label}: the screen did not settle`)
  }
  const lineOf = (nodes) => { const n = texts(nodes).find((x) => x.text === 'RDPV Water'); return n ? n.y2 - n.y1 : 0 }

  /** Checks every row on screen: where its date and its dot end, and the line its date is on. */
  function checkRows(label, nodes, { needAll = true, wide = false } = {}) {
    const edge = Math.max(...nodes.map((n) => n.x2))
    const line = lineOf(nodes)
    const ends = []
    const dots = []
    for (const task of TASKS) {
      const title = nodes.find((n) => n.text === task.title)
      if (!title) { if (needAll) check(false, `${label}: "${task.title}" is on screen`); continue }
      const next = texts(nodes).filter((n) => n.y1 > title.y1).sort((a, b) => a.y1 - b.y1)[0]
      const inRow = (n) => n.cy > title.y1 && (!next || n.cy < next.y1 - v.px(4))
      const date = nodes.find((n) => n.text && task.date.test(n.text) && inRow(n))
      if (!date) { check(false, `${label}: "${task.title}" has its date on screen`); continue }
      const where = `${date.text}: title ${title.x1},${title.y1}-${title.x2},${title.y2}, date ${date.x1},${date.y1}-${date.x2},${date.y2}`
      // The + button covers the end of a row near the bottom: what is cut off there says nothing.
      if (date.h < line * 0.6) continue
      ends.push(edge - date.x2)
      const under = date.cy > title.y2
      const lines = Math.round((title.y2 - title.y1) / line)
      // The date is level with the title's last line, or under the title.
      check(under || Math.abs(date.cy - (title.y2 - line / 2)) <= v.px(3), `${label}: "${task.title.slice(0, 24)}" has its date on the last line of the title or under it`, where)
      if (wide) check(!under, `${label}: "${task.title.slice(0, 24)}" has its date beside the title`, where)
      // A title of one line is as wide as its text, so there it can be seen whether the date had room.
      if (under && lines === 1) check(title.x2 + v.px(6) + (date.x2 - date.x1) > date.x2 - v.px(2), `${label}: the date had no room beside the title`, where)
      if (!under && lines === 1) check(date.x1 >= title.x2, `${label}: the date is not over the title`, where)
      const dot = nodes.find((n) => n['content-desc'] === DOTS[task.priority] && inRow(n))
      if (task.priority) {
        check(!!dot && Math.abs(dot.cy - date.cy) <= v.px(2), `${label}: the dot is on the line of the date`, dot ? `${dot.cy} and ${date.cy}` : 'no dot')
        if (dot) dots.push(edge - dot.cx)
      }
    }
    const same = (values) => values.length > 1 && Math.max(...values) - Math.min(...values) <= 2
    check(same(ends), `${label}: every date ends at the same place`, ends.join(', '))
    check(same(dots), `${label}: every dot is in the same place`, dots.join(', '))
  }

  if (process.argv.includes('--dark')) d.night(true)
  d.stop()
  await v.launch(5000)
  await v.denyPermissionPrompt()
  await d.sleep(4000)
  if (COMFORTABLE) await density('Comfortable')
  // The projects section of the drawer is remembered as folded: open it when the project is not there.
  await v.drawer(PROJECT, 4000).catch(async () => {
    await v.openDrawer()
    const { n } = await v.scrollFind((x) => x.text === 'PROJECTS', 'PROJECTS header')
    await d.tap(n.cx, n.cy, 900)
    const found = await v.scrollFind((x) => x.text === PROJECT, PROJECT)
    await d.tap(found.n.cx, found.n.cy, 4000)
  })

  let normalLine = 0
  await step('A', async () => {
    const nodes = await settled('A')
    normalLine = lineOf(nodes)
    d.shot('A-project')
    checkRows('A', nodes)
  })
  await step('B', async () => {
    d.sh('settings put system accelerometer_rotation 0')
    d.sh('settings put system user_rotation 1')
    const nodes = await settled('B', (all) => Math.max(...all.map((n) => n.x2)) > Math.max(...all.map((n) => n.y2)))
    d.shot('B-landscape')
    checkRows('B', nodes, { needAll: false, wide: true })
  })
  d.sh('settings put system user_rotation 0')
  await step('C', async () => {
    d.fontScale(1.3)
    const nodes = await settled('C', (all) => lineOf(all) > normalLine * 1.15)
    d.shot('C-font-1.3')
    checkRows('C', nodes)
  })
  d.fontScale(1)
  if (COMFORTABLE) await step('Compact', async () => { await settled('Compact'); await density('Compact') })
} finally {
  d.sh('settings put system user_rotation 0')
  d.resetDevice()
  await api('DELETE', `projects/${project.id}`).catch(() => {})
}

console.log(failures ? `${failures} check(s) failed` : 'all checks passed')
process.exit(failures ? 1 : 0)
