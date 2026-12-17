// gathered-reorder.mjs (issue 143, contract 12.7): the lists that gather tasks from projects show
// tasks that tie in the order of their project, and a drag there is a drag in the project. Throwaway
// projects "GTRM one" and "GTRM two" and the label "gtrm", deleted at the end (also ones an earlier
// run left behind).
//
//   A. Today lists the tasks of a date as the project does; a drag changes it, on the server too.
//   B. A row of another day or project does not give way, and the task keeps its date and project.
//   C. Upcoming, Anytime (undated tasks) and the label do the same.
//   D. The project shows the order made on Today.
//
//   node gathered-reorder.mjs
import * as d from './droid.mjs'
import { resolveToken } from './login.mjs'
import * as v from './nav.mjs'

d.setOutDir('gathered-reorder')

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

const PROJECTS = ['GTRM one', 'GTRM two']
const LABEL = 'gtrm'
async function clean() {
  for (const old of items(await api('GET', 'projects?per_page=200'))) if (PROJECTS.includes(old.title)) await api('DELETE', `projects/${old.id}`)
  for (const old of items(await api('GET', `labels?q=${LABEL}`))) if (old.title === LABEL) await api('DELETE', `labels/${old.id}`)
}
await clean()

try {
  const [one, two] = [await api('POST', 'projects', { title: PROJECTS[0] }), await api('POST', 'projects', { title: PROJECTS[1] })]
  const label = await api('POST', 'labels', { title: LABEL })
  const listOf = async (project) => items(await api('GET', `projects/${project.id}/views`)).find((x) => x.view_kind === 'list').id
  const lists = new Map([[one.id, await listOf(one)], [two.id, await listOf(two)]])
  const names = new Map()
  // Positions run against the ids, so a list that does not know them shows another order.
  for (const [project, name, due, position] of [
    [one, 'charlie', dayEnd(0), 3000], [one, 'bravo', dayEnd(0), 2000], [one, 'alpha', dayEnd(0), 1000],
    [two, 'other', dayEnd(0), 1000],
    [one, 'zulu', dayEnd(1), 6000], [one, 'yankee', dayEnd(1), 5000], [one, 'xray', dayEnd(1), 4000],
    [one, 'undated2', null, 8000], [one, 'undated1', null, 7000],
  ]) {
    const task = await api('POST', `projects/${project.id}/tasks`, { title: `GTRM ${name}`, ...(due ? { due_date: due } : {}) })
    await api('PUT', `tasks/${task.id}/position`, { project_view_id: lists.get(project.id), position })
    await api('POST', `tasks/${task.id}/labels`, { label_id: label.id })
    names.set(task.id, name)
  }
  const idOf = (name) => [...names].find(([, x]) => x === name)[0]

  const titles = (nodes) => nodes.filter((n) => n.text?.startsWith('GTRM ') && !PROJECTS.includes(n.text)).sort((a, b) => a.y1 - b.y1)
  const shown = (...only) => titles(d.dump()).map((n) => n.text.slice(5)).filter((name) => only.length === 0 || only.includes(name)).join(',')
  const row = (name) => d.byText(`GTRM ${name}`)
  const server = async (...only) => items(await api('GET', `projects/${one.id}/views/${lists.get(one.id)}/tasks?per_page=100`))
    .sort((a, b) => a.position - b.position)
    .map((t) => names.get(t.id))
    .filter((name) => only.includes(name))
    .join(',')
  const is = (what, got, want) => check(got === want, what, got)
  /** Scrolls the list until the row is well inside the screen, or as far as the end of the list lets it. */
  async function bring(name) {
    let last = null
    for (let i = 0; i < 14; i++) {
      const found = d.dump().find((n) => n.text === `GTRM ${name}`)
      if (found && found.cy === last && found.cy < v.sc.height * 0.8) return
      last = found?.cy ?? null
      if (found && found.cy > v.sc.height * 0.2 && found.cy < v.sc.height * 0.62) return
      const up = !found || found.cy >= v.sc.height * 0.62
      const [x, low, high] = [v.sc.width / 2, v.sc.height * 0.65, v.sc.height * 0.4].map(Math.round)
      await d.swipe(x, up ? low : high, x, up ? high : low, 500, 900)
    }
    throw new Error(`GTRM ${name} is not in the list`)
  }
  /** The order the rows settle in (positions come in a request of their own). */
  async function settled(want, ...only) {
    let got = shown(...only)
    for (let i = 0; i < 8 && got !== want; i++) { await d.sleep(1200); got = shown(...only) }
    return got
  }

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
  await d.sleep(6000)

  await step('A', async () => {
    await v.SCREENS.today()
    await v.listToTop()
    await bring('bravo')
    is('A: Today lists them as the project does', await settled('alpha,bravo,charlie', 'alpha', 'bravo', 'charlie'), 'alpha,bravo,charlie')
    d.shot('today-before')
    await dragTo('charlie', row('alpha').cy - v.px(8), 'today-held')
    is('A: Today shows the new order', shown('alpha', 'bravo', 'charlie'), 'charlie,alpha,bravo')
    is('A: the server has it', await server('alpha', 'bravo', 'charlie'), 'charlie,alpha,bravo')
    d.shot('today-after')
  })

  await step('B', async () => {
    await bring('bravo')
    await dragTo('bravo', row('other').cy + v.px(8), 'today-other-project')
    const order = shown('alpha', 'bravo', 'charlie', 'other')
    check(order.endsWith(',other'), 'B: it stays among the tasks of its project', order)
    const task = await api('GET', `tasks/${idOf('bravo')}`)
    check(task.project_id === one.id && new Date(task.due_date).getTime() === new Date(dayEnd(0)).getTime(), 'B: and keeps its project and date', `${task.project_id} ${task.due_date}`)
  })

  const today = await server('alpha', 'bravo', 'charlie')

  await step('C-upcoming', async () => {
    await v.SCREENS.upcoming()
    await bring('yankee')
    is('C: Upcoming lists them as the project does', await settled('xray,yankee,zulu', 'xray', 'yankee', 'zulu'), 'xray,yankee,zulu')
    await dragTo('zulu', row('xray').cy - v.px(8), 'upcoming-held')
    is('C: a drag in Upcoming', shown('xray', 'yankee', 'zulu'), 'zulu,xray,yankee')
    is('C: on the server too', await server('xray', 'yankee', 'zulu'), 'zulu,xray,yankee')
  })

  await step('C-anytime', async () => {
    await v.SCREENS.anytime()
    await v.listToTop()
    await bring('undated1')
    is('C: Anytime lists them as the project does', await settled('undated1,undated2', 'undated1', 'undated2'), 'undated1,undated2')
    await dragTo('undated2', row('undated1').cy - v.px(8), 'anytime-held')
    is('C: a drag in Anytime', shown('undated1', 'undated2'), 'undated2,undated1')
    is('C: on the server too', await server('undated1', 'undated2'), 'undated2,undated1')
  })

  await step('C-label', async () => {
    await v.drawer(LABEL, 4000).catch(async () => {
      await v.openDrawer()
      const { n } = await v.scrollFind((x) => /^(TAGS|LABELS)$/i.test(x.text ?? ''), 'labels header')
      await d.tap(n.cx, n.cy, 900)
      const found = await v.scrollFind((x) => x.text === LABEL, LABEL)
      await d.tap(found.n.cx, found.n.cy, 4000)
    })
    await bring('yankee')
    is('C: the label lists them as the project does', await settled('zulu,xray,yankee', 'xray', 'yankee', 'zulu'), 'zulu,xray,yankee')
    await dragTo('zulu', row('yankee').cy + v.px(8), 'label-held')
    is('C: a drag in a label', shown('xray', 'yankee', 'zulu'), 'xray,yankee,zulu')
    is('C: on the server too', await server('xray', 'yankee', 'zulu'), 'xray,yankee,zulu')
  })

  await step('D', async () => {
    await v.drawer(PROJECTS[0], 4000).catch(async () => {
      await v.openDrawer()
      const { n } = await v.scrollFind((x) => x.text === 'PROJECTS', 'PROJECTS header')
      await d.tap(n.cx, n.cy, 900)
      const found = await v.scrollFind((x) => x.text === PROJECTS[0], PROJECTS[0])
      await d.tap(found.n.cx, found.n.cy, 4000)
    })
    is('D: the project shows the order made on Today', await settled(today, 'alpha', 'bravo', 'charlie'), today)
    d.shot('project')
  })
} finally {
  await clean().catch(() => {})
}

console.log(failures ? `${failures} check(s) failed` : 'all checks passed')
process.exit(failures ? 1 : 0)
