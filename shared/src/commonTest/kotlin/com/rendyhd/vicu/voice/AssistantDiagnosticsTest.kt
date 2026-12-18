package com.rendyhd.vicu.voice

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TestTimeSource

class AssistantDiagnosticsTest {
    @Test
    fun recordsTimedEventsWithinActiveRunAndIgnoresOutsideRuns() {
        AssistantDiagnostics.clear()
        AssistantDiagnostics.note("ignored_before_run")
        assertFalse(AssistantDiagnostics.isActive())
        assertTrue(AssistantDiagnostics.formatRuns().contains("no assistant button runs"))

        val clock = TestTimeSource()
        AssistantDiagnostics.beginRun("12-18 21:00:00", "trigger action=VOICE_COMMAND", clock)
        assertTrue(AssistantDiagnostics.isActive())
        clock += 140.milliseconds
        AssistantDiagnostics.note("headset_wait ms=140 matched=true")
        clock += 25.milliseconds
        AssistantDiagnostics.endRun("outcome=added")
        assertFalse(AssistantDiagnostics.isActive())
        clock += 50.milliseconds
        AssistantDiagnostics.note("ignored_after_end")

        val text = AssistantDiagnostics.formatRuns()
        assertTrue(text.contains("--- Run #1 (12-18 21:00:00) ---"))
        assertTrue(text.contains("+0ms trigger action=VOICE_COMMAND"))
        assertTrue(text.contains("+140ms headset_wait ms=140 matched=true"))
        assertTrue(text.contains("+165ms outcome=added"))
        assertFalse(text.contains("ignored_before_run"))
        assertFalse(text.contains("ignored_after_end"))

        AssistantDiagnostics.clear()
    }

    @Test
    fun keepsOnlyLastMaxRunsAndRespectsLineCap() {
        AssistantDiagnostics.clear()
        val clock = TestTimeSource()
        repeat(AssistantDiagnostics.MAX_RUNS + 3) { i ->
            AssistantDiagnostics.beginRun("t$i", "run_$i", clock)
            AssistantDiagnostics.endRun("done_$i")
        }
        val formatted = AssistantDiagnostics.formatRuns()
        assertFalse(formatted.contains("run_0"))
        assertFalse(formatted.contains("run_2"))
        assertTrue(formatted.contains("run_3"))
        assertTrue(formatted.contains("run_${AssistantDiagnostics.MAX_RUNS + 2}"))

        AssistantDiagnostics.clear()
        AssistantDiagnostics.beginRun("cap", "start", clock)
        repeat(AssistantDiagnostics.MAX_LINES_PER_RUN + 20) { i ->
            AssistantDiagnostics.note("line_$i")
        }
        AssistantDiagnostics.endRun("end")
        val lines = AssistantDiagnostics.formatRuns().lines().drop(1)
        assertEquals(AssistantDiagnostics.MAX_LINES_PER_RUN, lines.size)

        AssistantDiagnostics.clear()
    }
}
