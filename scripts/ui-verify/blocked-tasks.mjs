// blocked-tasks.mjs (issue 126 and Vicu#84, docs/cross-app-semantics-v1.md sections 3.2, 3.6 and
// 3.10, design-system section 4): blocked tasks and relations against the local server. Throwaway
// project "BLKV list" with `BLKV ` tasks, deleted at the end (also one an earlier run left behind),
// and the custom list "BLKV blocked".
//
//   A. Rows: a task with open blockers has the Blocked mark with their number (a done blocker does
//      not count); the others have none.
//   B. The editor: Relations by kind (Blocked by, Blocking, Related), a done blocker shown as done.
//   C. Add relation from the Blocked by group's +: the open tasks of the project, a task already
//      blocking and one that would close a loop listed but refused; picking one writes it to the
//      server, and the row's mark counts it.
//   D. Removing it again from the editor, on the server too.
//   E. A custom list on the project, sorted by due date: Blocked tasks Only and Hide, and Blockers
//      first moving the blockers above the task they block.
//
//   node blocked-tasks.mjs [--dark] [--out NAME]
import * as d from './droid.mjs'
import { resolveToken } from './login.mjs'
import * as v from './nav.mjs'
import { audit, printFindings } from './a11y.mjs'

const named = process.argv.indexOf('--out')
d.setOutDir(named > 0 ? process.argv[named + 1] : 'blocked-tasks')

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

/** The way a date-only due date `days` from today is stored. */
function due(days) {
  const date = new Date()
  date.setDate(date.getDate() + days)
  date.setHours(23, 59, 59, 0)
  return date.toISOString().replace('.000Z', 'Z')
}

const PROJECT = 'BLKV list'
const LIST = 'BLKV blocked'
const BUILD = 'BLKV Build workbench'
const PAINT = 'BLKV Paint shed'
const SWEEP = 'BLKV Sweep floor'
const WOOD = 'BLKV Order wood'
const SCREWS = 'BLKV Buy screws'
const SAND = 'BLKV Sand boards'
const MEASURE = 'BLKV Measure garage'
const TASKS = [
  { title: BUILD, due_date: due(0) },
  { title: PAINT, due_date: due(1) },
  { title: SWEEP, due_date: due(2) },
  { title: WOOD, due_date: due(3) },
  { title: SCREWS, due_date: due(4) },
  { title: SAND, due_date: due(5) },
  { title: MEASURE, done: true },
]

for (const old of items(await api('GET', 'projects?per_page=200'))) {
  if (old.title === PROJECT) await api('DELETE', `projects/${old.id}`)
}
const project = await api('POST', 'projects', { title: PROJECT })
const id = {}
let listMade = false
try {
  for (const task of TASKS) id[task.title] = (await api('POST', `projects/${project.id}/tasks`, task)).id
  const relate = (from, kind, to) => api('POST', `tasks/${id[from]}/relations`, { other_task_id: id[to], relation_kind: kind })
  await relate(BUILD, 'blocked', WOOD)
  await relate(BUILD, 'blocked', SCREWS)
  await relate(BUILD, 'blocked', MEASURE)
  await relate(PAINT, 'blocked', BUILD)
  await relate(BUILD, 'related', SWEEP)

  const ours = (nodes) => nodes.filter((n) => n.text?.startsWith('BLKV ') && n.text !== PROJECT && n.text !== LIST)
  /** The screen once its rows stand still. */
  async function settled(label, ready = () => true) {
    let before = ''
    for (let i = 0; i < 20; i++) {
      await d.sleep(1500)
      const nodes = d.dump()
      const now = JSON.stringify(ours(nodes).map((n) => [n.text, n.y1]))
      if (ours(nodes).length > 0 && now === before && ready(nodes)) return nodes
      before = now
    }
    throw new Error(`${label}: the screen did not settle`)
  }
  /** The Blocked mark of the row whose title is `title`, if any. */
  function markOf(nodes, title) {
    const row = nodes.find((n) => n.text === title)
    if (!row) return undefined
    const next = ours(nodes).filter((n) => n.y1 > row.y1 + 4).sort((a, b) => a.y1 - b.y1)[0]
    return nodes.find((n) => /^Blocked by \d+ open tasks?$/.test(n['content-desc'] ?? '') && n.cy > row.y1 - v.px(4) && (!next || n.cy < next.y1))
  }
  const order = (nodes) => ours(nodes).filter((n) => n.class === 'android.widget.TextView' || !n.class).sort((a, b) => a.y1 - b.y1).map((n) => n.text)
  const refresh = async () => {
    const s = v.sc
    await d.swipe(Math.round(s.width / 2), Math.round(s.height * 0.3), Math.round(s.width / 2), Math.round(s.height * 0.75), 400, 3000)
  }
  /** Blocked by on the server. */
  const blockersOnServer = async (task) => ((await api('GET', `tasks/${id[task]}`)).related_tasks?.blocked ?? []).map((t) => t.title).sort()
  async function until(what, fn, ms = 40000) {
    const end = Date.now() + ms
    for (;;) {
      if (await fn()) return true
      if (Date.now() > end) return false
      await d.sleep(2000)
    }
  }

  if (process.argv.includes('--dark')) d.night(true)
  d.stop()
  await v.launch(5000)
  await v.denyPermissionPrompt()
  await d.sleep(3000)
  await v.drawer(PROJECT, 4000).catch(async () => {
    await v.openDrawer()
    const { n } = await v.scrollFind((x) => x.text === 'PROJECTS', 'PROJECTS header')
    await d.tap(n.cx, n.cy, 900)
    const found = await v.scrollFind((x) => x.text === PROJECT, PROJECT)
    await d.tap(found.n.cx, found.n.cy, 4000)
  })

  await step('A', async () => {
    const nodes = await settled('A', (all) => !!markOf(all, BUILD))
    d.shot('A-rows')
    check(markOf(nodes, BUILD)?.['content-desc'] === 'Blocked by 2 open tasks', 'A: the task with two open blockers says "Blocked by 2 open tasks" (the done one is not counted)', markOf(nodes, BUILD)?.['content-desc'] ?? 'no mark')
    check(markOf(nodes, PAINT)?.['content-desc'] === 'Blocked by 1 open task', 'A: the task waiting on it says "Blocked by 1 open task"', markOf(nodes, PAINT)?.['content-desc'] ?? 'no mark')
    for (const title of [SWEEP, WOOD, SCREWS, SAND]) check(!markOf(nodes, title), `A: "${title}" has no mark`)
  })

  /** Scrolls the editor until a node matches. */
  async function inEditor(pred, label) {
    for (let i = 0; i < 8; i++) {
      const nodes = d.dump()
      const node = nodes.find((n) => pred(n, nodes))
      if (node) return { node, nodes }
      const s = v.sc
      await d.swipe(Math.round(s.width / 2), Math.round(s.height * 0.7), Math.round(s.width / 2), Math.round(s.height * 0.45), 400, 900)
    }
    throw new Error(`not found in the editor: ${label}`)
  }

  await step('B', async () => {
    await d.tapText(BUILD, { wait: 2500 })
    const { nodes } = await inEditor((n) => n['content-desc']?.startsWith(`Open ${SWEEP}, open`), 'the Related group')
    d.shot('B-editor-relations')
    const heading = (t) => nodes.find((n) => n.text === t)
    for (const t of ['Blocked by', 'Blocking', 'Related']) check(!!heading(t), `B: the editor has the "${t}" group`)
    // A row is named "Open <title>, open" or ", done", then its project and date.
    const at = (desc) => nodes.find((n) => n['content-desc'] === desc || n['content-desc']?.startsWith(`${desc}, `))
    check(!!at(`Open ${WOOD}, open`) && !!at(`Open ${SCREWS}, open`), 'B: the open blockers are listed under Blocked by')
    check(nodes.some((n) => n['content-desc'] === `Open ${MEASURE}, done`), 'B: the done blocker is listed as done, said once')
    check(!!at(`Open ${PAINT}, open`), 'B: the task waiting on it is listed under Blocking')
    check(!!at(`Remove the relation to ${WOOD}`), 'B: a relation has a remove button')
    if (heading('Blocked by') && heading('Blocking') && at(`Open ${WOOD}, open`)) {
      const wood = at(`Open ${WOOD}, open`)
      check(wood.cy > heading('Blocked by').cy && wood.cy < heading('Blocking').cy, 'B: a blocker is in the Blocked by group')
    }
    printFindings('blocked-editor', audit(nodes))
  })

  await step('C', async () => {
    const { node: plus } = await inEditor((n) => n['content-desc'] === 'Add a task this one waits on', 'the + of Blocked by')
    await d.tap(plus.cx, plus.cy, 1800)
    const nodes = d.dump()
    d.shot('C-add-sheet')
    check(nodes.some((n) => n.text === 'Add relation'), 'C: the + opens Add relation')
    check(nodes.some((n) => n.text === `${BUILD} waits until the task you pick is done.`), 'C: the sheet says which way Blocked by goes')
    const top = nodes.find((n) => n.text === `Open tasks in ${PROJECT}`)
    check(!!top, 'C: before anything is typed it lists the open tasks of the project')
    const below = (t) => nodes.find((n) => n.text === t && (!top || n.cy > top.cy))
    check(!!below(SAND) && !!below(SWEEP), 'C: the project\'s other open tasks are offered')
    check(!below(MEASURE), 'C: a done task is not offered before a search')
    check(nodes.some((n) => n.text === `Already blocks ${BUILD}`), 'C: a task already blocking it says so')
    check(nodes.some((n) => n.text === 'Waits on this task, so it cannot block it'), 'C: a task that waits on it is refused as a loop')
    const findings = audit(nodes)
    printFindings('blocked-add-sheet', findings)
    const sand = below(SAND)
    await d.tap(sand.cx, sand.cy, 2500)
    check(await until('server', async () => (await blockersOnServer(BUILD)).includes(SAND)), 'C: picking a task writes Blocked by to the server', (await blockersOnServer(BUILD)).join(', '))
  })

  await step('D', async () => {
    const { node: x } = await inEditor((n) => n['content-desc'] === `Remove the relation to ${SAND}`, 'the remove button of the new blocker')
    d.shot('D-before-remove')
    await d.tap(x.cx, x.cy, 2000)
    check(!d.dump().some((n) => n['content-desc']?.startsWith(`Open ${SAND}, `)), 'D: the removed relation leaves the editor')
    check(await until('server', async () => !(await blockersOnServer(BUILD)).includes(SAND)), 'D: and the server', (await blockersOnServer(BUILD)).join(', '))
    await d.back()
    await d.sleep(1500)
    const rows = await settled('D rows', (all) => markOf(all, BUILD)?.['content-desc'] === 'Blocked by 2 open tasks')
    check(markOf(rows, BUILD)?.['content-desc'] === 'Blocked by 2 open tasks', 'D: the row counts two again')
  })

  /** Scrolls the open dialog until a node matches. */
  async function inDialog(pred, label) {
    for (let i = 0; i < 10; i++) {
      const nodes = d.dump()
      const node = nodes.find((n) => pred(n, nodes))
      if (node) return { node, nodes }
      const s = v.sc
      await d.swipe(Math.round(s.width / 2), Math.round(s.height * 0.62), Math.round(s.width / 2), Math.round(s.height * 0.4), 350, 700)
    }
    throw new Error(`not found in the dialog: ${label}`)
  }
  /** The segment `option` of Blocked tasks. */
  const blockedSegment = (option) => inDialog((n, nodes) => {
    const label = nodes.find((x) => x.text === 'Blocked tasks')
    return !!label && n.text === option && n.cy > label.cy && n.cy < label.cy + v.px(80)
  }, `Blocked tasks: ${option}`)

  await step('E', async () => {
    await v.openDrawer()
    const { n } = await v.scrollFind((x) => x.text === 'New List', 'New List')
    await d.tap(n.cx, n.cy, 1500)
    const name = d.dump().find((x) => x.class === 'android.widget.EditText')
    await d.tap(name.cx, name.cy, 600)
    await d.type(LIST)
    await d.back()
    const { node: projects } = await inDialog((x) => x.text === 'All projects', 'the Projects field')
    await d.tap(projects.cx, projects.cy, 900)
    const { node: ours } = await inDialog((x) => x.text === PROJECT, PROJECT)
    await d.tap(ours.cx, ours.cy, 700)
    const { node: sortBy, nodes } = await inDialog((x, all) => {
      const label = all.find((y) => y.text === 'Sort by')
      return !!label && x.class === 'android.widget.EditText' && x.cy > label.cy && x.cy < label.cy + v.px(80)
    }, 'Sort by')
    void nodes
    await d.tap(sortBy.cx, sortBy.cy, 900)
    // The menu scrolls: look for the choice in it, then put it back at the top.
    const seen = []
    let anchor = d.dump().find((x) => x.text === 'Start date')
    for (let i = 0; i < 4 && anchor; i++) {
      const menu = d.dump()
      seen.push(...menu)
      if (menu.some((x) => x.text === 'Project order')) break
      await d.swipe(anchor.cx, anchor.cy + v.px(160), anchor.cx, anchor.cy, 400, 700)
      anchor = d.dump().find((x) => x.text?.length > 0 && x.cy > anchor.cy - v.px(20)) ?? anchor
    }
    d.shot('E-sort-menu')
    check(seen.some((x) => x.text === 'Project order'), 'E: the sort is called "Project order"')
    check(seen.some((x) => x.text === "Projects by name, then each project's own order"), 'E: with a note on what it does')
    check(!seen.some((x) => x.text === 'Position'), 'E: "Position" is gone')
    await d.back() // Due date is the new list's sort already
    const { node: only } = await blockedSegment('Only')
    await d.tap(only.cx, only.cy, 700)
    d.shot('E-editor')
    printFindings('blocked-list-editor', audit(d.dump()))
    await d.tapText('Create', { wait: 2000 })
    listMade = true
    await v.drawer(LIST, 3500)
    await refresh()
    let rows = await settled('E only')
    d.shot('E-only')
    check(JSON.stringify(order(rows)) === JSON.stringify([BUILD, PAINT]), 'E: Only shows the blocked tasks', order(rows).join(' | '))

    const edit = async () => d.tapDesc('Edit list', { wait: 1500 })
    await edit()
    const { node: hide } = await blockedSegment('Hide')
    await d.tap(hide.cx, hide.cy, 700)
    await d.tapText('Save', { wait: 2000 })
    rows = await settled('E hide')
    d.shot('E-hide')
    check(JSON.stringify(order(rows)) === JSON.stringify([SWEEP, WOOD, SCREWS, SAND]), 'E: Hide leaves the blocked tasks out', order(rows).join(' | '))

    await edit()
    const { node: show } = await blockedSegment('Show')
    await d.tap(show.cx, show.cy, 700)
    const { node: first } = await inDialog((x) => x.text === 'Blockers first', 'Blockers first')
    await d.tap(first.cx, first.cy, 700)
    d.shot('E-blockers-first-on')
    await d.tapText('Save', { wait: 2000 })
    rows = await settled('E first')
    d.shot('E-blockers-first')
    check(JSON.stringify(order(rows)) === JSON.stringify([WOOD, SCREWS, BUILD, PAINT, SWEEP, SAND]), 'E: Blockers first puts the blockers above the task they block', order(rows).join(' | '))
  })
} finally {
  if (listMade) {
    try {
      await v.drawer(LIST, 3000)
      await d.tapDesc('Delete list', { wait: 1200 })
      await d.tapText('Delete', { wait: 2000 })
    } catch (e) {
      console.log(`WARN could not delete the list ${LIST}: ${e.message}`)
    }
  }
  d.resetDevice()
  await api('DELETE', `projects/${project.id}`).catch(() => {})
}

console.log(failures ? `${failures} check(s) failed` : 'all checks passed')
process.exit(failures ? 1 : 0)
