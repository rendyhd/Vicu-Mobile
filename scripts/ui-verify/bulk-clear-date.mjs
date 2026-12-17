// bulk-clear-date.mjs (issue 145): Schedule on a selection can clear the date. Throwaway project
// "BCDV list" with `BCDV ` tasks, deleted at the end (also one an earlier run left behind).
//
//   A. Schedule on three selected tasks (one with a time, one without a date) offers Clear date, and
//      it clears every due date on the server and ends the selection.
//   B. An undated task's own sheet still has no Clear date.
//
//   node bulk-clear-date.mjs [--only A,B]
import * as d from './droid.mjs'
import { resolveToken } from './login.mjs'
import * as v from './nav.mjs'

d.setOutDir('bulk-clear-date')

const API = 'http://localhost:3456/api/v2'
const TOKEN = resolveToken()
if (!TOKEN) throw new Error('no API token: run the seed script in the vicu repo first')
const at = process.argv.indexOf('--only')
const only = at > 0 ? process.argv[at + 1].split(',') : ['A', 'B']

let failures = 0
function check(ok, what, detail = '') {
  console.log(`${ok ? 'PASS' : 'FAIL'} ${what}${detail ? `  (${detail})` : ''}`)
  if (!ok) failures++
}

async function step(name, fn) {
  if (!only.includes(name)) return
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

/** A local wall-clock time `days` from today; 23:59:59 is how a date-only due date is stored. */
function due(days, hour = 23, minute = 59, second = 59) {
  const date = new Date()
  date.setDate(date.getDate() + days)
  date.setHours(hour, minute, second, 0)
  return date.toISOString().replace('.000Z', 'Z')
}

const PROJECT = 'BCDV list'
for (const old of items(await api('GET', 'projects?per_page=200'))) {
  if (old.title === PROJECT) await api('DELETE', `projects/${old.id}`)
}

/** Looks down the open drawer in small steps (a fling jumps over an entry). */
async function inDrawer(text) {
  for (let i = 0; i < 12; i++) {
    const node = d.dump().find((n) => n.text === text && n.y2 < v.sc.height - v.px(48))
    if (node) return node
    await d.swipe(300, Math.round(v.sc.height * 0.75), 300, Math.round(v.sc.height * 0.45), 900, 500)
  }
  return null
}

async function openProject() {
  // The new project comes with a sync, which can take a moment: look again after a restart.
  for (let attempt = 0; attempt < 3; attempt++) {
    d.stop()
    await v.launch(5000)
    await v.denyPermissionPrompt()
    await d.sleep(6000)
    await v.openDrawer()
    const header = await inDrawer('PROJECTS')
    if (!header) throw new Error('no projects section in the drawer')
    // The section is remembered as folded: then the next heading comes right under it.
    const next = d.dump().filter((n) => n.text && n.y1 > header.y2).sort((x, y) => x.y1 - y.y1)[0]
    if (next?.text === 'LISTS') await d.tap(header.cx, header.cy, 900)
    const entry = await inDrawer(PROJECT)
    if (entry) {
      await d.tap(entry.cx, entry.cy, 4000)
      return
    }
  }
  throw new Error(`${PROJECT} is not in the drawer`)
}

const project = await api('POST', 'projects', { title: PROJECT })
try {
  const ids = {}
  for (const [name, date] of [['day', due(2)], ['timed', due(3, 15, 0, 0)], ['undated', null], ['kept', due(4)]]) {
    const task = await api('POST', `projects/${project.id}/tasks`, { title: `BCDV ${name}`, ...(date ? { due_date: date } : {}) })
    ids[name] = task.id
  }
  const isCleared = async (name) => {
    const value = (await api('GET', `tasks/${ids[name]}`)).due_date
    return !value || value.startsWith('0001-')
  }

  /** Long-presses the first task and adds the others, as a person does. */
  async function select(...names) {
    const first = d.byText(`BCDV ${names[0]}`)
    await d.longPress(first.cx, first.cy)
    for (const name of names.slice(1)) {
      const row = d.byText(`BCDV ${name}`)
      await d.tap(row.cx, row.cy, 500)
    }
  }

  async function openSchedule() {
    await d.tapDesc('More actions')
    await d.tapText('Schedule', { wait: 2000 })
  }

  await openProject()

  await step('A', async () => {
    await select('day', 'timed', 'undated')
    await openSchedule()
    d.shot('A-sheet')
    const offered = d.hasText('Clear date')
    check(offered, 'A: Schedule on a selection offers Clear date')
    if (!offered) {
      await d.back()
      await d.tapDesc('Cancel selection')
      return
    }
    await d.tapText('Clear date', { wait: 4000 })
    d.shot('A-after')
    check(await isCleared('day'), 'A: the date-only task has no date on the server')
    check(await isCleared('timed'), 'A: the task with a time has no date on the server')
    check(await isCleared('undated'), 'A: the undated task still has none')
    check(!(await isCleared('kept')), 'A: a task that was not selected keeps its date')
    check(!d.hasDesc('Cancel selection'), 'A: the selection has ended')
  })

  await step('B', async () => {
    const row = d.byText('BCDV undated')
    await d.tap(row.cx, row.cy, 2500)
    await d.tapText('When', { wait: 1200 })
    await d.tapText('Pick a date', { exact: false, wait: 2000 })
    d.shot('B-undated')
    check(d.hasText('Done') && !d.hasText('Clear date'), 'B: an undated task has no date to clear')
    await d.back()
    await d.back()
  })
} finally {
  await api('DELETE', `projects/${project.id}`).catch(() => {})
}

console.log(failures ? `${failures} check(s) failed` : 'all checks passed')
process.exit(failures ? 1 : 0)
