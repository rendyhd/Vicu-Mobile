package com.rendyhd.vicu.ui.screens.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.rendyhd.vicu.ai.AiContract
import com.rendyhd.vicu.ai.AiSettings
import com.rendyhd.vicu.ai.dictation.DictationMic
import com.rendyhd.vicu.ai.notes.NotesController
import com.rendyhd.vicu.resources.Res
import com.rendyhd.vicu.resources.notes_title
import com.rendyhd.vicu.resources.settings_assistant_consent_notes
import com.rendyhd.vicu.resources.settings_assistant_notes_how
import com.rendyhd.vicu.resources.settings_assistant_read_help
import com.rendyhd.vicu.resources.settings_assistant_read_model
import com.rendyhd.vicu.resources.settings_assistant_read_none
import com.rendyhd.vicu.resources.settings_assistant_read_used
import com.rendyhd.vicu.resources.settings_assistant_result_no_vision
import com.rendyhd.vicu.resources.settings_assistant_result_vision
import org.jetbrains.compose.resources.stringResource
import com.rendyhd.vicu.speech.ModelFileState
import com.rendyhd.vicu.speech.SpeechModelSpec
import com.rendyhd.vicu.util.formatByteSize
import org.koin.compose.koinInject
import com.rendyhd.vicu.i18n.load
import com.rendyhd.vicu.i18n.text
import com.rendyhd.vicu.resources.common_cancel
import com.rendyhd.vicu.resources.common_close
import com.rendyhd.vicu.resources.common_delete
import com.rendyhd.vicu.resources.common_edit
import com.rendyhd.vicu.resources.common_save
import com.rendyhd.vicu.resources.settings_assistant_address
import com.rendyhd.vicu.resources.settings_assistant_address_add
import com.rendyhd.vicu.resources.settings_assistant_address_insecure
import com.rendyhd.vicu.resources.settings_assistant_address_new
import com.rendyhd.vicu.resources.settings_assistant_address_remove
import com.rendyhd.vicu.resources.settings_assistant_address_save
import com.rendyhd.vicu.resources.settings_assistant_address_saved
import com.rendyhd.vicu.resources.settings_assistant_address_saved_count
import com.rendyhd.vicu.resources.settings_assistant_api_key
import com.rendyhd.vicu.resources.settings_assistant_api_key_optional
import com.rendyhd.vicu.resources.settings_assistant_ask
import com.rendyhd.vicu.resources.settings_assistant_ask_description
import com.rendyhd.vicu.resources.settings_assistant_ask_model
import com.rendyhd.vicu.resources.settings_assistant_ask_separate
import com.rendyhd.vicu.resources.settings_assistant_ask_separate_description
import com.rendyhd.vicu.resources.settings_assistant_brain_dump
import com.rendyhd.vicu.resources.settings_assistant_brain_dump_description
import com.rendyhd.vicu.resources.settings_assistant_checking
import com.rendyhd.vicu.resources.settings_assistant_choose_model
import com.rendyhd.vicu.resources.settings_assistant_consent_agree
import com.rendyhd.vicu.resources.settings_assistant_consent_ask
import com.rendyhd.vicu.resources.settings_assistant_consent_dictation
import com.rendyhd.vicu.resources.settings_assistant_consent_intro
import com.rendyhd.vicu.resources.settings_assistant_consent_never
import com.rendyhd.vicu.resources.settings_assistant_consent_provider
import com.rendyhd.vicu.resources.settings_assistant_consent_terms
import com.rendyhd.vicu.resources.settings_assistant_consent_title
import com.rendyhd.vicu.resources.settings_assistant_delete_data
import com.rendyhd.vicu.resources.settings_assistant_delete_text
import com.rendyhd.vicu.resources.settings_assistant_delete_title
import com.rendyhd.vicu.resources.settings_assistant_dictation
import com.rendyhd.vicu.resources.settings_assistant_dictation_description
import com.rendyhd.vicu.resources.settings_assistant_download
import com.rendyhd.vicu.resources.settings_assistant_download_progress
import com.rendyhd.vicu.resources.settings_assistant_features
import com.rendyhd.vicu.resources.settings_assistant_hearing
import com.rendyhd.vicu.resources.settings_assistant_hearing_local
import com.rendyhd.vicu.resources.settings_assistant_hearing_system
import com.rendyhd.vicu.resources.settings_assistant_intro
import com.rendyhd.vicu.resources.settings_assistant_key_hide
import com.rendyhd.vicu.resources.settings_assistant_key_remove
import com.rendyhd.vicu.resources.settings_assistant_key_save
import com.rendyhd.vicu.resources.settings_assistant_key_saved
import com.rendyhd.vicu.resources.settings_assistant_key_show
import com.rendyhd.vicu.resources.settings_assistant_load_models
import com.rendyhd.vicu.resources.settings_assistant_mobile_data
import com.rendyhd.vicu.resources.settings_assistant_mobile_data_description
import com.rendyhd.vicu.resources.settings_assistant_model
import com.rendyhd.vicu.resources.settings_assistant_model_european
import com.rendyhd.vicu.resources.settings_assistant_model_european_suggested
import com.rendyhd.vicu.resources.settings_assistant_model_heading
import com.rendyhd.vicu.resources.settings_assistant_model_languages
import com.rendyhd.vicu.resources.settings_assistant_model_languages_suggested
import com.rendyhd.vicu.resources.settings_assistant_no_download
import com.rendyhd.vicu.resources.settings_assistant_privacy
import com.rendyhd.vicu.resources.settings_assistant_privacy_title
import com.rendyhd.vicu.resources.settings_assistant_provider
import com.rendyhd.vicu.resources.settings_assistant_provider_none
import com.rendyhd.vicu.resources.settings_assistant_provider_title
import com.rendyhd.vicu.resources.settings_assistant_result_ask_no
import com.rendyhd.vicu.resources.settings_assistant_result_ask_ready
import com.rendyhd.vicu.resources.settings_assistant_result_dictation_no
import com.rendyhd.vicu.resources.settings_assistant_result_dictation_ready
import com.rendyhd.vicu.resources.settings_assistant_result_fails
import com.rendyhd.vicu.resources.settings_assistant_result_list
import com.rendyhd.vicu.resources.settings_assistant_result_list_none
import com.rendyhd.vicu.resources.settings_assistant_result_structured
import com.rendyhd.vicu.resources.settings_assistant_result_structured_no
import com.rendyhd.vicu.resources.settings_assistant_result_tools
import com.rendyhd.vicu.resources.settings_assistant_result_tools_no
import com.rendyhd.vicu.resources.settings_assistant_result_works
import com.rendyhd.vicu.resources.settings_assistant_speak
import com.rendyhd.vicu.resources.settings_assistant_speak_description
import com.rendyhd.vicu.resources.settings_assistant_speech_auto
import com.rendyhd.vicu.resources.settings_assistant_speech_language
import com.rendyhd.vicu.resources.settings_assistant_speech_language_title
import com.rendyhd.vicu.resources.settings_assistant_system_speech
import com.rendyhd.vicu.resources.settings_assistant_talk
import com.rendyhd.vicu.resources.settings_assistant_talk_description
import com.rendyhd.vicu.resources.settings_assistant_test
import com.rendyhd.vicu.resources.settings_assistant_thinking
import com.rendyhd.vicu.resources.settings_assistant_thinking_intro
import com.rendyhd.vicu.resources.settings_assistant_try_it
import org.jetbrains.compose.resources.pluralStringResource
import com.rendyhd.vicu.resources.settings_speech_language_ar
import com.rendyhd.vicu.resources.settings_speech_language_cs
import com.rendyhd.vicu.resources.settings_speech_language_da
import com.rendyhd.vicu.resources.settings_speech_language_de
import com.rendyhd.vicu.resources.settings_speech_language_el
import com.rendyhd.vicu.resources.settings_speech_language_en
import com.rendyhd.vicu.resources.settings_speech_language_es
import com.rendyhd.vicu.resources.settings_speech_language_fi
import com.rendyhd.vicu.resources.settings_speech_language_fr
import com.rendyhd.vicu.resources.settings_speech_language_hi
import com.rendyhd.vicu.resources.settings_speech_language_hu
import com.rendyhd.vicu.resources.settings_speech_language_id
import com.rendyhd.vicu.resources.settings_speech_language_it
import com.rendyhd.vicu.resources.settings_speech_language_ja
import com.rendyhd.vicu.resources.settings_speech_language_ko
import com.rendyhd.vicu.resources.settings_speech_language_nl
import com.rendyhd.vicu.resources.settings_speech_language_no
import com.rendyhd.vicu.resources.settings_speech_language_pl
import com.rendyhd.vicu.resources.settings_speech_language_pt
import com.rendyhd.vicu.resources.settings_speech_language_ro
import com.rendyhd.vicu.resources.settings_speech_language_ru
import com.rendyhd.vicu.resources.settings_speech_language_sv
import com.rendyhd.vicu.resources.settings_speech_language_tr
import com.rendyhd.vicu.resources.settings_speech_language_uk
import com.rendyhd.vicu.resources.settings_speech_language_zh
import org.jetbrains.compose.resources.StringResource
import com.rendyhd.vicu.resources.settings_assistant_address_help
import com.rendyhd.vicu.i18n.AppSentences
import com.rendyhd.vicu.ai.ProviderPreset
import com.rendyhd.vicu.resources.settings_assistant_provider_other

/** The languages offered for local speech (Whisper's codes) and their names; `auto` detects per phrase. */
private val SPEECH_LANGUAGE_NAMES: List<Pair<String, StringResource>> = listOf(
    "en" to Res.string.settings_speech_language_en,
    "nl" to Res.string.settings_speech_language_nl,
    "de" to Res.string.settings_speech_language_de,
    "fr" to Res.string.settings_speech_language_fr,
    "es" to Res.string.settings_speech_language_es,
    "it" to Res.string.settings_speech_language_it,
    "pt" to Res.string.settings_speech_language_pt,
    "pl" to Res.string.settings_speech_language_pl,
    "sv" to Res.string.settings_speech_language_sv,
    "da" to Res.string.settings_speech_language_da,
    "no" to Res.string.settings_speech_language_no,
    "fi" to Res.string.settings_speech_language_fi,
    "cs" to Res.string.settings_speech_language_cs,
    "uk" to Res.string.settings_speech_language_uk,
    "ru" to Res.string.settings_speech_language_ru,
    "tr" to Res.string.settings_speech_language_tr,
    "el" to Res.string.settings_speech_language_el,
    "hu" to Res.string.settings_speech_language_hu,
    "ro" to Res.string.settings_speech_language_ro,
    "ja" to Res.string.settings_speech_language_ja,
    "zh" to Res.string.settings_speech_language_zh,
    "ko" to Res.string.settings_speech_language_ko,
    "hi" to Res.string.settings_speech_language_hi,
    "ar" to Res.string.settings_speech_language_ar,
    "id" to Res.string.settings_speech_language_id,
)

@Composable
internal fun speechLanguages(): List<Pair<String, String>> =
    listOf("auto" to stringResource(Res.string.settings_assistant_speech_auto)) +
        SPEECH_LANGUAGE_NAMES.map { (code, name) -> code to stringResource(name) }

/**
 * Index of the Hearing section header (`key = "speech_header"`) in [AssistantTab]'s list,
 * matching the conditional items emitted before it so "Speech models" can scroll straight there.
 */
internal fun assistantHearingItemIndex(
    hasProvider: Boolean,
    separateAsk: Boolean,
    dictationOn: Boolean,
    talkOn: Boolean,
): Int {
    // intro, provider_header, thinking_intro, provider
    if (!hasProvider) return 4
    // + address, key, models_header, model_main, model_separate, model_read, model_actions,
    //   test_result, features_header, dictation, notes, ask, talk (13 unconditional items)
    return 17 + (if (separateAsk) 1 else 0) + (if (dictationOn) 1 else 0) + (if (talkOn) 1 else 0)
}

/**
 * Settings, Assistant: Thinking (the model provider the user brings and its model), the features with
 * where to find them, Hearing (local speech) and what is sent (`docs/ai-assistant-v1.md`). Everything
 * is off until a provider is set up and tested.
 */
@Composable
internal fun AssistantTab(
    state: AssistantUiState,
    viewModel: AssistantSettingsViewModel,
    listState: LazyListState,
    onOpenAsk: (talk: Boolean) -> Unit = {},
    scrollToHearing: Boolean = false,
    onHearingScrolled: () -> Unit = {},
    smartDictation: DictationMic = koinInject(),
    notes: NotesController = koinInject(),
) {
    val settings = state.settings
    val preset = settings.providerId?.let { AiContract.provider(it) }
    // One model by default; Ask gets its own only when asked for (or when it has one already).
    var ownAskModel by rememberSaveable { mutableStateOf(false) }
    val askDiffers = settings.askModel.isNotBlank() && settings.askModel != settings.dictationModel
    val separateAsk = ownAskModel || askDiffers
    var providerPicker by rememberSaveable { mutableStateOf(false) }
    var languagePicker by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val languages = speechLanguages()
    val hearingIndex = assistantHearingItemIndex(
        hasProvider = preset != null,
        separateAsk = separateAsk,
        dictationOn = settings.dictationOn,
        talkOn = settings.talkOn,
    )
    LaunchedEffect(scrollToHearing) {
        if (scrollToHearing) {
            listState.scrollToItem(hearingIndex)
            onHearingScrolled()
        }
    }

    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        item(key = "intro") {
            Text(
                stringResource(Res.string.settings_assistant_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }

        // --- Thinking: the provider and its model ---
        item(key = "provider_header") { SectionHeader(Icons.Outlined.AutoAwesome, stringResource(Res.string.settings_assistant_thinking)) }
        item(key = "thinking_intro") {
            Text(
                stringResource(Res.string.settings_assistant_thinking_intro),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        item(key = "provider") {
            SettingsValueRow(stringResource(Res.string.settings_assistant_provider), preset?.let { providerName(it) } ?: stringResource(Res.string.settings_assistant_provider_none), onClick = { providerPicker = true })
        }
        if (preset != null) {
            item(key = "address") {
                if (preset.addressEditable) {
                    TypedAddress(settings, onSave = viewModel::saveAddress, onUseSaved = viewModel::useSavedAddress, onRemoveSaved = viewModel::removeSavedAddress)
                } else {
                    OutlinedTextField(
                        value = settings.address,
                        onValueChange = {},
                        label = { Text(stringResource(Res.string.settings_assistant_address)) },
                        singleLine = true,
                        enabled = false,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    )
                }
            }
            item(key = "key") {
                KeyField(
                    hasKey = state.hasKey,
                    required = preset.keyRequired,
                    onSave = viewModel::setKey,
                )
            }

            // --- Model ---
            item(key = "models_header") { SubsectionHeading(stringResource(Res.string.settings_assistant_model_heading)) }
            item(key = "model_main") {
                ModelField(stringResource(Res.string.settings_assistant_model), settings.dictationModel, state.models) { viewModel.setModel(it, askToo = !separateAsk) }
            }
            item(key = "model_separate") {
                SwitchRow(
                    label = stringResource(Res.string.settings_assistant_ask_separate),
                    description = stringResource(Res.string.settings_assistant_ask_separate_description),
                    checked = separateAsk,
                    onCheckedChange = { on ->
                        ownAskModel = on
                        if (!on) viewModel.setAskModel(settings.dictationModel)
                    },
                )
            }
            if (separateAsk) {
                item(key = "model_ask") {
                    ModelField(stringResource(Res.string.settings_assistant_ask_model), settings.askModel, state.models, viewModel::setAskModel)
                }
            }
            item(key = "model_read") { ReadModelField(settings, state.models, viewModel::setReadModel) }
            item(key = "model_actions") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(onClick = viewModel::loadModels, enabled = !state.loadingModels) { Text(stringResource(Res.string.settings_assistant_load_models)) }
                    OutlinedButton(onClick = viewModel::test, enabled = !state.testing) { Text(stringResource(Res.string.settings_assistant_test)) }
                    if (state.testing || state.loadingModels) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                }
                state.modelsError?.let {
                    Text(it.text(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
                }
            }
            item(key = "test_result") { TestResult(state) }

            // --- Features ---
            item(key = "features_header") { SubsectionHeading(stringResource(Res.string.settings_assistant_features)) }
            item(key = "dictation") {
                SwitchRow(
                    label = stringResource(Res.string.settings_assistant_dictation),
                    description = stringResource(Res.string.settings_assistant_dictation_description),
                    checked = settings.dictationOn,
                    onCheckedChange = { viewModel.setFeature(AssistantFeature.DICTATION, it) },
                )
                TryIt(enabled = settings.dictationReady, onClick = { smartDictation.tryIt() })
            }
            if (settings.dictationOn) {
                item(key = "brain_dump") {
                    SwitchRow(
                        label = stringResource(Res.string.settings_assistant_brain_dump),
                        description = stringResource(Res.string.settings_assistant_brain_dump_description),
                        checked = settings.brainDump,
                        onCheckedChange = viewModel::setBrainDump,
                    )
                    TryIt(enabled = settings.dictationReady, onClick = { smartDictation.tryIt(brainDump = true) })
                }
            }
            item(key = "notes") {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(stringResource(Res.string.notes_title), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(Res.string.settings_assistant_notes_how),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                TryIt(enabled = settings.dictationReady, onClick = { notes.open() })
            }
            item(key = "ask") {
                SwitchRow(
                    label = stringResource(Res.string.settings_assistant_ask),
                    description = stringResource(Res.string.settings_assistant_ask_description),
                    checked = settings.askOn,
                    onCheckedChange = { viewModel.setFeature(AssistantFeature.ASK, it) },
                )
                TryIt(enabled = settings.askReady, onClick = { onOpenAsk(false) })
            }
            item(key = "talk") {
                SwitchRow(
                    label = stringResource(Res.string.settings_assistant_talk),
                    description = stringResource(Res.string.settings_assistant_talk_description),
                    checked = settings.talkOn,
                    onCheckedChange = { viewModel.setFeature(AssistantFeature.TALK, it) },
                )
                TryIt(enabled = settings.talkReady, onClick = { onOpenAsk(true) })
            }
            if (settings.talkOn) {
                item(key = "speak") {
                    SwitchRow(
                        label = stringResource(Res.string.settings_assistant_speak),
                        description = stringResource(Res.string.settings_assistant_speak_description),
                        checked = settings.speakAnswers,
                        onCheckedChange = viewModel::setSpeakAnswers,
                    )
                }
            }
        }

        // --- Hearing: speech to text on the device ---
        item(key = "speech_header") { SectionHeader(Icons.Outlined.GraphicEq, stringResource(Res.string.settings_assistant_hearing)) }
        item(key = "speech_intro") {
            Text(
                if (state.localSpeechAvailable) {
                    stringResource(Res.string.settings_assistant_hearing_local)
                } else {
                    stringResource(Res.string.settings_assistant_hearing_system)
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        if (state.localSpeechAvailable) {
            item(key = "speech_device") {
                SpeechChoiceRow(
                    title = stringResource(Res.string.settings_assistant_system_speech),
                    subtitle = stringResource(Res.string.settings_assistant_no_download),
                    selected = settings.speechModelId == null,
                    onSelect = { viewModel.chooseSpeechModel(null) },
                )
            }
            for (spec in SpeechModelSpec.catalog) {
                item(key = "speech_${spec.id}") {
                    SpeechModelRow(
                        spec = spec,
                        fileState = state.speechStates[spec.id] ?: ModelFileState.Absent,
                        selected = settings.speechModelId == spec.id,
                        suggested = spec.id == state.suggestedSpeechModel,
                        onSelect = { viewModel.chooseSpeechModel(spec.id) },
                        onDownload = { viewModel.downloadSpeechModel(spec.id) },
                        onCancel = { viewModel.cancelSpeechDownload(spec.id) },
                        onDelete = { viewModel.deleteSpeechModel(spec.id) },
                    )
                }
            }
            item(key = "speech_language") {
                SettingsValueRow(
                    stringResource(Res.string.settings_assistant_speech_language),
                    languages.firstOrNull { it.first == settings.speechLanguage }?.second ?: settings.speechLanguage,
                    onClick = { languagePicker = true },
                )
            }
            item(key = "speech_mobile_data") {
                SwitchRow(
                    label = stringResource(Res.string.settings_assistant_mobile_data),
                    description = stringResource(Res.string.settings_assistant_mobile_data_description),
                    checked = settings.allowMobileData,
                    onCheckedChange = viewModel::setAllowMobileData,
                )
            }
            val attributions = SpeechModelSpec.catalog.mapNotNull { it.attribution }.distinct()
            if (attributions.isNotEmpty()) {
                item(key = "speech_attribution") {
                    Text(
                        attributions.joinToString("\n"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }
        // --- Privacy ---
        item(key = "privacy_header") { SectionHeader(Icons.Outlined.Lock, stringResource(Res.string.settings_assistant_privacy_title)) }
        item(key = "privacy") {
            Text(
                stringResource(Res.string.settings_assistant_privacy),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        item(key = "clear") {
            TextButton(onClick = { confirmClear = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
                Text(stringResource(Res.string.settings_assistant_delete_data), color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.height(96.dp))
        }
    }

    if (providerPicker) {
        ProviderDialog(
            selected = settings.providerId,
            onPick = {
                providerPicker = false
                viewModel.chooseProvider(it)
            },
            onDismiss = { providerPicker = false },
        )
    }
    if (languagePicker) {
        ChoiceDialog(
            title = stringResource(Res.string.settings_assistant_speech_language_title),
            options = languages,
            selected = settings.speechLanguage,
            onPick = {
                languagePicker = false
                viewModel.setSpeechLanguage(it)
            },
            onDismiss = { languagePicker = false },
        )
    }
    state.consentFor?.let { feature ->
        AlertDialog(
            onDismissRequest = { viewModel.answerConsent(false) },
            title = { Text(stringResource(Res.string.settings_assistant_consent_title, preset?.let { providerName(it) } ?: stringResource(Res.string.settings_assistant_consent_provider))) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(Res.string.settings_assistant_consent_intro, settings.address))
                    Text(stringResource(Res.string.settings_assistant_consent_dictation))
                    Text(stringResource(Res.string.settings_assistant_consent_ask))
                    Text(stringResource(Res.string.settings_assistant_consent_notes))
                    Text(stringResource(Res.string.settings_assistant_consent_never))
                    Text(stringResource(Res.string.settings_assistant_consent_terms))
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.answerConsent(true) }) { Text(stringResource(Res.string.settings_assistant_consent_agree)) } },
            dismissButton = { TextButton(onClick = { viewModel.answerConsent(false) }) { Text(stringResource(Res.string.common_cancel)) } },
        )
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(Res.string.settings_assistant_delete_title)) },
            text = { Text(stringResource(Res.string.settings_assistant_delete_text)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    viewModel.clearAll()
                }) { Text(stringResource(Res.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(Res.string.common_cancel)) } },
        )
    }
}

@Composable
private fun KeyField(hasKey: Boolean, required: Boolean, onSave: (String) -> Unit) {
    var key by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text(if (required) stringResource(Res.string.settings_assistant_api_key) else stringResource(Res.string.settings_assistant_api_key_optional)) },
            placeholder = { if (hasKey) Text(stringResource(Res.string.settings_assistant_key_saved)) },
            singleLine = true,
            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = { visible = !visible }) {
                    Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = if (visible) stringResource(Res.string.settings_assistant_key_hide) else stringResource(Res.string.settings_assistant_key_show))
                }
            },
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { onSave(key); key = "" }, enabled = key.isNotBlank()) { Text(stringResource(Res.string.settings_assistant_key_save)) }
            if (hasKey) TextButton(onClick = { onSave("") }) { Text(stringResource(Res.string.settings_assistant_key_remove)) }
        }
    }
}

@Composable
private fun ModelField(label: String, value: String, models: List<String>, onChange: (String) -> Unit) {
    var text by remember(value) { mutableStateOf(value) }
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            label = { Text(label) },
            singleLine = true,
            trailingIcon = {
                if (models.isNotEmpty()) {
                    IconButton(onClick = { open = true }) { Icon(Icons.Outlined.ArrowDropDown, contentDescription = stringResource(Res.string.settings_assistant_choose_model)) }
                }
            },
            supportingText = if (text.trim() != value) ({ TextButton(onClick = { onChange(text) }) { Text(stringResource(Res.string.common_save)) } }) else null,
            modifier = Modifier.fillMaxWidth(),
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            for (model in models.take(200)) {
                DropdownMenuItem(text = { Text(model) }, onClick = {
                    open = false
                    text = model
                    onChange(model)
                })
            }
        }
    }
}

@Composable
private fun TestResult(state: AssistantUiState) {
    val test = state.test ?: run {
        val s = state.settings
        val dictation = s.capabilities(s.dictationModel)
        val ask = s.capabilities(s.askModel)
        if (dictation == null && ask == null) return
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            if (dictation != null) {
                ResultLine(
                    dictation.structured != null,
                    if (dictation.structured != null) stringResource(Res.string.settings_assistant_result_dictation_ready) else stringResource(Res.string.settings_assistant_result_dictation_no),
                )
            }
            if (ask != null) {
                ResultLine(
                    ask.tools && ask.structured != null,
                    if (ask.tools) stringResource(Res.string.settings_assistant_result_ask_ready) else stringResource(Res.string.settings_assistant_result_ask_no),
                )
            }
        }
        return
    }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        ResultLine(
            test.models != null,
            if (test.models != null) {
                pluralStringResource(Res.plurals.settings_assistant_result_list, test.models.size, test.models.size)
            } else {
                stringResource(Res.string.settings_assistant_result_list_none)
            },
        )
        ResultLine(
            test.canDictate,
            if (test.canDictate) {
                stringResource(Res.string.settings_assistant_result_structured, test.structured?.wire.orEmpty())
            } else {
                stringResource(Res.string.settings_assistant_result_structured_no)
            },
        )
        ResultLine(
            test.tools,
            if (test.tools) stringResource(Res.string.settings_assistant_result_tools) else stringResource(Res.string.settings_assistant_result_tools_no),
        )
        test.vision?.let { reads ->
            ResultLine(reads, stringResource(if (reads) Res.string.settings_assistant_result_vision else Res.string.settings_assistant_result_no_vision))
        }
        for (problem in test.problems.take(4)) {
            Text(AppSentences.shown(problem).text(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * The model that reads pictures of notes (section 4.9.1): the dictation or Ask model when one of
 * them reads pictures, else one picked for it, offered once neither does.
 */
@Composable
private fun ReadModelField(settings: AiSettings, models: List<String>, onChange: (String) -> Unit) {
    val reading = settings.readingModel()
    val own = settings.readModel.isNotBlank()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    if (!own && reading.model != null) {
        Text(
            stringResource(Res.string.settings_assistant_read_used, reading.model),
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
        return
    }
    // Not known yet: the models in use are asked the first time a picture is read.
    if (!own && reading.untested.isNotEmpty()) return
    if (settings.modelsInUse().isEmpty()) return
    Column {
        ModelField(stringResource(Res.string.settings_assistant_read_model), settings.readModel, models, onChange)
        Text(
            when {
                reading.model != null -> stringResource(Res.string.settings_assistant_read_used, reading.model)
                own -> stringResource(Res.string.settings_assistant_read_none)
                else -> stringResource(Res.string.settings_assistant_read_help)
            },
            style = MaterialTheme.typography.bodySmall,
            color = muted,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
    }
}

@Composable
private fun ResultLine(ok: Boolean, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            contentDescription = if (ok) stringResource(Res.string.settings_assistant_result_works) else stringResource(Res.string.settings_assistant_result_fails),
            tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.size(8.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SpeechChoiceRow(title: String, subtitle: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.padding(start = 12.dp).weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SpeechModelRow(
    spec: SpeechModelSpec,
    fileState: ModelFileState,
    selected: Boolean,
    suggested: Boolean,
    onSelect: () -> Unit,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
) {
    val installed = fileState is ModelFileState.Installed
    val size = formatByteSize(spec.size)
    val subtitle = when {
        spec.languageCodes == null && suggested -> stringResource(Res.string.settings_assistant_model_languages_suggested, size, spec.languageCount)
        spec.languageCodes == null -> stringResource(Res.string.settings_assistant_model_languages, size, spec.languageCount)
        suggested -> stringResource(Res.string.settings_assistant_model_european_suggested, size, spec.languageCount)
        else -> stringResource(Res.string.settings_assistant_model_european, size, spec.languageCount)
    }
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth()
                .selectable(selected = selected, enabled = installed, onClick = onSelect, role = Role.RadioButton)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RadioButton(selected = selected, onClick = null, enabled = installed)
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(spec.shownLabel.text(), style = MaterialTheme.typography.bodyLarge)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                when (fileState) {
                    is ModelFileState.Downloading -> {
                        LinearProgressIndicator(progress = { fileState.fraction }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
                        Text(
                            stringResource(Res.string.settings_assistant_download_progress, formatByteSize(fileState.bytes), formatByteSize(fileState.total)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ModelFileState.Checking -> Text(stringResource(Res.string.settings_assistant_checking), style = MaterialTheme.typography.bodySmall)
                    is ModelFileState.Failed -> Text(fileState.message.text(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    else -> Unit
                }
            }
            when (fileState) {
                is ModelFileState.Downloading, ModelFileState.Checking -> TextButton(onClick = onCancel) { Text(stringResource(Res.string.common_cancel)) }
                ModelFileState.Installed -> TextButton(onClick = onDelete) { Text(stringResource(Res.string.common_delete)) }
                else -> TextButton(onClick = onDownload) { Text(stringResource(Res.string.settings_assistant_download)) }
            }
        }
        HorizontalDivider(Modifier.padding(start = 56.dp))
    }
}

private enum class AddressEdit { EDIT, ADD }

/**
 * The address of a typed preset (`docs/ai-assistant-v1.md`, sections 2.1 and 7.2): saved, it shows as a
 * value with Edit; the saved addresses are picked or removed in a dialog, which also adds one.
 */
@Composable
private fun TypedAddress(
    settings: AiSettings,
    onSave: (address: String, replacing: Boolean) -> Unit,
    onUseSaved: (String) -> Unit,
    onRemoveSaved: (String) -> Unit,
) {
    var mode by rememberSaveable(settings.providerId) { mutableStateOf<AddressEdit?>(null) }
    var picker by rememberSaveable { mutableStateOf(false) }
    val editing = mode ?: if (settings.address.isBlank()) AddressEdit.EDIT else null
    val saved = settings.saved()

    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        if (editing == null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(stringResource(Res.string.settings_assistant_address), style = MaterialTheme.typography.bodyLarge)
                    Text(settings.address, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = { mode = AddressEdit.EDIT }) { Text(stringResource(Res.string.common_edit)) }
            }
            TextButton(onClick = { if (saved.size > 1) picker = true else mode = AddressEdit.ADD }) {
                Text(if (saved.size > 1) stringResource(Res.string.settings_assistant_address_saved_count, saved.size) else stringResource(Res.string.settings_assistant_address_add))
            }
        } else {
            var typed by rememberSaveable(settings.providerId, editing) {
                mutableStateOf(if (editing == AddressEdit.EDIT) settings.address else "")
            }
            OutlinedTextField(
                value = typed,
                onValueChange = { typed = it },
                label = { Text(if (editing == AddressEdit.ADD) stringResource(Res.string.settings_assistant_address_new) else stringResource(Res.string.settings_assistant_address)) },
                placeholder = { Text("http://192.168.1.10:1234/v1") }, // i18n-ignore: an example address
                supportingText = { Text(stringResource(Res.string.settings_assistant_address_help)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            if (AiSettings.isInsecureRemote(typed)) {
                Text(
                    stringResource(Res.string.settings_assistant_address_insecure),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Row {
                TextButton(
                    onClick = {
                        onSave(typed, editing == AddressEdit.EDIT)
                        mode = null
                    },
                    enabled = typed.isNotBlank(),
                ) { Text(stringResource(Res.string.settings_assistant_address_save)) }
                if (settings.address.isNotBlank()) TextButton(onClick = { mode = null }) { Text(stringResource(Res.string.common_cancel)) }
            }
        }
    }

    if (picker) {
        AlertDialog(
            onDismissRequest = { picker = false },
            title = { Text(stringResource(Res.string.settings_assistant_address_saved)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    for (entry in saved) {
                        val current = AiSettings.sameAddress(entry.address, settings.address)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Row(
                                Modifier.weight(1f)
                                    .selectable(selected = current, onClick = { onUseSaved(entry.address); picker = false }, role = Role.RadioButton)
                                    .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(selected = current, onClick = null)
                                Column(Modifier.padding(start = 12.dp)) {
                                    Text(entry.address, style = MaterialTheme.typography.bodyMedium)
                                    if (entry.dictationModel.isNotBlank()) {
                                        Text(entry.dictationModel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                            if (!current) {
                                IconButton(onClick = { onRemoveSaved(entry.address) }) {
                                    Icon(Icons.Outlined.Close, contentDescription = stringResource(Res.string.settings_assistant_address_remove, entry.address))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { mode = AddressEdit.ADD; picker = false }) { Text(stringResource(Res.string.settings_assistant_address_add)) }
            },
            dismissButton = { TextButton(onClick = { picker = false }) { Text(stringResource(Res.string.common_close)) } },
        )
    }
}

@Composable
private fun ProviderDialog(selected: String?, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    ChoiceDialog(
        title = stringResource(Res.string.settings_assistant_provider_title),
        options = AiContract.providers.map { it.id to providerName(it) },
        selected = selected,
        onPick = onPick,
        onDismiss = onDismiss,
    )
}

@Composable
internal fun ChoiceDialog(
    title: String,
    options: List<Pair<String, String>>,
    selected: String?,
    onPick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                for ((id, name) in options) {
                    Row(
                        Modifier.fillMaxWidth()
                            .selectable(selected = id == selected, onClick = { onPick(id) }, role = Role.RadioButton)
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = id == selected, onClick = null)
                        Text(name, modifier = Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.common_close)) } },
    )
}

/** Shows the view model's one-off messages (key saved, a feature that needs a test first). */
@Composable
internal fun AssistantMessages(state: AssistantUiState, viewModel: AssistantSettingsViewModel, show: suspend (String) -> Unit) {
    LaunchedEffect(state.message) {
        val message = state.message ?: return@LaunchedEffect
        show(message.load())
        viewModel.clearMessage()
    }
}

@Suppress("unused")
private fun Modifier.clickableRow(onClick: () -> Unit) = clickable(onClick = onClick)

/** Opens a feature to try it, once it is set up and switched on. */
@Composable
private fun TryIt(enabled: Boolean, onClick: () -> Unit) {
    if (!enabled) return
    TextButton(onClick = onClick, modifier = Modifier.padding(start = 8.dp)) { Text(stringResource(Res.string.settings_assistant_try_it)) }
}

/** A provider's name: its own, except "Other", which says what it is in the language shown. */
@Composable
private fun providerName(preset: ProviderPreset): String =
    if (preset.id == "other") stringResource(Res.string.settings_assistant_provider_other) else preset.name
