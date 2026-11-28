package com.rendyhd.vicu.ui.screens.review

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.review_pill_ago
import com.rendyhd.vicu.resources.review_pill_due
import com.rendyhd.vicu.resources.review_pill_never
import com.rendyhd.vicu.util.ReviewState
import com.rendyhd.vicu.util.ReviewStatus

/** The staleness pill of a Review row: its text and whether it is the one amber state. */
data class StalenessPill(val text: UiText, val amber: Boolean)

/**
 * A project that was never reviewed is grey, not an alarm; an overdue review is the one amber state
 * ("Due"); anything else says how long ago. The same rule as the desktop `formatStalenessPill`.
 */
fun stalenessPill(status: ReviewStatus): StalenessPill = when {
    status.metadata.state == ReviewState.NEVER -> StalenessPill(UiText.Res(Res.string.review_pill_never), amber = false)
    status.isOverdue -> StalenessPill(UiText.Res(Res.string.review_pill_due), amber = true)
    else -> StalenessPill(UiText.Res(Res.string.review_pill_ago, (status.daysSinceReviewed ?: 0).toInt()), amber = false)
}
