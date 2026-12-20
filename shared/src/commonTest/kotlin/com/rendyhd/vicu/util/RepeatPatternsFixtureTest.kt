package com.rendyhd.vicu.util

import com.rendyhd.vicu.domain.model.Task
import com.rendyhd.vicu.domain.model.TaskReminder
import com.rendyhd.vicu.util.pro.ProPrefs
import com.rendyhd.vicu.util.pro.RepeatRules
import com.rendyhd.vicu.util.pro.RuleChange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long

/**
 * Every `repeatPatterns` vector of cross-app-semantics-v1.json (section 27), in the contract's zones.
 * The desktop runs the same (`repeat-pattern-suite.ts`).
 */
class RepeatPatternsFixtureTest {
    private val vectors = Json.parseToJsonElement(CrossAppFixture.readTestFixture("cross-app-semantics-v1.json"))
        .jsonObject.getValue("repeatPatterns").jsonObject

    private val zones = listOf("Pacific/Auckland", "America/New_York", "Europe/Amsterdam").map(TimeZone::of)

    private fun list(key: String) = vectors.getValue(key).jsonArray.map { it.jsonObject }
    private fun JsonObject.text(key: String): String? = get(key)?.jsonPrimitive?.contentOrNull
    private fun JsonObject.pattern(): RepeatPattern = RepeatPatterns.read(getValue("pattern"))!!

    private fun local(text: String, zone: TimeZone): Instant = LocalDateTime.parse(text).toInstant(zone)

    private fun task(fields: JsonObject, zone: TimeZone) = Task(
        id = 1,
        title = "Task",
        dueDate = fields.text("due")?.let { local(it, zone).toString() }.orEmpty(),
        startDate = fields.text("start")?.let { local(it, zone).toString() }.orEmpty(),
        endDate = fields.text("end")?.let { local(it, zone).toString() }.orEmpty(),
        repeatAfter = fields["repeat_after"]?.jsonPrimitive?.long ?: 0,
        repeatMode = fields["repeat_mode"]?.jsonPrimitive?.int ?: 0,
        reminders = fields["reminders"]?.jsonArray.orEmpty().map {
            val reminder = it.jsonObject
            TaskReminder(
                reminder = reminder.text("reminder")?.let { at -> local(at, zone).toString() }.orEmpty(),
                relativePeriod = reminder["relative_period"]?.jsonPrimitive?.long ?: 0,
                relativeTo = reminder.text("relative_to").orEmpty(),
            )
        },
    )

    /** The patch a vector names, as this app writes it (`relative_period` always goes with a reminder). */
    private fun patch(expected: JsonElement?, zone: TimeZone): JsonObject? {
        val fields = expected as? JsonObject ?: return null
        val out = LinkedHashMap<String, JsonElement>()
        for ((from, to) in listOf("due" to "due_date", "start" to "start_date", "end" to "end_date")) {
            fields.text(from)?.let { out[to] = JsonPrimitive(local(it, zone).toString()) }
        }
        fields["reminders"]?.jsonArray?.let { reminders ->
            out["reminders"] = JsonArray(
                reminders.map {
                    val reminder = it.jsonObject
                    val at = reminder.text("reminder")?.let { text -> mapOf("reminder" to JsonPrimitive(local(text, zone).toString())) }.orEmpty()
                    JsonObject(mapOf("relative_period" to JsonPrimitive(0)) + reminder + at)
                },
            )
        }
        return JsonObject(out)
    }

    @Test
    fun read() {
        for (v in list("read")) {
            val pattern = RepeatPatterns.read(v["value"])
            assertEquals(v["expect"].takeIf { it !is JsonNull }, pattern?.let(RepeatPatterns::write), v.toString())
        }
    }

    @Test
    fun repeat() {
        for (v in list("repeat")) {
            val pattern = v.pattern()
            val plain = v.getValue("plain").jsonPrimitive.boolean
            assertEquals(
                PatternRepeat(v.getValue("repeat_after").jsonPrimitive.long, v.getValue("repeat_mode").jsonPrimitive.int, plain),
                RepeatPatterns.repeatOf(pattern),
                v.toString(),
            )
            assertEquals(pattern.takeUnless { plain }, RepeatPatterns.stored(pattern))
        }
        for (v in list("applies")) {
            val applies = RepeatPatterns.applies(v.pattern(), v.getValue("repeat_after").jsonPrimitive.long, v.getValue("repeat_mode").jsonPrimitive.int)
            assertEquals(v.getValue("expect").jsonPrimitive.boolean, applies, v.toString())
        }
    }

    @Test
    fun days() {
        for (v in list("first")) {
            assertEquals(v.text("expect"), RepeatPatterns.firstDay(v.pattern(), LocalDate.parse(v.text("from")!!)).toString(), v.toString())
        }
        for (v in list("next")) {
            assertEquals(v.text("expect"), RepeatPatterns.nextDay(v.pattern(), LocalDate.parse(v.text("after")!!)).toString(), v.toString())
        }
    }

    @Test
    fun complete() {
        for (zone in zones) for (v in list("complete")) {
            val patch = RepeatPatterns.completion(task(v.getValue("task").jsonObject, zone), v.pattern(), local(v.text("now")!!, zone), zone)
            assertEquals(patch(v["expect"], zone), patch, "$zone: ${v.text("name")}")
        }
    }

    @Test
    fun withProsRule() {
        for (zone in zones) {
            for (v in list("rule")) {
                val name = "$zone: ${v.text("name")}"
                val plan = RepeatRules.completionPlan(
                    task(v.getValue("task").jsonObject, zone),
                    ProPrefs.readRepeatRule(v["rule"]),
                    local(v.text("now")!!, zone),
                    zone,
                    v.pattern(),
                )
                assertEquals(v["patches"], JsonArray(plan.patches), name)
                val after: JsonElement = when (val change = plan.rule) {
                    RuleChange.Unchanged -> JsonPrimitive("unchanged")
                    RuleChange.Removed -> JsonNull
                    is RuleChange.Set -> change.rule.toJson()
                }
                assertEquals(v["ruleAfter"], after, name)
                assertEquals(v.getValue("catchUp").jsonPrimitive.boolean, plan.catchUp, name)
            }
            for (v in list("catchUp")) {
                val patch = RepeatRules.catchUpPatch(
                    task(v.getValue("task").jsonObject, zone),
                    LocalDate.parse(v.text("today")!!),
                    v.text("until"),
                    zone,
                    v.pattern(),
                )
                assertEquals(patch(v["expect"], zone), patch, "$zone: ${v.text("name")}")
            }
        }
    }

    @Test
    fun text() {
        for (v in list("text")) assertEquals(v.text("expect"), RepeatPatterns.text(v.pattern()))
    }

    @Test
    fun `a key names its task`() {
        assertEquals(42L, RepeatPatterns.taskIdOf("repeat_pattern.42"))
        assertEquals(-3L, RepeatPatterns.taskIdOf("repeat_pattern.-3"))
        for (key in listOf("repeat_pattern.", "repeat_pattern.0", "repeat_pattern.4x", "repeat_rule.4")) assertNull(RepeatPatterns.taskIdOf(key), key)
    }

    @Test
    fun `weekly completion on legacy midnight date-only does not skip today`() {
        for (zone in zones) {
            val mondayMidnight = local("2026-10-05T00:00:00", zone)
            val tuesdayMorning = local("2026-10-06T09:00:00", zone)
            val next = RepeatPatterns.nextDue(RepeatPatterns.WEEKDAYS, mondayMidnight, tuesdayMorning, zone)
            assertEquals(local("2026-10-06T23:59:59", zone), next, zone.toString())
        }
    }
}
