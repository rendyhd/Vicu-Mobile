package com.rendyhd.vicu.ui.screens.setup

import com.rendyhd.vicu.ui.rememberOidcLauncher
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.text.font.FontFamily
import com.rendyhd.vicu.auth.OidcBrowserSignIn
import com.rendyhd.vicu.data.remote.api.OidcProviderDto
import com.rendyhd.vicu.ui.components.shared.copyPlainText
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.auth.isTotpPasscodeComplete
import com.rendyhd.vicu.util.devicePlatformName
import org.koin.compose.viewmodel.koinViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.common_back
import com.rendyhd.vicu.resources.setup_api_token
import com.rendyhd.vicu.resources.setup_api_token_hint
import com.rendyhd.vicu.resources.setup_browser_android_note
import com.rendyhd.vicu.resources.setup_browser_continue
import com.rendyhd.vicu.resources.setup_browser_continue_with
import com.rendyhd.vicu.resources.setup_browser_passkey_prompted
import com.rendyhd.vicu.resources.setup_browser_redirect
import com.rendyhd.vicu.resources.setup_browser_title
import com.rendyhd.vicu.resources.setup_choose_method
import com.rendyhd.vicu.resources.setup_cleartext_warning
import com.rendyhd.vicu.resources.setup_complete
import com.rendyhd.vicu.resources.setup_completing
import com.rendyhd.vicu.resources.setup_connect
import com.rendyhd.vicu.resources.setup_continue
import com.rendyhd.vicu.resources.setup_continue_sso
import com.rendyhd.vicu.resources.setup_copied
import com.rendyhd.vicu.resources.common_copy
import com.rendyhd.vicu.resources.setup_enter_server
import com.rendyhd.vicu.resources.setup_hide_password
import com.rendyhd.vicu.resources.setup_hide_token
import com.rendyhd.vicu.resources.setup_manual_token
import com.rendyhd.vicu.resources.setup_passkey_browser
import com.rendyhd.vicu.resources.setup_password
import com.rendyhd.vicu.resources.setup_redirect_clip_label
import com.rendyhd.vicu.resources.setup_select_inbox
import com.rendyhd.vicu.resources.setup_select_inbox_hint
import com.rendyhd.vicu.resources.setup_server_empty_hint
import com.rendyhd.vicu.resources.setup_server_url
import com.rendyhd.vicu.resources.setup_show_password
import com.rendyhd.vicu.resources.setup_show_token
import com.rendyhd.vicu.resources.setup_sign_in
import com.rendyhd.vicu.resources.setup_sign_in_password
import com.rendyhd.vicu.resources.setup_sign_in_with
import com.rendyhd.vicu.resources.setup_sign_up_line
import com.rendyhd.vicu.resources.setup_sign_up_link
import com.rendyhd.vicu.resources.setup_totp_code
import com.rendyhd.vicu.resources.setup_two_factor_code
import com.rendyhd.vicu.resources.setup_two_factor_hint
import com.rendyhd.vicu.resources.setup_two_factor_title
import com.rendyhd.vicu.resources.setup_use_token
import com.rendyhd.vicu.resources.setup_use_web_view
import com.rendyhd.vicu.resources.setup_username
import com.rendyhd.vicu.resources.setup_username_and_password
import com.rendyhd.vicu.resources.setup_verify
import com.rendyhd.vicu.resources.setup_welcome
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.i18n.text

@Composable
fun SetupScreen(
    onSetupComplete: () -> Unit,
    viewModel: SetupViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(state.setupComplete) {
        if (state.setupComplete) onSetupComplete()
    }

    val oidcLauncher = rememberOidcLauncher { code, callbackState, error ->
        viewModel.handleOidcCallback(code, callbackState, error)
    }

    // Back steps through the setup instead of leaving the app mid-way; on the first step, and
    // once signed in (only the Inbox choice is left), it is the system's.
    NavigationBackHandler(
        state = rememberNavigationEventState(NavigationEventInfo.None),
        isBackEnabled = state.canGoBack,
    ) { viewModel.goBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            // Opaque: Setup fades in over the screen it replaces, which stays under it (NavTransitions).
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(24.dp),
    ) {
        if (state.canGoBack) {
            IconButton(onClick = { viewModel.goBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(Res.string.common_back))
            }
        }

        AnimatedContent(
            targetState = state.step,
            label = "setup_step", // i18n-ignore: an animation name
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) { step ->
            when (step) {
                SetupStep.ServerUrl -> CenteredScrollingStep {
                    ServerUrlStep(
                        url = state.serverUrl,
                        isLoading = state.isLoading,
                        error = state.error?.text(),
                        showCleartextWarning = state.showCleartextWarning,
                        onUrlChange = viewModel::updateServerUrl,
                        onContinue = viewModel::discoverServer,
                    )
                }
                SetupStep.AuthMethodPicker -> CenteredScrollingStep {
                    AuthMethodPickerStep(
                        localAuthEnabled = state.localAuthEnabled,
                        oidcProviders = state.oidcProviders,
                        error = state.error?.text(),
                        showCleartextWarning = state.showCleartextWarning,
                        onSelectPassword = viewModel::selectPasswordLogin,
                        onSelectApiToken = viewModel::selectApiTokenEntry,
                        onSelectOidc = { provider ->
                            viewModel.selectOidcProvider(provider)
                            val params = viewModel.getOidcAuthParams()
                            if (params != null) {
                                oidcLauncher(params)
                            }
                        },
                        onSelectOidcBrowser = { provider -> viewModel.showOidcBrowser(provider) },
                    )
                }
                SetupStep.OidcBrowser -> CenteredScrollingStep {
                    val provider = state.selectedProvider
                    if (provider != null) {
                        OidcBrowserStep(
                            provider = provider,
                            providers = state.oidcProviders,
                            passkeyPrompted = state.passkeyPrompted,
                            error = state.error?.text(),
                            onContinue = { chosen ->
                                viewModel.showOidcBrowser(chosen, state.passkeyPrompted)
                                val params = viewModel.getOidcAuthParams()
                                if (params != null) {
                                    oidcLauncher(params)
                                }
                            },
                            onUseWebView = viewModel::goBack,
                        )
                    }
                }
                SetupStep.PasswordLogin -> CenteredScrollingStep {
                    PasswordLoginStep(
                        username = state.username,
                        password = state.password,
                        totpPasscode = state.totpPasscode,
                        showTotpField = state.showTotpField,
                        isLoading = state.isLoading,
                        error = state.error?.text(),
                        showCleartextWarning = state.showCleartextWarning,
                        onUsernameChange = viewModel::updateUsername,
                        onPasswordChange = viewModel::updatePassword,
                        onTotpChange = viewModel::updateTotpPasscode,
                        onSubmit = viewModel::submitPasswordLogin,
                    )
                }
                SetupStep.OidcTotp -> CenteredScrollingStep {
                    TotpStep(
                        passcode = state.totpPasscode,
                        isLoading = state.isLoading,
                        error = state.error?.text(),
                        onPasscodeChange = viewModel::updateTotpPasscode,
                        onSubmit = {
                            val params = viewModel.retryOidcWithTotp()
                            if (params != null) {
                                oidcLauncher(params)
                            }
                        },
                    )
                }
                SetupStep.ApiTokenEntry -> CenteredScrollingStep {
                    ApiTokenEntryStep(
                        apiToken = state.apiToken,
                        isLoading = state.isLoading,
                        error = state.error?.text(),
                        showCleartextWarning = state.showCleartextWarning,
                        onTokenChange = viewModel::updateApiToken,
                        onSubmit = viewModel::submitApiToken,
                    )
                }
                SetupStep.OidcInProgress -> OidcInProgressStep()
                // The list scrolls itself, so this step is not wrapped in a scrolling column.
                SetupStep.ProjectSelection -> ProjectSelectionStep(
                    projects = state.projects,
                    selectedProjectId = state.selectedProjectId,
                    error = state.error?.text(),
                    onSelectProject = viewModel::selectProject,
                    onConfirm = viewModel::confirmSetup,
                )
            }
        }
    }

    state.discardPrompt?.let { prompt ->
        DiscardOnSignInDialog(
            prompt = prompt,
            onConfirm = viewModel::confirmDiscardAndSignIn,
            onCancel = viewModel::cancelDiscard,
        )
    }
}

/**
 * A step that is centred when it fits and scrolls when it does not (a small screen, the keyboard
 * open). The scroll sits inside the insets the screen already applies. On a tablet the step keeps
 * a phone's width in the middle instead of stretching its fields across the screen.
 */
@Composable
private fun CenteredScrollingStep(content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val minHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = minHeight),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(modifier = Modifier.widthIn(max = MAX_STEP_WIDTH).fillMaxWidth(), content = content)
        }
    }
}

private val MAX_STEP_WIDTH = 560.dp

/** Shown for a plain http:// address to a host outside the user's network. Warns; never blocks. */
@Composable
private fun CleartextWarning(modifier: Modifier = Modifier) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        ),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Icon(Icons.Filled.Warning, contentDescription = null)
            Text(
                text = stringResource(Res.string.setup_cleartext_warning),
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

/** A masked text field with a toggle to reveal what was typed or pasted. */
@Composable
private fun SecretField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    showDescription: String,
    hideDescription: String,
    imeAction: ImeAction,
    keyboardActions: KeyboardActions,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        modifier = modifier.fillMaxWidth(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction,
            autoCorrectEnabled = false,
        ),
        keyboardActions = keyboardActions,
        trailingIcon = {
            IconButton(onClick = { visible = !visible }) {
                Icon(
                    imageVector = if (visible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (visible) hideDescription else showDescription,
                )
            }
        },
        enabled = enabled,
    )
}

@Composable
private fun ServerUrlStep(
    url: String,
    isLoading: Boolean,
    error: String?,
    showCleartextWarning: Boolean,
    onUrlChange: (String) -> Unit,
    onContinue: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = stringResource(Res.string.setup_welcome),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = stringResource(Res.string.setup_enter_server),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = url,
            onValueChange = onUrlChange,
            label = { Text(stringResource(Res.string.setup_server_url)) },
            placeholder = { Text("https://app.vikunja.cloud") }, // i18n-ignore: an example address
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Uri,
                imeAction = ImeAction.Go,
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
            ),
            keyboardActions = KeyboardActions(onGo = { onContinue() }),
            isError = error != null,
            supportingText = when {
                error != null -> ({ Text(error, color = MaterialTheme.colorScheme.error) })
                url.isBlank() -> ({ Text(stringResource(Res.string.setup_server_empty_hint)) })
                else -> null
            },
            enabled = !isLoading,
        )
        if (showCleartextWarning) CleartextWarning()
        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading,
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(stringResource(Res.string.setup_continue))
        }

        Spacer(modifier = Modifier.height(16.dp))

        val signUpLink = stringResource(Res.string.setup_sign_up_link)
        val signUpLine = stringResource(Res.string.setup_sign_up_line, signUpLink)
        val linkStart = signUpLine.indexOf(signUpLink)
        val signUpText = buildAnnotatedString {
            if (linkStart < 0) {
                append(signUpLine)
            } else {
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                    append(signUpLine.substring(0, linkStart))
                }
                withLink(LinkAnnotation.Url("https://vikunja.cloud/register")) {
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)) {
                        append(signUpLink)
                    }
                }
                withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                    append(signUpLine.substring(linkStart + signUpLink.length))
                }
            }
        }
        Text(
            text = signUpText,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
private fun AuthMethodPickerStep(
    localAuthEnabled: Boolean,
    oidcProviders: List<com.rendyhd.vicu.data.remote.api.OidcProviderDto>,
    error: String?,
    showCleartextWarning: Boolean,
    onSelectPassword: () -> Unit,
    onSelectApiToken: () -> Unit,
    onSelectOidc: (com.rendyhd.vicu.data.remote.api.OidcProviderDto) -> Unit,
    onSelectOidcBrowser: (com.rendyhd.vicu.data.remote.api.OidcProviderDto) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.setup_sign_in),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = stringResource(Res.string.setup_choose_method),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))

        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (showCleartextWarning) CleartextWarning()

        // OIDC providers
        oidcProviders.forEach { provider ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectOidc(provider) },
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.OpenInBrowser, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(stringResource(Res.string.setup_sign_in_with, provider.name), style = MaterialTheme.typography.titleSmall)
                        Text("OpenID Connect", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) // i18n-ignore: the protocol name
                    }
                }
            }
        }
        oidcProviders.firstOrNull()?.let { provider ->
            TextButton(onClick = { onSelectOidcBrowser(provider) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.setup_passkey_browser))
            }
        }

        // Password login
        if (localAuthEnabled) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectPassword() },
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(stringResource(Res.string.setup_sign_in_password), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(Res.string.setup_username_and_password), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // API token
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onSelectApiToken() },
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Key, contentDescription = null)
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(stringResource(Res.string.setup_use_token), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(Res.string.setup_manual_token), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun PasswordLoginStep(
    username: String,
    password: String,
    totpPasscode: String,
    showTotpField: Boolean,
    isLoading: Boolean,
    error: String?,
    showCleartextWarning: Boolean,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTotpChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.setup_sign_in),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(modifier = Modifier.height(4.dp))

        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (showCleartextWarning) CleartextWarning()

        OutlinedTextField(
            value = username,
            onValueChange = onUsernameChange,
            label = { Text(stringResource(Res.string.setup_username)) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentType = ContentType.Username },
            keyboardOptions = KeyboardOptions(
                imeAction = ImeAction.Next,
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
            ),
            enabled = !isLoading,
        )
        SecretField(
            value = password,
            onValueChange = onPasswordChange,
            label = stringResource(Res.string.setup_password),
            showDescription = stringResource(Res.string.setup_show_password),
            hideDescription = stringResource(Res.string.setup_hide_password),
            imeAction = if (showTotpField) ImeAction.Next else ImeAction.Go,
            keyboardActions = if (!showTotpField) KeyboardActions(onGo = { onSubmit() }) else KeyboardActions.Default,
            enabled = !isLoading,
            modifier = Modifier.semantics { contentType = ContentType.Password },
        )
        if (showTotpField) {
            OutlinedTextField(
                value = totpPasscode,
                onValueChange = onTotpChange,
                label = { Text(stringResource(Res.string.setup_totp_code)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Go,
                ),
                keyboardActions = KeyboardActions(onGo = { onSubmit() }),
                enabled = !isLoading,
                placeholder = { Text("000000") }, // i18n-ignore: an example code
            )
        }
        Button(
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading &&
                username.isNotBlank() &&
                password.isNotBlank() &&
                (!showTotpField || isTotpPasscodeComplete(totpPasscode)),
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(stringResource(if (showTotpField) Res.string.setup_verify else Res.string.setup_sign_in))
        }
    }
}

/**
 * OIDC sign-in in the system browser, where the user's passkeys work. The browser comes back on
 * [OidcBrowserSignIn.REDIRECT_URI], which the provider has to know: shown with a Copy button.
 */
@Composable
private fun OidcBrowserStep(
    provider: OidcProviderDto,
    providers: List<OidcProviderDto>,
    passkeyPrompted: Boolean,
    error: String?,
    onContinue: (OidcProviderDto) -> Unit,
    onUseWebView: () -> Unit,
) {
    val clipboard = LocalClipboard.current
    val scope = rememberCoroutineScope()
    var copied by rememberSaveable { mutableStateOf(false) }
    val redirectClipLabel = stringResource(Res.string.setup_redirect_clip_label)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.setup_browser_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        if (passkeyPrompted) {
            Text(
                text = stringResource(Res.string.setup_browser_passkey_prompted, provider.name),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
        // On Android another app can claim the address the browser returns to, and Vikunja's
        // sign-in takes no PKCE that would make a caught code useless (review finding S-2). iOS
        // ties the return to this sign-in, so it says nothing there.
        if (devicePlatformName() == "Android") {
            Text(
                text = stringResource(Res.string.setup_browser_android_note),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(
            text = stringResource(Res.string.setup_browser_redirect, provider.name),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SelectionContainer(modifier = Modifier.weight(1f)) {
                Text(
                    text = OidcBrowserSignIn.REDIRECT_URI,
                    style = MaterialTheme.typography.bodyMedium,
                    fontFamily = FontFamily.Monospace,
                )
            }
            OutlinedButton(onClick = {
                scope.launch {
                    clipboard.copyPlainText(redirectClipLabel, OidcBrowserSignIn.REDIRECT_URI)
                    copied = true
                    delay(1500)
                    copied = false
                }
            }) {
                Text(stringResource(if (copied) Res.string.setup_copied else Res.string.common_copy))
            }
        }
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (providers.size > 1) {
            providers.forEach { option ->
                Button(onClick = { onContinue(option) }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.setup_browser_continue_with, option.name))
                }
            }
        } else {
            Button(onClick = { onContinue(provider) }, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(Res.string.setup_browser_continue))
            }
        }
        TextButton(onClick = onUseWebView, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(Res.string.setup_use_web_view))
        }
    }
}

@Composable
private fun TotpStep(
    passcode: String,
    isLoading: Boolean,
    error: String?,
    onPasscodeChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.setup_two_factor_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = stringResource(Res.string.setup_two_factor_hint),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        OutlinedTextField(
            value = passcode,
            onValueChange = onPasscodeChange,
            label = { Text(stringResource(Res.string.setup_two_factor_code)) },
            placeholder = { Text("000000") }, // i18n-ignore: an example code
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction = ImeAction.Go,
            ),
            keyboardActions = KeyboardActions(onGo = { onSubmit() }),
            enabled = !isLoading,
        )
        Button(
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading && isTotpPasscodeComplete(passcode),
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(stringResource(Res.string.setup_continue_sso))
        }
    }
}

@Composable
private fun ApiTokenEntryStep(
    apiToken: String,
    isLoading: Boolean,
    error: String?,
    showCleartextWarning: Boolean,
    onTokenChange: (String) -> Unit,
    onSubmit: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.setup_api_token),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = stringResource(Res.string.setup_api_token_hint),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))

        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (showCleartextWarning) CleartextWarning()

        SecretField(
            value = apiToken,
            onValueChange = onTokenChange,
            label = stringResource(Res.string.setup_api_token),
            showDescription = stringResource(Res.string.setup_show_token),
            hideDescription = stringResource(Res.string.setup_hide_token),
            imeAction = ImeAction.Go,
            keyboardActions = KeyboardActions(onGo = { onSubmit() }),
            enabled = !isLoading,
        )
        Button(
            onClick = onSubmit,
            modifier = Modifier.fillMaxWidth(),
            enabled = !isLoading && apiToken.isNotBlank(),
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
            }
            Text(stringResource(Res.string.setup_connect))
        }
    }
}

@Composable
private fun OidcInProgressStep() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(modifier = Modifier.height(16.dp))
            Text(stringResource(Res.string.setup_completing), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ProjectSelectionStep(
    projects: List<com.rendyhd.vicu.domain.model.Project>,
    selectedProjectId: Long?,
    error: String?,
    onSelectProject: (Long) -> Unit,
    onConfirm: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = stringResource(Res.string.setup_select_inbox),
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = stringResource(Res.string.setup_select_inbox_hint),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))

        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(projects, key = { it.id }, contentType = { "project" }) { project ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectProject(project.id) }
                        .padding(horizontal = 8.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = project.id == selectedProjectId,
                        onClick = { onSelectProject(project.id) },
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(project.title, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }

        Button(
            onClick = onConfirm,
            modifier = Modifier.fillMaxWidth(),
            enabled = selectedProjectId != null,
        ) {
            Text(stringResource(Res.string.setup_complete))
        }
    }
}
