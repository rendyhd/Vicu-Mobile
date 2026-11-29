// subtask-drag-out.mjs (contract 24.6): a subtask held in the task sheet and let go over the drop
// zone that takes the place of Complete leaves its parent. Throwaway `SDOM ` tasks in the Inbox,
// deleted at the end (also those an earlier run left behind).
//
//   A. Holding a subtask shows the zone ("Drop here to take it out of ...") where Complete was.
//   B. Let go elsewhere: the subtask keeps its parent and the zone goes.
//   C. Let go over the zone: the server has no parent for it any more, the message says so, the
//      other subtask stays.
//   D. A task with one subtask: that subtask can be held and dragged out too.
//
//   node subtask-drag-out.mjs
import * as d from './droid.mjs'
import { resolveToken } from './login.mjs'
import * as v from './nav.mjs'

d.setOutDir('subtask-drag-out')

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
const relate = (parent, child) => api('PUT', `tasks/${parent}/relations`, { other_task_id: child, relation_kind: 'subtask' })
  .catch(() => api('POST', `tasks/${parent}/relations`, { other_task_id: child, relation_kind: 'subtask' }))
const parentsOf = async (id) => ((await api('GET', `tasks/${id}`)).related_tasks?.parenttask ?? []).map((t) => t.id)
async function until(read, ok, tries = 30) {
  let value = await read()
  for (let i = 0; i < tries && !ok(value); i++) {
    await d.sleep(500)
    value = await read()
  }
  return value
}

const ZONE = 'Drop here to take it out of'
const zone = (nodes) => nodes.find((n) => n.text?.startsWith(ZONE))

// Tasks an earlier run left behind.
for (const task of items(await api('GET', 'tasks?s=SDOM&per_page=100'))) {
  if (task.title?.startsWith('SDOM ')) await api('DELETE', `tasks/${task.id}`).catch(() => {})
}

const user = await api('GET', 'user')
const inbox = user.settings?.default_project_id
const projects = items(await api('GET', 'projects'))
const inboxId = inbox || projects.find((p) => p.title === 'Inbox')?.id
const made = []
const make = async (title) => {
  const task = await api('POST', `projects/${inboxId}/tasks`, { title })
  made.push(task)
  return task
}
const parent = await make('SDOM parent')
const one = await make('SDOM one')
const two = await make('SDOM two')
const lone = await make('SDOM lone parent')
const loneChild = await make('SDOM lone child')

/** Opens the task sheet of [title] from the Inbox and scrolls until [row] is in view. */
async function openTask(title, row) {
  d.stop()
  await v.launch(5000)
  await v.denyPermissionPrompt()
  await v.nav('Inbox')
  const { n } = await v.scrollFind((x) => x.text === title, title)
  await d.tap(n.cx, n.cy, 2500)
  const s = v.sc
  for (let i = 0; i < 6; i++) {
    const found = d.dump().find((x) => x.text === row)
    if (found && found.cy < s.height * 0.75) return found
    d.sh(`input swipe ${Math.round(s.width / 2)} ${Math.round(s.height * 0.7)} ${Math.round(s.width / 2)} ${Math.round(s.height * 0.45)} 400`)
    await d.sleep(800)
  }
  return d.byText(row)
}

/** Presses and holds [row] until it lifts, then moves to (x, y) in steps; returns the release. */
async function holdAndMove(row, x, y, steps = 8) {
  d.motionevent('DOWN', row.cx, row.cy)
  await d.sleep(1100)
  for (let i = 1; i <= steps; i++) {
    d.motionevent('MOVE', Math.round(row.cx + ((x - row.cx) * i) / steps), Math.round(row.cy + ((y - row.cy) * i) / steps))
    await d.sleep(70)
  }
  await d.sleep(500)
  return async () => {
    d.motionevent('UP', x, y)
    await d.sleep(1200)
  }
}

try {
  await relate(parent.id, one.id)
  await relate(parent.id, two.id)
  await relate(lone.id, loneChild.id)

  await step('A-B', async () => {
    const row = await openTask('SDOM parent', 'SDOM two')
    check(d.hasText('Complete'), 'A: the sheet shows Complete before anything is held')
    // A short move: stays in the list.
    const release = await holdAndMove(row, row.cx, row.cy - v.px(20), 3)
    let nodes = d.dump()
    const z = zone(nodes)
    check(!!z, 'A: holding a subtask shows the drop zone', z?.text ?? 'none')
    check(z?.text?.includes('“SDOM parent”') === true, 'A: the zone names the parent')
    check(!nodes.some((n) => n.text === 'Complete'), 'A: the zone takes the place of Complete')
    d.shot('A-held')
    await release()
    nodes = d.dump()
    check(!zone(nodes), 'B: let go in the list, the zone goes')
    check((await parentsOf(two.id)).includes(parent.id), 'B: and the subtask keeps its parent')
  })

  await step('C', async () => {
    // The menu a long press opens may still be up: close it first.
    if (d.dump().some((n) => n.text === 'Remove from parent')) await d.back()
    const row = d.dump().find((n) => n.text === 'SDOM two') ?? (await openTask('SDOM parent', 'SDOM two'))
    // Hold, then move past the touch slop (the long press's menu closes), then onto the zone.
    d.motionevent('DOWN', row.cx, row.cy)
    await d.sleep(1100)
    for (const up of [6, 18, 30, 42]) {
      d.motionevent('MOVE', row.cx, row.cy - v.px(up))
      await d.sleep(80)
    }
    await d.sleep(400)
    const z = zone(d.dump())
    if (!z) throw new Error('no drop zone while holding')
    const target = { x: Math.round(v.sc.width / 2), y: z.cy }
    for (let i = 1; i <= 10; i++) {
      d.motionevent('MOVE', row.cx, Math.round(row.cy + ((target.y - row.cy) * i) / 10))
      await d.sleep(70)
    }
    await d.sleep(600)
    d.shot('C-over-zone')
    d.motionevent('UP', row.cx, target.y)
    const out = await until(() => parentsOf(two.id), (p) => p.length === 0)
    check(out.length === 0, 'C: let go over the zone, the server has no parent for it', JSON.stringify(out))
    check((await parentsOf(one.id)).includes(parent.id), 'C: the other subtask stays')
    await d.sleep(600)
    const nodes = d.dump()
    check(nodes.some((n) => n.text?.includes('“SDOM two” is a task of its own again')), 'C: the message says it is a task of its own')
    check(!zone(nodes), 'C: the zone goes (Complete comes back, under the message)')
    d.shot('C-after')
  })

  await step('D', async () => {
    const row = await openTask('SDOM lone parent', 'SDOM lone child')
    d.motionevent('DOWN', row.cx, row.cy)
    await d.sleep(1100)
    for (const up of [6, 18, 30, 42]) {
      d.motionevent('MOVE', row.cx, row.cy - v.px(up))
      await d.sleep(80)
    }
    await d.sleep(400)
    const z = zone(d.dump())
    check(!!z, 'D: a lone subtask can be held and shows the zone')
    if (!z) {
      d.motionevent('UP', row.cx, row.cy)
      return
    }
    for (let i = 1; i <= 10; i++) {
      d.motionevent('MOVE', row.cx, Math.round(row.cy + ((z.cy - row.cy) * i) / 10))
      await d.sleep(70)
    }
    await d.sleep(600)
    d.motionevent('UP', row.cx, z.cy)
    const out = await until(() => parentsOf(loneChild.id), (p) => p.length === 0)
    check(out.length === 0, 'D: and dropping it there takes it out', JSON.stringify(out))
  })
} finally {
  for (const task of made) await api('DELETE', `tasks/${task.id}`).catch(() => {})
}

console.log(failures ? `${failures} check(s) failed` : 'all checks passed')
process.exit(failures ? 1 : 0)
