// delete-stalled.mjs (issue 140): deleting a task from its editor while the server accepts the
// connection and never answers. Throwaway `DLST ` tasks in the Inbox, deleted at the end (also those
// an earlier run left behind).
//
// The app has to be signed in through this script's own proxy, which is what stalls: the test server
// itself keeps answering. So use an emulator whose debug app may be signed in again:
//
//   VICU_EMULATOR=emulator-5556 node delete-stalled.mjs --serve &      (the proxy, on port 3999)
//   VICU_EMULATOR=emulator-5556 node login.mjs --server http://10.0.2.2:3999 --force
//   VICU_EMULATOR=emulator-5556 node delete-stalled.mjs                 (with --serve stopped)
//
//   A. Server answers: the editor closes and the task is deleted on the server.
//   B. Server stalls: the editor closes within seconds (it took 10), nothing is lost: the server has
//      the delete once it answers again.
//   C. Server stalls, a task with subtasks: closes as fast, and all of them go.
//   D. Server stalls and the app is killed right after the delete: the delete still arrives.
import http from 'node:http'
import * as d from './droid.mjs'
import { resolveToken } from './login.mjs'
import * as v from './nav.mjs'

const API = 'http://localhost:3456/api/v2'
const PORT = 3999
let stalled = false
let held = 0

const proxy = http.createServer((req, res) => {
  if (stalled) {
    held++ // Accepted, never answered; the client gives up by itself.
    return
  }
  const up = http.request({ host: '127.0.0.1', port: 3456, path: req.url, method: req.method, headers: req.headers }, (answer) => {
    res.writeHead(answer.statusCode, answer.headers)
    answer.pipe(res)
  })
  up.on('error', () => res.destroy())
  req.pipe(up)
})
await new Promise((ok) => proxy.listen(PORT, ok))
if (process.argv.includes('--serve')) {
  console.log(`proxy on ${PORT}`)
  await new Promise(() => {})
}

d.setOutDir('delete-stalled')
const TOKEN = resolveToken()
if (!TOKEN) throw new Error('no API token: run the seed script in the vicu repo first')

let failures = 0
function check(ok, what, detail = '') {
  console.log(`${ok ? 'PASS' : 'FAIL'} ${what}${detail ? `  (${detail})` : ''}`)
  if (!ok) failures++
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
const exists = (id) => api('GET', `tasks/${id}`).then(() => true, () => false)
async function goneWithin(ids, seconds) {
  const end = Date.now() + seconds * 1000
  for (;;) {
    const left = []
    for (const id of ids) if (await exists(id)) left.push(id)
    if (left.length === 0 || Date.now() > end) return left
    await d.sleep(1000)
  }
}

for (const task of items(await api('GET', 'tasks?q=DLST&per_page=100'))) {
  if (task.title?.startsWith('DLST ')) await api('DELETE', `tasks/${task.id}`).catch(() => {})
}
const user = await api('GET', 'user')
const inboxId = user.settings?.default_project_id || items(await api('GET', 'projects')).find((p) => p.title === 'Inbox')?.id
const made = []
const make = async (title) => {
  const task = await api('POST', `projects/${inboxId}/tasks`, { title, due_date: '2026-01-05T12:00:00Z' })
  made.push(task.id)
  return task.id
}
const ids = { a: await make('DLST answered'), b: await make('DLST stalled'), c: await make('DLST family'), c1: await make('DLST child one'), c2: await make('DLST child two'), d: await make('DLST killed') }
for (const child of [ids.c1, ids.c2]) await api('POST', `tasks/${ids.c}/relations`, { other_task_id: child, relation_kind: 'subtask' })

/** Opens [title] from the Inbox, opens More, Delete, and returns the confirm button. */
async function confirmButton(title, label) {
  const { n } = await v.scrollFind((x) => x.text === title, title)
  await d.tap(n.cx, n.cy, 2500)
  await d.tapDesc('More', { wait: 1200 })
  await d.tapText('Delete task', { wait: 1200 })
  return d.dump().filter((x) => x.text === label).pop()
}
const editorOpen = (nodes) => nodes.some((x) => x['content-desc'] === 'More') && nodes.some((x) => x.text === 'Complete')

/** Deletes and returns how long after the tap the editor was seen closed (or seen open last). */
async function deleteAndTime(title, label) {
  const button = await confirmButton(title, label)
  if (!button) throw new Error(`no "${label}" button`)
  const t0 = Date.now()
  await d.tap(button.cx, button.cy, 300)
  for (;;) {
    const nodes = d.dump()
    const seconds = (Date.now() - t0) / 1000
    if (!editorOpen(nodes) && v.bottomBarVisible(nodes)) return { seconds, row: nodes.some((x) => x.text === title) }
    if (seconds > 25) return { seconds, row: true }
  }
}

try {
  d.stop()
  await v.launch(6000)
  await v.denyPermissionPrompt()
  await v.nav('Inbox')
  await d.sleep(4000)

  let r = await deleteAndTime('DLST answered', 'Delete')
  check(r.seconds < 6 && !r.row, 'A: answered: the editor closes and the row is gone', `${r.seconds.toFixed(1)} s`)
  check((await goneWithin([ids.a], 15)).length === 0, 'A: and the server has the delete')

  stalled = true
  r = await deleteAndTime('DLST stalled', 'Delete')
  d.shot('B-closed')
  check(r.seconds < 6 && !r.row, 'B: stalled: the editor closes at once', `${r.seconds.toFixed(1)} s`)
  check(await exists(ids.b), 'B: the server does not have it yet')
  r = await deleteAndTime('DLST family', 'Delete all')
  check(r.seconds < 6 && !r.row, 'C: stalled: a task with two subtasks closes as fast', `${r.seconds.toFixed(1)} s`)
  check(held > 0, 'B, C: requests really were held', `${held}`)
  stalled = false
  let left = await goneWithin([ids.b, ids.c, ids.c1, ids.c2], 90)
  check(left.length === 0, 'B, C: the server has all four deletes once it answers again', JSON.stringify(left))

  await v.nav('Inbox')
  stalled = true
  r = await deleteAndTime('DLST killed', 'Delete')
  d.stop()
  check(await exists(ids.d), 'D: killed before the server had it', `${r.seconds.toFixed(1)} s`)
  stalled = false
  await v.launch(6000)
  left = await goneWithin([ids.d], 60)
  check(left.length === 0, 'D: the delete arrives after the next start')
  check(!d.hasText('DLST killed'), 'D: and the task does not come back')
} catch (e) {
  failures++
  console.log(`FAIL ${e.message}`)
  try { d.shot('error') } catch { /* ignore */ }
} finally {
  stalled = false
  for (const id of made) await api('DELETE', `tasks/${id}`).catch(() => {})
}
console.log(failures ? `${failures} check(s) failed` : 'all checks passed')
process.exit(failures ? 1 : 0)
