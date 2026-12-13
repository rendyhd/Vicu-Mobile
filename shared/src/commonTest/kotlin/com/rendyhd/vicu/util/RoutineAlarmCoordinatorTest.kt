package com.rendyhd.vicu.util

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

class RoutineAlarmCoordinatorTest {

    private class InMemoryRoutineRegistry(
        initial: Map<Int, Long> = emptyMap(),
        private var swept: Boolean = true,
    ) : RoutineAlarmRegistry {
        var entries: Map<Int, Long> = initial
        override fun load(): Map<Int, Long> = entries
        override fun save(entries: Map<Int, Long>) {
            this.entries = entries.toMap()
        }
        override fun isLegacySweepDone(): Boolean = swept
        override fun markLegacySweepDone() {
            swept = true
        }
    }

    private class FakeBackend(private val failAfter: Int = Int.MAX_VALUE) : RoutineAlarmBackend {
        val live = LinkedHashMap<Int, RoutineAlarmSpec>()
        val cancelled = mutableListOf<Int>()
        private var scheduledCalls = 0

        override fun schedule(spec: RoutineAlarmSpec, requestCode: Int) {
            scheduledCalls++
            if (scheduledCalls > failAfter) {
                throw IllegalStateException("Maximum limit of concurrent alarms 500 reached")
            }
            live[requestCode] = spec
        }

        override fun cancel(requestCode: Int) {
            cancelled += requestCode
            live.remove(requestCode)
        }
    }

    private val zone = TimeZone.UTC

    private fun spec(day: Int, hour: Int = 8, followUp: Boolean = false, id: String = "vitamins"): RoutineAlarmSpec {
        val date = "2026-10-${day.toString().padStart(2, '0')}"
        val local = LocalDateTime.parse("${date}T${hour.toString().padStart(2, '0')}:00")
        return RoutineAlarmSpec(
            occurrenceKey = "$id:$date:morning",
            routineId = id,
            title = "Vitamins",
            date = date,
            slotId = "morning",
            triggerAt = local.toInstant(zone),
            localTriggerAt = local,
            followUp = followUp,
        )
    }

    @Test
    fun `partial AlarmManager failure persists alarms registered before the error so none are orphaned`() = runTest {
        val registry = InMemoryRoutineRegistry()
        val backend = FakeBackend(failAfter = 2)
        val coordinator = RoutineAlarmCoordinator(registry, backend, maxAlarms = 10)

        val scheduled = coordinator.reschedule(
            enabled = true,
            specsProvider = { listOf(spec(12), spec(13), spec(14), spec(15)) },
        )

        assertEquals(2, scheduled)
        assertEquals(2, backend.live.size)
        assertEquals(backend.live.keys, registry.entries.keys, "already-registered alarms must be persisted")

        // A later cancelAll cancels every alarm that was actually registered before the failure.
        coordinator.cancelAll()
        assertTrue(backend.live.isEmpty())
        assertTrue(registry.entries.isEmpty())
    }

    @Test
    fun `first run sweeps legacy 45-day alarms once and then skips subsequent sweeps`() = runTest {
        val registry = InMemoryRoutineRegistry(swept = false)
        val backend = FakeBackend()
        val legacySpec = spec(25)
        val legacyCode = RoutineAlarmCoordinator.requestCode(legacySpec.occurrenceKey, legacySpec.followUp)
        backend.live[legacyCode] = legacySpec
        val coordinator = RoutineAlarmCoordinator(registry, backend, maxAlarms = 10)

        var legacyReads = 0
        coordinator.reschedule(
            enabled = true,
            specsProvider = { listOf(spec(12)) },
            legacySpecsProvider = {
                legacyReads++
                listOf(spec(12), legacySpec)
            },
        )

        assertEquals(1, legacyReads)
        assertTrue(legacyCode in backend.cancelled, "orphaned legacy alarm is cancelled")
        assertEquals(setOf(RoutineAlarmCoordinator.requestCode(spec(12).occurrenceKey, false)), backend.live.keys)
        assertTrue(registry.isLegacySweepDone())

        coordinator.reschedule(
            enabled = true,
            specsProvider = { listOf(spec(12)) },
            legacySpecsProvider = {
                legacyReads++
                listOf(legacySpec)
            },
        )
        assertEquals(1, legacyReads, "legacy sweep runs only once")
    }

    @Test
    fun `topUpIfLow preserves existing future follow-ups and extends window only when coverage is low`() = runTest {
        val registry = InMemoryRoutineRegistry()
        val backend = FakeBackend()
        val coordinator = RoutineAlarmCoordinator(registry, backend, maxAlarms = 10)

        val followUp = spec(12, hour = 9, followUp = true)
        val followUpCode = RoutineAlarmCoordinator.requestCode(followUp.occurrenceKey, true)
        val tomorrow = spec(13, hour = 8)
        val day3 = spec(14, hour = 8)
        coordinator.reschedule(enabled = true, specsProvider = { listOf(followUp, tomorrow) })
        backend.cancelled.clear()

        // Coverage is 24h < 36h: topUp adds day3 WITHOUT cancelling the still-future followUp.
        val now = Instant.parse("2026-10-12T08:10:00Z").toEpochMilliseconds()
        val added = coordinator.topUpIfLow(
            enabled = true,
            nowMillis = now,
            minCoverageMillis = 36.hours.inWholeMilliseconds,
            specsProvider = { listOf(tomorrow, day3) },
        )

        assertEquals(1, added)
        assertTrue(backend.cancelled.isEmpty(), "live follow-up must not be cancelled by top-up")
        assertTrue(followUpCode in backend.live, "same-day follow-up remains armed")
        assertTrue(RoutineAlarmCoordinator.requestCode(day3.occurrenceKey, false) in backend.live)

        // Now coverage is > 36h: topUp is a no-op and does not even invoke specsProvider.
        var providerCalls = 0
        val addedAgain = coordinator.topUpIfLow(
            enabled = true,
            nowMillis = now,
            minCoverageMillis = 36.hours.inWholeMilliseconds,
            specsProvider = {
                providerCalls++
                listOf(spec(15))
            },
        )
        assertEquals(0, addedAgain)
        assertEquals(0, providerCalls)
    }

    @Test
    fun `concurrent reschedules serialize without leaving orphaned alarms`() = runTest {
        val registry = InMemoryRoutineRegistry()
        val backend = FakeBackend()
        val coordinator = RoutineAlarmCoordinator(registry, backend, maxAlarms = 10)

        listOf(
            async { coordinator.reschedule(enabled = true, specsProvider = { listOf(spec(12), spec(13)) }) },
            async { coordinator.reschedule(enabled = true, specsProvider = { listOf(spec(14)) }) },
        ).awaitAll()

        assertEquals(backend.live.keys, registry.entries.keys)
    }
}
