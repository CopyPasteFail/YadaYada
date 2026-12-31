package app.hushpod.ui.route.settings.pane

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Key
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.rounded.ExploreOff
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import app.hushpod.automute.engine.HushCastPrefs
import app.hushpod.automute.engine.WorkerMode
import app.hushpod.DATA_SAFETY_URL
import app.hushpod.PRIVACY_POLICY_URL
import app.hushpod.R
import app.hushpod.TERMS_OF_SERVICE_URL
import app.hushpod.ui.component.settings.SettingsListItem
import app.hushpod.ui.component.settings.SettingsSwitchListItem
import app.hushpod.ui.component.settings.settingsGroup
import app.hushpod.ui.helper.LocalDatabase
import app.hushpod.ui.helper.LocalSettingsRepository
import app.hushpod.ui.route.settings.SettingsPaneKey
import app.hushpod.ui.vm.SettingsViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@kotlinx.parcelize.Parcelize
@Serializable
class SettingsPrivacyKey : SettingsPaneKey()

@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsPrivacyPane(
    navigationIcon: @Composable () -> Unit
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    // Configuration-aware resources for text set from callbacks (lint: LocalContextGetResourceValueCall).
    val resources = LocalResources.current
    val uriHandler = LocalUriHandler.current
    val snackbarHostState = remember { SnackbarHostState() }

    val db = LocalDatabase.current
    val settingsRepository = LocalSettingsRepository.current

    val vm = viewModel { SettingsViewModel(db, settingsRepository) }
    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                navigationIcon = navigationIcon,
                title = {
                    Text(stringResource(R.string.route_settings_privacy))
                }
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState)
        }
    ) {
        LazyColumn(
            Modifier
                .padding(it)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)
        ) {
            settingsGroup(spaceAbove = 0.dp) {
                row { pos ->
                    val disableApplePodcastsApi =
                        vm.repository.privacy.disableApplePodcastsApi.collectAsState(false)

                    SettingsSwitchListItem(
                        checked = disableApplePodcastsApi.value,
                        onCheckedChange = {
                            scope.launch {
                                vm.repository.privacy.setDisableApplePodcastsApi(it)
                            }
                        },
                        icon = {
                            Icon(Icons.Rounded.ExploreOff, "")
                        },
                        label = stringResource(R.string.route_settings_privacy_disable_apple_podcasts_api),
                        description = stringResource(R.string.route_settings_privacy_disable_apple_podcasts_api_description),
                        index = pos.index,
                        count = pos.count
                    )
                }
            }

            settingsGroup(header = resources.getString(R.string.privacy_section_data)) {
                row { pos ->
                    SettingsListItem(
                        icon = {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null)
                        },
                        label = stringResource(R.string.privacy_data_title),
                        // Says exactly what leaves the phone, and nothing it can't promise.
                        description = stringResource(
                            R.string.privacy_data_body_device
                        ),
                        index = pos.index,
                        count = pos.count,
                        onClick = {
                            uriHandler.openUri(DATA_SAFETY_URL)
                        }
                    )
                }
                row { pos ->
                    SettingsListItem(
                        icon = {
                            Icon(Icons.Rounded.Policy, contentDescription = null)
                        },
                        label = stringResource(R.string.privacy_policy),
                        description = stringResource(R.string.privacy_policy_body),
                        index = pos.index,
                        count = pos.count,
                        onClick = {
                            uriHandler.openUri(PRIVACY_POLICY_URL)
                        }
                    )
                }
                row { pos ->
                    SettingsListItem(
                        icon = {
                            Icon(Icons.Rounded.Description, contentDescription = null)
                        },
                        label = stringResource(R.string.privacy_terms),
                        description = stringResource(
                            R.string.privacy_terms_body
                        ),
                        index = pos.index,
                        count = pos.count,
                        onClick = {
                            uriHandler.openUri(TERMS_OF_SERVICE_URL)
                        }
                    )
                }
            }

            }
        }
    }
}