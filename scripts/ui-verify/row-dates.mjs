// row-dates.mjs (issue 137, design-system section 4, `rowDates` in design-tokens-v1.json): what a
// date says decides where it sits. A day stays beside the title; a day with a time and a time block
// go to the start of the line under it, whatever the title's length. Throwaway project "RDPV list"
// with `RDPV ` tasks, deleted at the end (also one an earlier run left behind).
//
//   A. In a project, each row's date is on its side, and a date below starts where the title starts.
//   B. The same in landscape, where every title fits on one line.
//   C. The same with the system font at 1.3.
//
//   node row-dates.mjs [--dark]
import * as d from './droid.mjs'
import { resolveToken } from './login.mjs'
import * as v from './nav.mjs'

d.setOutDir('row-dates')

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
// `date` matches the date's text in English; `below` is where it belongs.
const TASKS = [
  { title: 'RDPV Call Sam', start_date: at(0, 22, 0, 0), end_date: at(0, 22, 15, 0), date: /–/, below: true },
  { title: 'RDPV Mount some acoustic panels in here', due_date: at(0), priority: 3, date: /^Today$/, below: false },
  { title: 'RDPV Personally invite people to show', start_date: at(0, 18, 30, 0), end_date: at(0, 18, 45, 0), priority: 5, date: /–/, below: true },
  { title: 'RDPV Flights', due_date: at(1, 15, 0, 0), date: /^Tomorrow, /, below: true },
  { title: 'RDPV Lease', due_date: at(-2), date: /ago$|^Yesterday$/, below: false },
]

for (const old of items(await api('GET', 'projects?per_page=200'))) {
  if (old.title === PROJECT) await api('DELETE', `projects/${old.id}`)
}
const project = await api('POST', 'projects', { title: PROJECT })
try {
  for (const { date: _date, below: _below, ...task } of TASKS) await api('POST', `projects/${project.id}/tasks`, task)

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
  const lineOf = (nodes) => { const n = texts(nodes).find((x) => x.text === 'RDPV Lease'); return n ? n.y2 - n.y1 : 0 }

  /** Checks every row on screen: its date's side, and the text's start when it is below. */
  function checkRows(label, nodes, { needAll = true } = {}) {
    let seen = 0
    for (const task of TASKS) {
      const title = nodes.find((n) => n.text === task.title)
      if (!title) { if (needAll) check(false, `${label}: "${task.title}" is on screen`); continue }
      const next = texts(nodes).filter((n) => n.y1 > title.y1).sort((a, b) => a.y1 - b.y1)[0]
      const date = nodes.find((n) => n.text && task.date.test(n.text) && n.y2 > title.y1 && (!next || n.cy < next.y1))
      if (!date) { check(false, `${label}: "${task.title}" has its date on screen`); continue }
      seen++
      const below = date.y1 >= title.y1 + v.px(16)
      const where = `${date.text}: title ${title.x1},${title.y1}-${title.y2}, date ${date.x1},${date.y1}-${date.y2}`
      check(below === task.below, `${label}: "${task.title}" has its date ${task.below ? 'below' : 'beside'} the title`, where)
      if (task.below) check(Math.abs(date.x1 - title.x1) <= v.px(4) + 1, `${label}: the date starts where the title starts`, where)
    }
    check(seen > 0, `${label}: rows were read`)
  }

  if (process.argv.includes('--dark')) d.night(true)
  d.stop()
  await v.launch(5000)
  await v.denyPermissionPrompt()
  await d.sleep(4000)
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
    checkRows('B', nodes, { needAll: false })
  })
  d.sh('settings put system user_rotation 0')
  await step('C', async () => {
    d.fontScale(1.3)
    const nodes = await settled('C', (all) => lineOf(all) > normalLine * 1.15)
    d.shot('C-font-1.3')
    checkRows('C', nodes)
  })
} finally {
  d.sh('settings put system user_rotation 0')
  d.resetDevice()
  await api('DELETE', `projects/${project.id}`).catch(() => {})
}

console.log(failures ? `${failures} check(s) failed` : 'all checks passed')
process.exit(failures ? 1 : 0)
