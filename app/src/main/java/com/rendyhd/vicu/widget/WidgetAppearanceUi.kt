package com.rendyhd.vicu.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.R
import kotlin.math.roundToInt

private fun WidgetBackground.labelRes(): Int = when (this) {
    WidgetBackground.APP -> R.string.widget_background_app
    WidgetBackground.NEUTRAL -> R.string.widget_background_neutral
    WidgetBackground.BLACK -> R.string.widget_background_black
    WidgetBackground.WHITE -> R.string.widget_background_white
}

private fun WidgetTextSize.labelRes(): Int = when (this) {
    WidgetTextSize.SMALL -> R.string.widget_text_size_small
    WidgetTextSize.DEFAULT -> R.string.widget_text_size_default
    WidgetTextSize.LARGE -> R.string.widget_text_size_large
}

/**
 * The Appearance settings of a widget: its background, the background's opacity and, for a widget
 * with text ([showTextSize]), the text size. The swatches show what the widget would draw in the
 * phone's theme now, which is the theme the widget follows (not the app's own theme setting).
 */
@Composable
internal fun WidgetAppearanceSettings(
    appearance: WidgetAppearance,
    onChange: (WidgetAppearance) -> Unit,
    showTextSize: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val night = isSystemInDarkTheme()
    val schemes by produceState(widgetSchemes(context, useDeviceColors = false)) {
        value = loadWidgetSchemes(context)
    }

    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.widget_config_background),
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp).selectableGroup()) {
            WidgetBackground.entries.forEach { background ->
                val toned = schemes.toned(background.tone)
                val swatch = remember(schemes, background, night) {
                    widgetBackgroundColors(background, toned) {
                        toned.toColorProviders().widgetBackground.dayNight(context)
                    }.of(night)
                }
                BackgroundSwatch(
                    label = stringResource(background.labelRes()),
                    color = swatch,
                    markColor = (if (night) toned.dark else toned.light).onSurface,
                    selected = appearance.background == background,
                    onClick = { onChange(appearance.copy(background = background)) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        val opacityLabel = stringResource(R.string.widget_config_opacity)
        val opacityValue = stringResource(R.string.widget_config_opacity_value, appearance.shownOpacity)
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(opacityLabel, modifier = Modifier.weight(1f))
            Text(opacityValue, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(
            value = appearance.shownOpacity.toFloat(),
            onValueChange = { onChange(appearance.copy(opacity = WidgetAppearance.snapOpacity(it.roundToInt()))) },
            valueRange = 0f..WidgetAppearance.OPAQUE.toFloat(),
            // The stops between the two ends.
            steps = WidgetAppearance.OPACITY_STOPS.size - 2,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).semantics {
                contentDescription = opacityLabel
                stateDescription = opacityValue
            },
        )

        if (showTextSize) {
            Text(
                text = stringResource(R.string.widget_config_text_size),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            ) {
                WidgetTextSize.entries.forEachIndexed { index, size ->
                    SegmentedButton(
                        selected = appearance.textSize == size,
                        onClick = { onChange(appearance.copy(textSize = size)) },
                        shape = SegmentedButtonDefaults.itemShape(index, WidgetTextSize.entries.size),
                    ) {
                        Text(stringResource(size.labelRes()), maxLines = 1)
                    }
                }
            }
        }
    }
}

/** One background to choose: the colour itself, ringed and ticked when it is the widget's. */
@Composable
private fun BackgroundSwatch(
    label: String,
    color: Color,
    markColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val outer = RoundedCornerShape(16.dp)
    val inner = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(inner)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .then(if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, outer) else Modifier)
                .padding(5.dp)
                .clip(inner)
                .background(color)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, inner),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = markColor,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else null,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
    }
}
