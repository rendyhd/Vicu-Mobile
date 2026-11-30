package com.rendyhd.vicu.ui.components.shared

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.util.PRESET_COLORS
import com.rendyhd.vicu.util.parseHexColor
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.color_amber
import com.rendyhd.vicu.resources.color_blue
import com.rendyhd.vicu.resources.color_custom
import com.rendyhd.vicu.resources.color_indigo
import com.rendyhd.vicu.resources.color_lime
import com.rendyhd.vicu.resources.color_none
import com.rendyhd.vicu.resources.color_orange
import com.rendyhd.vicu.resources.color_purple
import com.rendyhd.vicu.resources.color_red
import com.rendyhd.vicu.resources.color_sky_blue
import com.rendyhd.vicu.resources.color_teal
import com.rendyhd.vicu.resources.color_yellow
import org.jetbrains.compose.resources.stringResource

/** What a screen reader calls a preset colour, in the catalog; the hex itself for another one. */
@Composable
private fun presetColorName(hex: String): String = when (hex) {
    "#e8384f" -> stringResource(Res.string.color_red)
    "#fd612c" -> stringResource(Res.string.color_orange)
    "#fd9a00" -> stringResource(Res.string.color_amber)
    "#eec300" -> stringResource(Res.string.color_yellow)
    "#a4cf30" -> stringResource(Res.string.color_lime)
    "#37c5ab" -> stringResource(Res.string.color_teal)
    "#20aaea" -> stringResource(Res.string.color_sky_blue)
    "#4186e0" -> stringResource(Res.string.color_blue)
    "#7a6ff0" -> stringResource(Res.string.color_indigo)
    "#aa62e3" -> stringResource(Res.string.color_purple)
    else -> hex
}

/** The hex form [IconColorPicker] compares by: lower case with a leading `#`, or empty. */
internal fun normalizedColorHex(hex: String): String {
    val trimmed = hex.trim().lowercase()
    return when {
        trimmed.isEmpty() -> ""
        trimmed.startsWith("#") -> trimmed
        else -> "#$trimmed"
    }
}

/** [hex] (normalized) when it is a colour but none of [PRESET_COLORS]: one picked elsewhere, such as on the desktop. */
internal fun otherColorHex(hex: String): String? =
    hex.takeIf { it.isNotEmpty() && it !in PRESET_COLORS && parseHexColor(it) != null }

/**
 * The colour of an icon: none (the surface's own content colour) or one of the project colours.
 * [selectedHex] is empty for none. Each swatch is a 48 dp radio target with the colour's name.
 * A colour that is none of them (picked on another device) gets a swatch of its own, so it shows
 * as chosen and stays on offer after another one is tapped.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconColorPicker(
    selectedHex: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = normalizedColorHex(selectedHex)
    // Kept as given, so choosing it again saves it unchanged.
    val currentOther = selectedHex.takeIf { otherColorHex(selected) != null }
    val initialOther = remember { currentOther }
    val other = currentOther ?: initialOther
    FlowRow(modifier = modifier.selectableGroup()) {
        ColorSwatch(name = stringResource(Res.string.color_none), color = null, selected = selected.isEmpty(), onClick = { onSelect("") })
        PRESET_COLORS.forEach { hex ->
            ColorSwatch(
                name = presetColorName(hex),
                color = parseHexColor(hex),
                selected = selected == hex,
                onClick = { onSelect(hex) },
            )
        }
        if (other != null) {
            ColorSwatch(
                name = stringResource(Res.string.color_custom),
                color = parseHexColor(other),
                selected = selected == normalizedColorHex(other),
                onClick = { onSelect(other) },
            )
        }
    }
}

@Composable
private fun ColorSwatch(name: String, color: Color?, selected: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .size(48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        // Selected: a thick ring in the content colour. None is a hollow circle.
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .then(if (color != null) Modifier.background(color) else Modifier)
                .then(
                    when {
                        selected -> Modifier.border(3.dp, scheme.onSurface, CircleShape)
                        color == null -> Modifier.border(1.dp, scheme.outline, CircleShape)
                        else -> Modifier
                    },
                ),
        )
    }
}
