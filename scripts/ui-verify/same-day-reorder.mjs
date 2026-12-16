// same-day-reorder.mjs (issue 143, contract 12.4): in "Due date, then manual" the tasks with the
// same due date are put in order by hand. Throwaway project "SDRM list" with `SDRM ` tasks, deleted
// at the end (also one an earlier run left behind).
//
//   A. The last task of a day, held and dragged above the first one, is first on screen and on the
//      server.
//   B. Dragged above a task of another day, it stays with its own day and keeps its due date.
//   C. Sort tasks says what can be dragged.
//
//   node same-day-reorder.mjs
import * as d from './droid.mjs'
import { resolveToken } from './login.mjs'
import * as v from './nav.mjs'

d.setOutDir('same-day-reorder')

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

/** The end of the local day `days` from today, as a date-only due date is stored. */
function dayEnd(days) {
  const date = new Date()
  date.setDate(date.getDate() + days)
  date.setHours(23, 59, 59, 0)
  return date.toISOString().replace('.000Z', 'Z')
}

const PROJECT = 'SDRM list'
for (const old of items(await api('GET', 'projects?per_page=200'))) {
  if (old.title === PROJECT) await api('DELETE', `projects/${old.id}`)
}

const project = await api('POST', 'projects', { title: PROJECT })
try {
  const view = items(await api('GET', `projects/${project.id}/views`)).find((x) => x.view_kind === 'list')
  const ids = new Map()
  let position = 0
  for (const [name, due] of [['yesterday', dayEnd(-1)], ['alpha', dayEnd(0)], ['bravo', dayEnd(0)], ['charlie', dayEnd(0)], ['someday', null]]) {
    const task = await api('POST', `projects/${project.id}/tasks`, { title: `SDRM ${name}`, ...(due ? { due_date: due } : {}) })
    position += 1000
    await api('PUT', `tasks/${task.id}/position`, { project_view_id: view.id, position })
    ids.set(task.id, name)
  }

  const titles = (nodes) => nodes.filter((n) => n.text?.startsWith('SDRM ') && n.text !== PROJECT).sort((a, b) => a.y1 - b.y1)
  const shown = (nodes = d.dump()) => titles(nodes).map((n) => n.text.slice(5)).join(',')
  const row = (name) => d.byText(`SDRM ${name}`)
  const server = async () => items(await api('GET', `projects/${project.id}/views/${view.id}/tasks?per_page=100`))
    .sort((a, b) => a.position - b.position)
    .map((t) => ids.get(t.id))
    .filter((name) => ['alpha', 'bravo', 'charlie'].includes(name))
    .join(',')

  /** Holds the row until it lifts, moves it to `y` in steps and lets go. */
  async function dragTo(name, y, label) {
    const from = row(name)
    d.motionevent('DOWN', from.cx, from.cy)
    await d.sleep(1000)
    for (let i = 1; i <= 12; i++) {
      d.motionevent('MOVE', from.cx, Math.round(from.cy + ((y - from.cy) * i) / 12))
      await d.sleep(70)
    }
    await d.sleep(500)
    d.shot(label)
    d.motionevent('UP', from.cx, y)
    await d.sleep(2500)
  }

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

  await step('order', async () => {
    check(shown() === 'yesterday,alpha,bravo,charlie,someday', 'the list is in date order, then by position', shown())
  })

  await step('A', async () => {
    await dragTo('charlie', row('alpha').cy - v.px(8), 'A-held')
    check(shown() === 'yesterday,charlie,alpha,bravo,someday', 'A: the task is first of its day', shown())
    check((await server()) === 'charlie,alpha,bravo', 'A: the server has that order', await server())
    d.shot('A-after')
  })

  await step('B', async () => {
    await dragTo('bravo', row('yesterday').cy - v.px(8), 'B-held')
    const order = shown()
    check(order.startsWith('yesterday,') && order.endsWith(',someday'), 'B: it stays within its own day', order)
    const due = items(await api('GET', `projects/${project.id}/views/${view.id}/tasks?per_page=100`)).find((t) => ids.get(t.id) === 'bravo').due_date
    check(new Date(due).getTime() === new Date(dayEnd(0)).getTime(), 'B: and keeps its due date', due)
    d.shot('B-after')
  })

  await step('C', async () => {
    await d.tapDesc('Project options', { exact: false })
    await d.tapText('Sort tasks', { exact: false })
    const note = d.dump().find((n) => n.text?.includes('you can drag tasks with the same due date'))
    check(!!note, 'C: Sort tasks says what can be dragged', note?.text ?? 'not found')
    d.shot('C-sort')
    await d.back()
  })
} finally {
  await api('DELETE', `projects/${project.id}`).catch(() => {})
}

console.log(failures ? `${failures} check(s) failed` : 'all checks passed')
process.exit(failures ? 1 : 0)
