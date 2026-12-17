package com.rendyhd.vicu.data.repository

import com.rendyhd.vicu.data.local.BehaviorPrefsStore
import com.rendyhd.vicu.util.RepeatPattern
import com.rendyhd.vicu.util.RepeatPatterns
import com.rendyhd.vicu.util.pro.ProLayer
import com.rendyhd.vicu.util.pro.ProPrefs
import com.rendyhd.vicu.util.pro.RepeatRule
import com.rendyhd.vicu.util.pro.RuleChange
import kotlinx.coroutines.flow.first

/**
 * Pro's repeat rules as completing a task reads and changes them (docs/cross-app-semantics-v1.md
 * section 21.13): only while the availability layer is on. The picker writes them through
 * [ProPreferences].
 */
class RepeatRuleStore(
    private val behaviorPrefs: BehaviorPrefsStore,
    private val synced: SyncedEntries,
) {
    /** The rule completing [taskId] follows; null while Pro's availability layer is off. */
    suspend fun of(taskId: Long): RepeatRule? =
        if (taskId > 0L && behaviorPrefs.getPrefs().first().isProEnabled(ProLayer.AVAILABILITY)) stored(taskId) else null

    private suspend fun stored(taskId: Long): RepeatRule? =
        ProPrefs.readRepeatRule(synced.entries.first()[ProPrefs.repeatRuleKey(taskId)])

    private suspend fun storedPattern(taskId: Long): RepeatPattern? =
        RepeatPatterns.read(synced.entries.first()[RepeatPatterns.keyOf(taskId)])

    /**
     * Stores what the completion of [taskId], which followed [rule], made of it; at the end the set
     * days go with the rule. Returns what Undo puts back, or null when nothing changed.
     */
    suspend fun apply(taskId: Long, rule: RepeatRule, change: RuleChange): RuleUndo? = when (change) {
        RuleChange.Unchanged -> null
        is RuleChange.Set -> {
            synced.set(ProPrefs.repeatRuleKey(taskId), change.rule.toJson())
            RuleUndo(rule, change.rule, pattern = null)
        }
        RuleChange.Removed -> {
            val pattern = storedPattern(taskId)
            synced.setAll(mapOf(ProPrefs.repeatRuleKey(taskId) to null, RepeatPatterns.keyOf(taskId) to null))
            RuleUndo(rule, null, pattern)
        }
    }

    /** Undo of [apply]. A rule or set days chosen since are kept. */
    suspend fun restore(taskId: Long, undo: RuleUndo) {
        if (stored(taskId) != undo.after) return
        val values = buildMap {
            put(ProPrefs.repeatRuleKey(taskId), undo.before.toJson())
            if (undo.pattern != null && storedPattern(taskId) == null) put(RepeatPatterns.keyOf(taskId), RepeatPatterns.write(undo.pattern))
        }
        synced.setAll(values)
    }

    /** The rule before and after a completion ([after] null: it ended), and the set days that went with it. */
    class RuleUndo(val before: RepeatRule, val after: RepeatRule?, val pattern: RepeatPattern?)
}
