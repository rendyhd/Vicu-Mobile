package com.rendyhd.vicu.ui.components.picker

import com.rendyhd.vicu.i18n.UiText
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.when_choice_in_2_days
import com.rendyhd.vicu.resources.when_choice_in_3_days
import com.rendyhd.vicu.resources.when_choice_next_month
import com.rendyhd.vicu.resources.when_choice_next_week
import com.rendyhd.vicu.resources.when_choice_this_evening
import com.rendyhd.vicu.resources.when_choice_this_weekend
import com.rendyhd.vicu.resources.when_choice_today
import com.rendyhd.vicu.resources.when_choice_tomorrow
import com.rendyhd.vicu.resources.when_choice_tomorrow_morning
import com.rendyhd.vicu.resources.when_move_days
import com.rendyhd.vicu.resources.when_move_months
import com.rendyhd.vicu.resources.when_move_weeks
import com.rendyhd.vicu.util.DayChoiceId
import com.rendyhd.vicu.util.MoveStep
import com.rendyhd.vicu.util.WhenQuickChoice

// The names of the When choices on screen. The rules (util/WhenChoices.kt, util/WhenLogic.kt) keep
// the contract's English labels, which the fixtures pin; a screen shows these.

/** "Today", "This evening", ...: a day choice (contract section 23.2) in the catalog. */
fun DayChoiceId.labelText(): UiText = UiText.Res(
    when (this) {
        DayChoiceId.TODAY -> Res.string.when_choice_today
        DayChoiceId.THIS_EVENING -> Res.string.when_choice_this_evening
        DayChoiceId.TOMORROW -> Res.string.when_choice_tomorrow
        DayChoiceId.TOMORROW_MORNING -> Res.string.when_choice_tomorrow_morning
        DayChoiceId.THIS_WEEKEND -> Res.string.when_choice_this_weekend
        DayChoiceId.NEXT_WEEK -> Res.string.when_choice_next_week
        DayChoiceId.IN_2_DAYS -> Res.string.when_choice_in_2_days
        DayChoiceId.IN_3_DAYS -> Res.string.when_choice_in_3_days
        DayChoiceId.NEXT_MONTH -> Res.string.when_choice_next_month
    },
)

/** "+1 day", "+2 weeks", "+1 month": a Move by step (section 23.3) in the catalog. */
fun MoveStep.labelText(): UiText = when {
    months > 0 -> UiText.Plural(Res.plurals.when_move_months, months)
    days % 7 == 0 -> UiText.Plural(Res.plurals.when_move_weeks, days / 7)
    else -> UiText.Plural(Res.plurals.when_move_days, days)
}

/** The guided sessions' four quick choices (contract 14.3), named like the day choices. */
fun WhenQuickChoice.labelText(): UiText = when (id) {
    WhenQuickChoice.Id.TODAY -> DayChoiceId.TODAY.labelText()
    WhenQuickChoice.Id.TOMORROW -> DayChoiceId.TOMORROW.labelText()
    WhenQuickChoice.Id.WEEKEND -> DayChoiceId.THIS_WEEKEND.labelText()
    WhenQuickChoice.Id.NEXT_WEEK -> DayChoiceId.NEXT_WEEK.labelText()
}
