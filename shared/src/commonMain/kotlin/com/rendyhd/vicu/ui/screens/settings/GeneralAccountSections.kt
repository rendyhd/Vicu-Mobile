package com.rendyhd.vicu.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.data.local.RowDensity
import com.rendyhd.vicu.data.local.ThemeMode
import com.rendyhd.vicu.ui.theme.supportsDeviceColors
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.settings_account_auth_api_token
import com.rendyhd.vicu.resources.settings_account_auth_method
import com.rendyhd.vicu.resources.settings_account_auth_password
import com.rendyhd.vicu.resources.settings_account_auth_sso
import com.rendyhd.vicu.resources.settings_account_auth_unknown
import com.rendyhd.vicu.resources.settings_account_email
import com.rendyhd.vicu.resources.settings_account_server
import com.rendyhd.vicu.resources.settings_account_sign_out
import com.rendyhd.vicu.resources.settings_account_title
import com.rendyhd.vicu.resources.settings_account_username
import com.rendyhd.vicu.resources.settings_appearance_density_comfortable
import com.rendyhd.vicu.resources.settings_appearance_density_compact
import com.rendyhd.vicu.resources.settings_appearance_device_colors
import com.rendyhd.vicu.resources.settings_appearance_device_colors_description
import com.rendyhd.vicu.resources.settings_appearance_pure_black
import com.rendyhd.vicu.resources.settings_appearance_pure_black_description
import com.rendyhd.vicu.resources.settings_appearance_task_rows
import com.rendyhd.vicu.resources.settings_appearance_task_rows_description
import com.rendyhd.vicu.resources.settings_appearance_theme
import com.rendyhd.vicu.resources.settings_appearance_theme_dark
import com.rendyhd.vicu.resources.settings_appearance_theme_light
import com.rendyhd.vicu.resources.settings_appearance_theme_system
import com.rendyhd.vicu.resources.settings_appearance_title
import org.jetbrains.compose.resources.stringResource

internal fun LazyListScope.accountSection(
    state: SettingsUiState,
    openDialog: (SettingsDialog) -> Unit,
) {
    item(key = "account_header") {
        SectionHeader(icon = Icons.Outlined.Person, title = stringResource(Res.string.settings_account_title))
    }

    item(key = "account_info") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            if (state.username.isNotBlank()) {
                InfoRow(label = stringResource(Res.string.settings_account_username), value = state.username)
            }
            if (state.email.isNotBlank()) {
                InfoRow(label = stringResource(Res.string.settings_account_email), value = state.email)
            }
            InfoRow(
                label = stringResource(Res.string.settings_account_auth_method),
                value = when (state.authMethod) {
                    "oidc" -> stringResource(Res.string.settings_account_auth_sso)
                    "password" -> stringResource(Res.string.settings_account_auth_password)
                    "api_token" -> stringResource(Res.string.settings_account_auth_api_token)
                    else -> state.authMethod.ifBlank { stringResource(Res.string.settings_account_auth_unknown) }
                },
            )
            if (state.vikunjaUrl.isNotBlank()) {
                InfoRow(label = stringResource(Res.string.settings_account_server), value = state.vikunjaUrl)
            }
        }
    }

    item(key = "account_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

internal fun LazyListScope.appearanceSection(
    state: SettingsUiState,
    useDeviceColors: Boolean,
    pureBlack: Boolean,
    viewModel: SettingsViewModel,
) {
    item(key = "theme_header") {
        Text(
            text = stringResource(Res.string.settings_appearance_title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp),
        )
    }

    item(key = "theme_picker") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(
                text = stringResource(Res.string.settings_appearance_theme),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(modifier = Modifier.height(8.dp))
            @OptIn(ExperimentalMaterial3Api::class)
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier.fillMaxWidth(),
            ) {
                val options = listOf(
                    ThemeMode.System to stringResource(Res.string.settings_appearance_theme_system),
                    ThemeMode.Light to stringResource(Res.string.settings_appearance_theme_light),
                    ThemeMode.Dark to stringResource(Res.string.settings_appearance_theme_dark),
                )
                options.forEachIndexed { index, (mode, label) ->
                    SegmentedButton(
                        selected = state.themeMode == mode,
                        onClick = { viewModel.setThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    ) {
                        Text(label)
                    }
                }
            }
        }
    }

    // Pure black only changes the dark theme, so it is offered wherever that can be in use.
    if (state.themeMode != ThemeMode.Light) item(key = "pure_black") {
        SwitchRow(
            label = stringResource(Res.string.settings_appearance_pure_black),
            description = stringResource(Res.string.settings_appearance_pure_black_description),
            checked = pureBlack,
            onCheckedChange = viewModel::setPureBlack,
        )
    }

    if (supportsDeviceColors) item(key = "use_device_colors") {
        SwitchRow(
            label = stringResource(Res.string.settings_appearance_device_colors),
            description = stringResource(Res.string.settings_appearance_device_colors_description),
            checked = useDeviceColors,
            onCheckedChange = viewModel::setUseDeviceColors,
        )
    }

    item(key = "row_density") {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(text = stringResource(Res.string.settings_appearance_task_rows), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = stringResource(Res.string.settings_appearance_task_rows_description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            @OptIn(ExperimentalMaterial3Api::class)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val options = listOf(
                    RowDensity.COMPACT to stringResource(Res.string.settings_appearance_density_compact),
                    RowDensity.COMFORTABLE to stringResource(Res.string.settings_appearance_density_comfortable),
                )
                options.forEachIndexed { index, (density, label) ->
                    SegmentedButton(
                        selected = state.behaviorPrefs.rowDensity == density,
                        onClick = { viewModel.setRowDensity(density) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                    ) {
                        Text(label)
                    }
                }
            }
        }
    }

    item(key = "theme_divider") {
        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
    }
}

internal fun LazyListScope.signOutSection(
    openDialog: (SettingsDialog) -> Unit,
) {
    item(key = "logout") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = { openDialog(SettingsDialog.SignOut) })
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.AutoMirrored.Outlined.ExitToApp,
                contentDescription = stringResource(Res.string.settings_account_sign_out),
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = stringResource(Res.string.settings_account_sign_out),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.Medium,
            )
        }
    }

    item(key = "general_bottom_spacer") {
        Spacer(modifier = Modifier.height(32.dp))
    }
}
