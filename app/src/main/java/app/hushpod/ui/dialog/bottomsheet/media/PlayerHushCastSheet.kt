package app.hushpod.ui.dialog.bottomsheet.media

import app.hushpod.ui.theme.expressiveMenuShape
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.hushpod.automute.dsp.AdAutoSkipScope
import app.hushpod.automute.dsp.AdPolicyMode
import app.hushpod.automute.dsp.MuteActionMode
import app.hushpod.automute.dsp.ReadinessBadge
import app.hushpod.automute.storage.AdSegmentEntity
import app.hushpod.automute.storage.effectiveRules
import app.hushpod.automute.storage.loadResolvedMuteWindowsByEpisode
import app.hushpod.automute.storage.AutoMuteDatabase
import app.hushpod.automute.storage.EpisodeAnalysisStatusEntity
import app.hushpod.automute.storage.MuteSegmentEntity
import app.hushpod.automute.storage.WordIndexBlob
import app.hushpod.SettingsRepository
import app.hushpod.api.chapters.ResolvedChapter
import app.hushpod.background.HushCastEngineBridge
import app.hushpod.ui.component.common.SheetOverscroll
import app.hushpod.ui.component.media.EpisodeReadinessBadge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalMaterial3ExpressiveApi::class,
    ExperimentalLayoutApi::class
)
@Composable
fun PlayerHushCastSheet(
    episodeId: String,
    episodeTitle: String,
    origin: String,
    isDownloaded: Boolean,
    analysisStatus: EpisodeAnalysisStatusEntity?,
    muteSegments: List<MuteSegmentEntity>,
    adSegments: List<AdSegmentEntity>,
    chapters: List<ResolvedChapter>,
    transcriptBlob: WordIndexBlob?,
    settingsRepository: SettingsRepository,
    devMode: Boolean,
    onProcessNow: () -> Unit,
    onReprocessNow: () -> Unit = onProcessNow,
    onProcessStage: (String) -> Unit = {},
    onCancelProcessing: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val player = androidx.lifecycle.viewmodel.compose.viewModel<app.hushpod.ui.vm.MediaPlayerViewModel>()

    val badge = remember(analysisStatus?.badge) {
        runCatching { analysisStatus?.badge?.let { ReadinessBadge.valueOf(it) } }.getOrNull()
            ?: ReadinessBadge.NOT_PROCESSED
    }

    val autoSkipScope by settingsRepository.hushCast.adAutoSkipScope.collectAsStateWithLifecycle(
        initialValue = HushCastEngineBridge.autoSkipScope
    )
    val autoSkipClasses by settingsRepository.hushCast.adAutoSkipClasses.collectAsStateWithLifecycle(
        initialValue = HushCastEngineBridge.autoSkipClasses
    )
    val muteActionMode by settingsRepository.hushCast.muteActionMode.collectAsStateWithLifecycle(
        initialValue = HushCastEngineBridge.defaultActionMode
    )
    val bleepStyle by settingsRepository.hushCast.bleepStyle.collectAsStateWithLifecycle(
        initialValue = HushCastEngineBridge.bleepStyle
    )
    val muteCustomUri by settingsRepository.hushCast.muteCustomSoundUri.collectAsStateWithLifecycle(initialValue = null)
    val customSounds by settingsRepository.hushCast.customSounds.collectAsStateWithLifecycle(initialValue = emptyList())
    val skipSoundEnabled by settingsRepository.hushCast.sponsorSkipSoundEnabled.collectAsStateWithLifecycle(
        initialValue = HushCastEngineBridge.sponsorSkipSoundEnabled
    )
    val skipSound by settingsRepository.hushCast.skipSound.collectAsStateWithLifecycle(initialValue = HushCastEngineBridge.skipSound)
    val skipCustomUri by settingsRepository.hushCast.sponsorSkipSoundUri.collectAsStateWithLifecycle(initialValue = null)

    var showMoreOptions by remember { mutableStateOf(false) }

    val hushLabels = app.hushpod.ui.hushcast.HushCastLabels

    // M3: close with the sheet's slide-down, then run the action.
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    fun hideThen(after: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion { after() }
    }

    ModalBottomSheet(
        sheetState = sheetState,
        onDismissRequest = onDismiss
    ) {
        SheetOverscroll {
        PlayerSheetBlur()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Yada Yada",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold
                )
                EpisodeReadinessBadge(
                    badge = badge,
                    progressPercent = analysisStatus?.progressPercent ?: 0
                )
            }

            Spacer(Modifier.height(12.dp))
            val policy by HushCastEngineBridge.resolvedAudioPolicyFlow.collectAsStateWithLifecycle()
            policy?.takeIf { it.episodeId == episodeId }?.let { active ->
                ProfilePicker(active, badge, origin.isNotBlank()) { duration, profile ->
                    player.applyProfile(episodeId, origin, duration, profile)
                }
            }
            HorizontalDivider()
            Spacer(Modifier.height(12.dp))

            when (badge) {
                ReadinessBadge.ANALYZING -> {
                    val pct = (analysisStatus?.progressPercent ?: 0).coerceIn(0, 100)
                    Text(
                        text = analysisStatus?.stageLabel?.ifBlank { "Processing… $pct%" } ?: "Processing… $pct%",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(8.dp))
                    androidx.compose.material3.LinearWavyProgressIndicator(
                        progress = { pct / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onCancelProcessing,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel processing")
                    }
                }
                ReadinessBadge.NOT_PROCESSED -> {
                    val modelManager = remember(context) { app.hushpod.automute.engine.ModelManager(context) }
                    var needsPipelineUpdate by remember(context) {
                        mutableStateOf(
                            !app.hushpod.automute.engine.HushCastPrefs.isWorkerActive(context) &&
                                modelManager.hasOutdatedOrIncompleteModels()
                        )
                    }
                    var upgradeProgress by remember { mutableStateOf<app.hushpod.automute.engine.ModelDownloadProgress?>(null) }
                    var upgradeError by remember { mutableStateOf<String?>(null) }

                    if (needsPipelineUpdate) {
                        androidx.compose.material3.Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = "AI pipeline update required",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Your saved on-device AI models are outdated. Updating will download the new models and automatically remove the old files.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                upgradeProgress?.let { p ->
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = "Updating ${p.modelName}…",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    val frac = if (p.totalBytes > 0L) p.bytesDownloaded.toFloat() / p.totalBytes.toFloat() else 0f
                                    androidx.compose.material3.LinearWavyProgressIndicator(
                                        progress = { frac.coerceIn(0f, 1f) },
                                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                                    )
                                }
                                upgradeError?.let { err ->
                                    Spacer(Modifier.height(6.dp))
                                    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                                }
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    enabled = upgradeProgress == null,
                                    onClick = {
                                        upgradeError = null
                                        scope.launch {
                                            try {
                                                withContext(Dispatchers.IO) {
                                                    modelManager.ensureAllModels { prog -> upgradeProgress = prog }
                                                }
                                                needsPipelineUpdate = !modelManager.areWordMuteModelsReady()
                                            } catch (t: Throwable) {
                                                upgradeError = t.message ?: "Model update failed"
                                            } finally {
                                                upgradeProgress = null
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(if (upgradeProgress != null) "Updating models…" else "Update models now")
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = { hideThen(onProcessNow) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (isDownloaded) "Process episode" else "Download & process")
                        }
                    }
                }
                ReadinessBadge.READY, ReadinessBadge.WORD_MUTE_READY -> {
                    // R4: processed episodes can be re-processed from here again.
                    val outdated = (analysisStatus?.pipelineVersion ?: 0) <
                        app.hushpod.automute.pipeline.AutoMuteAnalyzer.CURRENT_PIPELINE_VERSION
                    if (outdated) {
                        androidx.compose.material3.FilledTonalButton(
                            onClick = { hideThen(onProcessNow) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Update processing")
                        }
                        Text(
                            text = "Improved timing and transcripts are available for this episode.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    } else {
                        androidx.compose.material3.TextButton(onClick = { hideThen(onReprocessNow) }) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Re-process episode")
                        }
                    }

                    val workerActive = app.hushpod.automute.engine.HushCastPrefs.isWorkerActive(context)
                    val workerMode = app.hushpod.automute.engine.HushCastPrefs.getWorkerMode(context)
                    if (app.hushpod.background.work.CloudForcePolicy.shouldShowStageReprocessOptions(
                            workerMode = workerMode,
                            isWorkerActive = workerActive
                        )
                    ) {
                        var showAdvancedReprocess by remember { mutableStateOf(false) }
                        TextButton(
                            onClick = { showAdvancedReprocess = !showAdvancedReprocess },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Advanced")
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = if (showAdvancedReprocess) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null
                            )
                        }
                        AnimatedVisibility(
                            visible = showAdvancedReprocess,
                            enter = app.hushpod.ui.theme.AppMotion.expandVerticallyIn(),
                            exit = app.hushpod.ui.theme.AppMotion.shrinkVerticallyOut()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Re-run specific pipeline stages on the worker without re-transcribing.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                listOf(
                                    "SUMMARY_CHAPTERS" to "Re-run Summary & Chapters",
                                    "ADS_AND_SUMMARY" to "Re-run Ads & Summary",
                                    "ALIGN_WORDS" to "Re-align Words"
                                ).forEach { (stage, label) ->
                                    OutlinedButton(
                                        onClick = { hideThen { onProcessStage(stage) } },
                                        enabled = workerActive,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(label)
                                    }
                                }
                                if (!workerActive) {
                                    Text(
                                        text = "Requires your own computer to be set up as the worker in Settings.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))

            Spacer(Modifier.height(12.dp))

            // I10: this choice is the auto-skip confidence (all podcasts), not a scope.  Say so.
            Text(
                text = "Auto-skip",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = when (autoSkipScope) {
                    AdAutoSkipScope.HIGH_CONFIDENCE_ONLY -> "Skips ads Yada Yada is sure about. All podcasts."
                    AdAutoSkipScope.ALL_DETECTED -> "Skips every detected ad, including likely ones. All podcasts."
                    AdAutoSkipScope.MODERATE_AND_HIGH -> "Balanced, set in Settings. All podcasts."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            val scopeChoices = listOf(
                AdAutoSkipScope.HIGH_CONFIDENCE_ONLY to "Confirmed sponsors",
                AdAutoSkipScope.ALL_DETECTED to "All detected ads"
            )
            app.hushpod.ui.component.common.ConnectedSingleChoiceGroup(
                options = scopeChoices,
                selected = scopeChoices.firstOrNull { it.first == autoSkipScope } ?: scopeChoices.first(),
                onSelect = { (choice, _) ->
                    scope.launch {
                        settingsRepository.hushCast.setAdAutoSkipScope(choice)
                        HushCastEngineBridge.autoSkipScope = choice
                    }
                }
            ) { (_, label) ->
                Text(label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }

            Spacer(Modifier.height(8.dp))

            TextButton(
                onClick = { showMoreOptions = !showMoreOptions },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (showMoreOptions) "Fewer options" else "More options")
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = if (showMoreOptions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = null
                )
            }

            AnimatedVisibility(
                visible = showMoreOptions,
                enter = app.hushpod.ui.theme.AppMotion.expandVerticallyIn(),
                exit = app.hushpod.ui.theme.AppMotion.shrinkVerticallyOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Mute style",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(6.dp))
                    app.hushpod.ui.component.common.ConnectedSingleChoiceGroup(
                        options = hushLabels.userModes,
                        selected = hushLabels.userModes.firstOrNull { hushLabels.sameUserChoice(it, muteActionMode) }
                            ?: hushLabels.userModes.first(),
                        onSelect = { mode ->
                            // "Sound" is the selected custom sound when there is one, else the tone (item 20).
                            val target = hushLabels.resolveUserChoice(mode, muteCustomUri)
                            HushCastEngineBridge.defaultActionMode = target
                            scope.launch(Dispatchers.IO) {
                                settingsRepository.hushCast.setMuteActionMode(target)
                            }
                        }
                    ) { mode ->
                        Text(
                            hushLabels.modeLabel(mode),
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
                    }

                    if (app.hushpod.ui.hushcast.HushCastLabels.isSound(muteActionMode)) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Mute sound",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        app.hushpod.automute.dsp.BleepStyle.entries.forEach { style ->
                            SoundChoiceRow(
                                label = style.label + if (style == app.hushpod.automute.dsp.BleepStyle.DEFAULT) " (Default)" else "",
                                selected = muteActionMode == MuteActionMode.BEEP && bleepStyle == style,
                                onSelect = {
                                    HushCastEngineBridge.bleepStyle = style
                                    HushCastEngineBridge.defaultActionMode = MuteActionMode.BEEP
                                    HushCastEngineBridge.previewBleep(style)
                                    scope.launch(Dispatchers.IO) {
                                        settingsRepository.hushCast.setBleepStyle(style)
                                        settingsRepository.hushCast.setMuteActionMode(MuteActionMode.BEEP)
                                        // A built-in tone is now the selection, so no custom sound is
                                        // selected (item 20; legacy sounds were migrated to the list).
                                        settingsRepository.hushCast.setMuteCustomSoundUri(null)
                                    }
                                },
                                onTest = { HushCastEngineBridge.previewBleep(style) }
                            )
                        }
                        customSounds.forEach { preset ->
                            SoundChoiceRow(
                                label = preset.name,
                                selected = muteActionMode == MuteActionMode.CUSTOM_SOUND && muteCustomUri == preset.uri,
                                onSelect = {
                                    HushCastEngineBridge.loadCustomMuteSound(context, preset.uri)
                                    HushCastEngineBridge.defaultActionMode = MuteActionMode.CUSTOM_SOUND
                                    HushCastEngineBridge.previewCustomSound(context, preset.uri)
                                    scope.launch(Dispatchers.IO) {
                                        settingsRepository.hushCast.setMuteCustomSoundUri(preset.uri)
                                        settingsRepository.hushCast.setMuteActionMode(MuteActionMode.CUSTOM_SOUND)
                                    }
                                },
                                onTest = { HushCastEngineBridge.previewCustomSound(context, preset.uri) }
                            )
                        }
                    }

                    if (skipSoundEnabled) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Skip sound",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        app.hushpod.SkipSound.entries.forEach { sound ->
                            SoundChoiceRow(
                                label = sound.label + if (sound == app.hushpod.SkipSound.WHOOSH) " (Default)" else "",
                                selected = skipCustomUri == null && skipSound == sound,
                                onSelect = {
                                    HushCastEngineBridge.skipSound = sound
                                    HushCastEngineBridge.sponsorSkipSoundUri = null
                                    HushCastEngineBridge.previewSkipSound(context, sound)
                                    scope.launch(Dispatchers.IO) {
                                        settingsRepository.hushCast.setSkipSound(sound)
                                        settingsRepository.hushCast.setSponsorSkipSoundUri(null)
                                    }
                                },
                                onTest = { HushCastEngineBridge.previewSkipSound(context, sound) }
                            )
                        }
                        customSounds.forEach { preset ->
                            SoundChoiceRow(
                                label = preset.name,
                                selected = skipCustomUri == preset.uri,
                                onSelect = {
                                    HushCastEngineBridge.sponsorSkipSoundUri = preset.uri
                                    HushCastEngineBridge.previewCustomSound(context, preset.uri)
                                    scope.launch(Dispatchers.IO) {
                                        settingsRepository.hushCast.setSponsorSkipSoundUri(preset.uri)
                                    }
                                },
                                onTest = { HushCastEngineBridge.previewCustomSound(context, preset.uri) }
                            )
                        }
                    }

                    val podcastAutoSkipClasses by remember(origin) {
                        settingsRepository.hushCast.podcastAutoSkipClasses(origin)
                    }.collectAsStateWithLifecycle(initialValue = null)
                    val effectiveSkipClasses = podcastAutoSkipClasses ?: autoSkipClasses
                    val hasSkipClassesOverride = podcastAutoSkipClasses != null

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (hasSkipClassesOverride) "Skip categories (this show)" else "Skip categories",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (hasSkipClassesOverride) {
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        settingsRepository.hushCast.setPodcastAutoSkipClasses(origin, null)
                                        HushCastEngineBridge.autoSkipClasses = autoSkipClasses
                                    }
                                }
                            ) {
                                Text("Use global default")
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            "sponsor_ad" to "Sponsors / ads",
                            "house_promo" to "Show promos",
                            "membership_pitch" to "Membership pitches",
                            "boilerplate" to "Intros / outros"
                        ).forEach { (cls, label) ->
                            val selected = cls in effectiveSkipClasses
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    val updated = if (selected) effectiveSkipClasses - cls else effectiveSkipClasses + cls
                                    HushCastEngineBridge.autoSkipClasses = updated
                                    scope.launch {
                                        settingsRepository.hushCast.setPodcastAutoSkipClasses(origin, updated)
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                    }

                    if (devMode) {
                        Spacer(Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val uri = withContext(Dispatchers.IO) {
                                        val root = JSONObject().apply {
                                            put("episodeId", episodeId)
                                            put("title", episodeTitle)
                                            put("mutes", JSONArray().apply {
                                                muteSegments.forEach { m ->
                                                    put(JSONObject().apply {
                                                        put("startMs", m.startMs)
                                                        put("endMs", m.endMs)
                                                        put("word", m.word)
                                                        put("enabled", m.enabled)
                                                    })
                                                }
                                            })
                                            put("ads", JSONArray().apply {
                                                adSegments.forEach { a ->
                                                    put(JSONObject().apply {
                                                        put("startMs", a.startMs)
                                                        put("endMs", a.endMs)
                                                        put("confidence", a.confidence)
                                                        put("adClass", a.adClass)
                                                    })
                                                }
                                            })
                                            put("chapters", JSONArray().apply {
                                                chapters.forEach { ch ->
                                                    put(JSONObject().apply {
                                                        put("startMs", ch.startMs)
                                                        put("publishedStartMs", ch.publishedStartMs)
                                                        put("title", ch.title)
                                                        put("source", ch.source)
                                                    })
                                                }
                                            })
                                        }
                                        val exportDir = File(context.cacheDir, "export").apply { mkdirs() }
                                        val outFile = File(exportDir, "hushcast_timeline_${episodeId.hashCode()}.json")
                                        outFile.writeText(root.toString())
                                        FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            outFile
                                        )
                                    }
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Export timeline data"))
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Export timeline data (developer)")
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
        }
    }
}

/** One choosable sound: radio, name, and a Test button that plays it (R13). */
@Composable
private fun SoundChoiceRow(
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    onTest: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectableRow(selected, onSelect),
        verticalAlignment = Alignment.CenterVertically
    ) {
        androidx.compose.material3.RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        Text(text = label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        androidx.compose.material3.IconButton(onClick = onTest) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = "Play ${label.removeSuffix(" (Default)")} sample"
            )
        }
    }
}

private fun Modifier.selectableRow(selected: Boolean, onClick: () -> Unit): Modifier =
    this.then(
        Modifier.selectable(
            selected = selected,
            role = androidx.compose.ui.semantics.Role.RadioButton,
            onClick = onClick
        )
    )
