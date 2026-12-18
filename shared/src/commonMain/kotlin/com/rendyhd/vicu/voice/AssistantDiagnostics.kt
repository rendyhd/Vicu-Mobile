package com.rendyhd.vicu.voice

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/**
 * In-memory diagnostics for the Android assistant button: keeps the last few presses with
 * millisecond timings and audio-routing state so Bluetooth headset and mic-startup issues can be
 * diagnosed in release builds too.
 *
 * Privacy boundary: never stores spoken words, task titles, project names, server URLs, device
 * names, or Bluetooth MAC addresses — only device type names, audio modes, boolean/exception-type
 * results, signal level buckets, and elapsed milliseconds. Never written to disk or backed up.
 */
object AssistantDiagnostics {
    const val MAX_RUNS = 5
    const val MAX_LINES_PER_RUN = 80

    private data class Run(
        val number: Int,
        val startedAtLabel: String,
        val startMark: TimeMark,
        val active: Boolean,
        val lines: List<String>,
    )

    private data class Snapshot(
        val nextNumber: Int = 1,
        val runs: List<Run> = emptyList(),
    )

    private val state = MutableStateFlow(Snapshot())

    /** Starts a new assistant button run; closes any prior active run first. */
    fun beginRun(startedAtLabel: String, firstEvent: String, timeSource: TimeSource = TimeSource.Monotonic) {
        val mark = timeSource.markNow()
        state.update { current ->
            val closed = current.runs.map { if (it.active) it.copy(active = false) else it }
            val run = Run(
                number = current.nextNumber,
                startedAtLabel = startedAtLabel,
                startMark = mark,
                active = true,
                lines = listOf("+0ms $firstEvent"),
            )
            Snapshot(
                nextNumber = current.nextNumber + 1,
                runs = (closed + run).takeLast(MAX_RUNS),
            )
        }
    }

    /** Appends a timed event to the active run; no-op when no assistant button run is active. */
    fun note(event: String) {
        state.update { current ->
            val last = current.runs.lastOrNull() ?: return@update current
            if (!last.active || last.lines.size >= MAX_LINES_PER_RUN) return@update current
            val elapsed = last.startMark.elapsedNow().inWholeMilliseconds
            val updated = last.copy(lines = last.lines + "+${elapsed}ms $event")
            current.copy(runs = current.runs.dropLast(1) + updated)
        }
    }

    /** Records the final line of the active run and marks it finished. */
    fun endRun(outcome: String) {
        state.update { current ->
            val last = current.runs.lastOrNull() ?: return@update current
            if (!last.active) return@update current
            val elapsed = last.startMark.elapsedNow().inWholeMilliseconds
            val lines = if (last.lines.size < MAX_LINES_PER_RUN) last.lines + "+${elapsed}ms $outcome" else last.lines
            val updated = last.copy(active = false, lines = lines)
            current.copy(runs = current.runs.dropLast(1) + updated)
        }
    }

    /** True while an assistant button run is recording events. */
    fun isActive(): Boolean = state.value.runs.lastOrNull()?.active == true

    /** Formats recorded runs (oldest to newest) for copying into a bug report. */
    fun formatRuns(): String {
        val runs = state.value.runs
        if (runs.isEmpty()) return "(no assistant button runs recorded yet)" // i18n-ignore: diagnostic log for issue tracker
        return runs.joinToString("\n\n") { run ->
            buildString {
                append("--- Run #").append(run.number) // i18n-ignore: diagnostic log
                if (run.startedAtLabel.isNotBlank()) append(" (").append(run.startedAtLabel).append(")")
                append(" ---\n")
                append(run.lines.joinToString("\n"))
            }
        }
    }

    fun clear() {
        state.value = Snapshot()
    }
}
