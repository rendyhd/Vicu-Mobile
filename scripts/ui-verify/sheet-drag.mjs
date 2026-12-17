// sheet-drag.mjs (issue 145): a bottom sheet as tall as the screen moves as one piece when it is
// dragged. With Material's own insets its title stood still for the first 50 dp while the sheet moved
// under it (`VicuBottomSheet` has the reason). A short screen makes the sheets fill it.
//
//   when     Schedule on a selected task: a list that scrolls over a pinned Done
//   repeat   the editor's Repeat: one column that scrolls
//   dates    Search, Date, Pick dates: no scrolling, Material's own drag handle
//
// Each is dragged by its handle and held at several distances. Nothing is changed.
//
//   node sheet-drag.mjs [--only when,repeat,dates]
import * as d from './droid.mjs'

d.setOutDir('sheet-drag')
const at = process.argv.indexOf('--only')
const only = at > 0 ? process.argv[at + 1].split(',') : null

// nav.mjs reads the screen size when it loads, so the short screen comes first.
const HEIGHT = 1300
d.sh(`wm size ${d.screen().width}x${HEIGHT}`)
await d.sleep(4000)
const v = await import('./nav.mjs')
const STATUS_BAR = v.px(54)

let failures = 0
function check(ok, what, detail = '') {
  console.log(`${ok ? 'PASS' : 'FAIL'} ${what}${detail ? `  (${detail})` : ''}`)
  if (!ok) failures++
}

/** A busy computer can stall the emulator: let it finish. */
async function settle() {
  for (let i = 0; i < 4; i++) {
    const wait = d.dump().find((n) => n.text === 'Wait')
    if (!wait) return
    await d.tap(wait.cx, wait.cy, 4000)
  }
}

const SHEETS = {
  async when() {
    await v.listWithRows()
    const row = v.firstRow().title
    await d.longPress(row.cx, row.cy)
    await d.tapDesc('More actions')
    await d.tapText('Schedule', { wait: 2500 })
  },
  async repeat() {
    await v.listWithRows()
    await v.openFirstTask()
    const { n } = await v.scrollFind((x) => /^Repeat$|^Repeats? |^(Daily|Weekly|Monthly|Yearly|Weekdays)$/.test(x.text ?? ''), 'Repeat')
    await d.tap(n.cx, n.cy, 2000)
  },
  async dates() {
    await v.nav('Inbox')
    await d.tapDesc('Search', { wait: 2000 })
    await d.tapText('Date', { wait: 1500 })
    await d.tapText('Pick dates', { exact: false, wait: 1500 })
  },
}

async function drag(name) {
  // The sheet is its own window, so the topmost text is its heading.
  const rest = d.dump().filter((n) => n.text).sort((a, b) => a.y1 - b.y1)
  const heading = rest[0]
  // The lowest text that stays on screen for a short drag moves with it.
  const low = [...rest].reverse().find((n) => n.y2 < HEIGHT - v.px(90) && rest.filter((x) => x.text === n.text).length === 1)
  check(heading.y1 < STATUS_BAR + v.px(80), `${name}: the sheet is as tall as the screen`, `"${heading.text}" at ${heading.y1}`)
  check(heading.y1 > STATUS_BAR, `${name}: its heading is clear of the status bar`)
  const x = Math.round(v.sc.width / 2)
  const from = heading.y1 - v.px(24)
  let y = from
  const result = []
  d.motionevent('DOWN', x, y)
  for (const distance of [40, 70, 100, 130, 160, 100, 40]) {
    while (y !== from + distance) {
      y += Math.sign(from + distance - y) * Math.min(15, Math.abs(from + distance - y))
      d.motionevent('MOVE', x, y)
    }
    await d.sleep(500)
    const nodes = d.dump()
    const moved = (n) => { const now = nodes.find((m) => m.text === n.text); return now ? now.y1 - n.y1 : null }
    result.push({ distance, top: moved(heading), low: moved(low) })
    if (distance === 130) d.shot(`${name}-held`)
  }
  d.motionevent('MOVE', x, from)
  d.motionevent('UP', x, from)
  await d.sleep(900)
  // Not compared with the finger: touches injected one by one move a sheet only half as far as one
  // real gesture does.
  check(result.every((r) => r.top > 0), `${name}: the heading moves from the start`, result.map((r) => `${r.distance}: ${r.top}/${r.low ?? '-'}`).join(', '))
  check(result.every((r) => r.low == null || Math.abs(r.top - r.low) <= 2), `${name}: "${low.text}" moves as far as "${heading.text}"`)
}

try {
  for (const [name, open] of Object.entries(SHEETS)) {
    if (only && !only.includes(name)) continue
    try {
      d.stop()
      await v.launch(6000)
      await settle()
      await v.denyPermissionPrompt()
      await open()
      d.shot(`${name}-rest`)
      await drag(name)
    } catch (e) {
      failures++
      console.log(`FAIL ${name}: ${e.message}`)
      try { d.shot(`error-${name}`) } catch { /* ignore */ }
    }
  }
} finally {
  d.sh('wm size reset')
  await d.sleep(2500)
  d.stop()
}

console.log(failures ? `${failures} check(s) failed` : 'all checks passed')
process.exit(failures ? 1 : 0)
