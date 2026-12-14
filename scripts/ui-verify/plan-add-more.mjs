// Plan my day's Add more against the local Vikunja (docs/cross-app-semantics-v1.md section 14.10,
// issue rendyhd/Vicu#97): a project's tasks ten at a time with Show more, a tick kept under Added
// when another list is picked, the meter counting it, finding by title, and the a11y rules on Choose.
//
//   node plan-add-more.mjs [tokenPath] [--out DIR] [--server http://127.0.0.1:3456]
//
// It makes the projects "PAM Many" and "PAM Other" with `PAM ` tasks, never accepts a plan (so it
// writes nothing else), and deletes them at the end, with any an earlier run left behind. The app must
// be signed in (node login.mjs); the planner is turned on for the run and put back as it was. Set
// VICU_EMULATOR for the device.

import * as d from './droid.mjs'
import * as v from './nav.mjs'
import { audit, printFindings } from './a11y.mjs'
import { DEFAULT_TOKEN_PATH, resolveToken } from './login.mjs'

const arg = (name) => {
  const i = process.argv.indexOf(name)
  return i > 0 ? process.argv[i + 1] : null
}
d.setOutDir(arg('--out') ?? 'plan-add-more')
const SERVER = arg('--server') ?? 'http://127.0.0.1:3456'
const tokenArg = process.argv.slice(2).find((a, i, all) => !a.startsWith('--') && !all[i - 1]?.startsWith('--'))
const TOKEN = resolveToken(tokenArg ?? DEFAULT_TOKEN_PATH)
if (!TOKEN) {
  console.error('no API token found')
  process.exit(2)
}

const MANY = 'PAM Many'
const OTHER = 'PAM Other'

let failures = 0
function check(ok, what) {
  console.log(`${ok ? 'PASS' : 'FAIL'} ${what}`)
  if (!ok) failures++
  return ok
}

async function api(method, path, body) {
  const res = await fetch(`${SERVER}/api/v2${path}`, {
    method,
    headers: { Authorization: `Bearer ${TOKEN}`, ...(body ? { 'Content-Type': 'application/json' } : {}) },
    body: body ? JSON.stringify(body) : undefined,
    signal: AbortSignal.timeout(15000),
  })
  if (!res.ok) throw new Error(`${method} ${path} answered ${res.status}`)
  return res.status === 204 ? null : res.json()
}
const list = (json) => (Array.isArray(json) ? json : json?.items ?? [])

async function cleanUp() {
  const projects = list(await api('GET', '/projects?per_page=200'))
  for (const p of projects.filter((p) => p.title === MANY || p.title === OTHER)) await api('DELETE', `/projects/${p.id}`).catch(() => {})
}

async function waitFor(pred, what, ms = 45000) {
  const end = Date.now() + ms
  for (;;) {
    const hit = pred(d.dump())
    if (hit) return hit
    if (Date.now() > end) throw new Error(`timed out waiting for ${what}`)
    await d.sleep(500)
  }
}
const byText = (t) => (nodes) => nodes.find((n) => n.text === t)
const byDesc = (t) => (nodes) => nodes.find((n) => n['content-desc'] === t)
const textHas = (t) => (nodes) => nodes.find((n) => n.text?.includes(t))
const tapNode = (n, wait = 1000) => d.tap(n.cx, n.cy, wait)
const candidate = (title) => (nodes) => nodes.find((n) => n.checkable && (n.text?.includes(title) || d.subtree(nodes, n).some((x) => x.text === title)))
const meterText = (nodes) => nodes.find((n) => /to place · /.test(n.text ?? ''))?.text ?? ''
const visibleTitles = (prefix) => d.dump().filter((n) => n.text?.startsWith(prefix)).map((n) => n.text)

/** Scrolls Choose until the node is on screen and clear of the bars. */
async function scrollTo(pred, label) {
  const s = v.sc
  // Clear of the session's header and of its Back and Next buttons at the bottom.
  const bottom = () => d.dump().find((n) => n.text === 'Back')?.y1 ?? s.height * 0.84
  const clear = (n) => n && n.y2 < bottom() && n.y1 > s.height * 0.14
  const x = Math.round(s.width * 0.3)
  for (const [from, to] of [[0.72, 0.4], [0.4, 0.72]]) {
    for (let i = 0; i < 16; i++) {
      const n = pred(d.dump())
      if (clear(n)) return n
      const g = await d.holdGesture(x, Math.round(s.height * from), x, Math.round(s.height * to), 1, { steps: 5, stepMs: 40 })
      await g.release(350)
    }
  }
  throw new Error(`not found after scrolling: ${label}`)
}

/** Every `PAM ` title seen while scrolling down from the top of Add more. */
async function titlesBelow(prefix) {
  const seen = new Set()
  const s = v.sc
  const x = Math.round(s.width * 0.3)
  for (let i = 0; i < 10; i++) {
    visibleTitles(prefix).forEach((t) => seen.add(t))
    const g = await d.holdGesture(x, Math.round(s.height * 0.7), x, Math.round(s.height * 0.45), 1, { steps: 5, stepMs: 40 })
    await g.release(350)
  }
  visibleTitles(prefix).forEach((t) => seen.add(t))
  return seen
}

async function hideKeyboard() {
  if (/mInputShown=true/.test(d.sh('dumpsys input_method'))) await d.back()
}

const pad = (n) => String(n).padStart(2, '0')

/** Turns the planner on or off in Settings, General; answers what it was. */
async function setPlanner(on) {
  await v.home()
  await v.drawer('Settings')
  await tapNode(await waitFor(byText('General'), 'the General tab'), 900)
  const row = await scrollTo(byText('Show Plan in the drawer'), 'the Plan switch')
  const box = d.dump().find((n) => n.checkable && Math.abs(n.cy - row.cy) < v.px(40))
  if (!box) throw new Error('the Plan switch has no state')
  const was = box.checked
  if (was !== on) await tapNode(box, 1500)
  return was
}

let plannerWas = null

try {
  await cleanUp()
  const many = await api('POST', '/projects', { title: MANY })
  const other = await api('POST', '/projects', { title: OTHER })
  for (let i = 1; i <= 13; i++) await api('POST', `/projects/${many.id}/tasks`, { title: `PAM task ${pad(i)}` })
  await api('POST', `/projects/${other.id}/tasks`, { title: 'PAM lone task' })

  d.stop()
  await v.launch(4000)
  await waitFor(byDesc('Open menu'), 'the app')
  plannerWas = await setPlanner(true)
  await v.home()
  await v.drawer('Plan')
  await tapNode(await waitFor(byDesc('Plan my day'), 'the sun button'), 1200)
  await waitFor(textHas('of 4 · Leftovers'), 'the session')
  await tapNode(await waitFor(byText('Next'), 'Next'), 900)
  await waitFor(textHas('of 4 · Choose'), 'Choose')
  const meterBefore = meterText(d.dump())

  // A project, ten at a time.
  await scrollTo(byText('Add more'), 'Add more')
  d.shot('add-more')
  await tapNode(await scrollTo(byText('Project'), 'the Project chip'), 1000)
  await tapNode(await waitFor(byText(MANY), 'the project in the menu'), 1500)
  await scrollTo(textHas('Show 3 more'), 'Show more')
  const firstPage = await titlesBelow('PAM task')
  check(firstPage.size === 10 && !firstPage.has('PAM task 11'), `ten of the project's tasks are shown (${firstPage.size})`)
  check(!!textHas('Show 3 more · 3 left')(d.dump()), 'Show more says what is left')
  d.shot('first-page')

  await tapNode(await scrollTo(candidate('PAM task 03'), 'PAM task 03'), 900)
  await tapNode(await scrollTo(textHas('Show 3 more'), 'Show more'), 1200)
  check(!!(await scrollTo(byText('PAM task 13'), 'the last task')), 'Show more shows the rest')
  check(!textHas('more · ')(d.dump()), 'nothing is left to show')

  // Another list: the tick moves to Added and still counts.
  // The picked chip reads the project's name, as each row's project does: take the one beside Next 7 days.
  const chips = await scrollTo(byText('Next 7 days'), 'the list chips')
  const picked = d.dump().find((n) => n.text === MANY && Math.abs(n.cy - chips.cy) < v.px(24))
  if (!picked) throw new Error('the picked project chip is not beside Next 7 days')
  await tapNode(picked, 1000)
  await tapNode(await waitFor(byText(OTHER), 'the other project in the menu'), 1500)
  await scrollTo(byText('PAM lone task'), 'the other project task')
  check(!d.dump().some((n) => n.text === 'PAM task 05'), 'the first project is no longer listed')
  const added = await scrollTo(byText('Added'), 'the Added heading')
  const kept = await scrollTo(candidate('PAM task 03'), 'the tick under Added')
  check(!!added && kept.checked, 'the tick is kept under Added')
  d.shot('added')
  await scrollTo((nodes) => nodes.find((n) => /to place · /.test(n.text ?? '')), 'the meter')
  const meter = meterText(d.dump())
  const count = (text) => Number(/^(\d+)/.exec(text)?.[1] ?? -1)
  check(count(meter) === count(meterBefore) + 1, `the meter counts the tick (${meterBefore} -> ${meter})`)

  // Finding by title.
  const field = await scrollTo((nodes) => nodes.find((n) => n.class === 'android.widget.EditText'), 'the find field')
  await tapNode(field, 700)
  await d.typeSlow('pam task 1', { chunk: 4 })
  await hideKeyboard()
  await waitFor(textHas('4 open tasks match'), 'the found count')
  const found = await titlesBelow('PAM task')
  check(['PAM task 10', 'PAM task 11', 'PAM task 12', 'PAM task 13'].every((t) => found.has(t)) && !found.has('PAM task 05'), 'finding lists the titles that hold the text')
  d.shot('found')
  const nodes = d.dump()
  // The list below the session's header: the day toggle above it is the header's own (plan-my-day.mjs covers it).
  const header = nodes.find((n) => n.text?.includes('of 4 · Choose'))
  const findings = audit(nodes).filter((f) => {
    const y1 = Number(/\[\d+,(\d+)\]/.exec(f.bounds)?.[1] ?? 0)
    return !header || y1 > header.y2
  })
  printFindings('choose-add-more', findings, `${d.OUT}/a11y`)
  check(findings.length === 0, `no a11y findings on the Choose list (${findings.length})`)

  await tapNode(await waitFor(byDesc('Exit Plan my day'), 'the X'), 1200)
} catch (e) {
  failures++
  console.log(`FAIL ${e.message}`)
  try { d.shot('error') } catch { /* ignore */ }
} finally {
  await cleanUp().catch((e) => console.log(`clean-up: ${e.message}`))
  if (plannerWas === false) await setPlanner(false).catch((e) => console.log(`planner switch: ${e.message}`))
}

console.log(failures ? `${failures} failed` : 'all passed')
process.exit(failures ? 1 : 0)
