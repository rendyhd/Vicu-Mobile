package com.rendyhd.vicu.ui.components.location

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.location_always_hint
import com.rendyhd.vicu.resources.location_continue
import com.rendyhd.vicu.resources.location_disclosure
import com.rendyhd.vicu.resources.location_not_now
import com.rendyhd.vicu.resources.location_privacy
import com.rendyhd.vicu.resources.location_title
import org.jetbrains.compose.resources.stringResource

/**
 * Explains the location permission before the system asks; shown while the view model says so.
 * The disclosure is what Google Play asks for before an app requests background location: it names
 * the data, that it is used while the app is closed, and why.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocationDisclosureSheet(viewModel: PlacesViewModel) {
    val shown by viewModel.disclosureShown.collectAsStateWithLifecycle()
    if (!shown) return

    ModalBottomSheet(onDismissRequest = viewModel::dismissDisclosure) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(stringResource(Res.string.location_title), style = MaterialTheme.typography.titleLarge)
            Text(
                stringResource(Res.string.location_disclosure),
                style = MaterialTheme.typography.bodyMedium,
            )
            Text(
                stringResource(Res.string.location_privacy),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                stringResource(Res.string.location_always_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = viewModel::confirmDisclosure,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            ) {
                Text(stringResource(Res.string.location_continue))
            }
            TextButton(
                onClick = viewModel::dismissDisclosure,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(Res.string.location_not_now))
            }
        }
    }
}
