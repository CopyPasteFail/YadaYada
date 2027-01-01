package app.hushpod.ui.dialog.bottomsheet

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Label
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.hushpod.R
import app.hushpod.ui.component.layout.ErrorLayout
import app.hushpod.ui.helper.LocalDatabase
import app.hushpod.ui.helper.LocalSettingsRepository
import app.hushpod.ui.theme.Typography
import app.hushpod.ui.vm.list.ListCreateBottomSheetState
import app.hushpod.ui.vm.list.ListCreateBottomSheetViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun ListCreateBottomSheet(
    onDismiss: () -> Unit
) {
    val db = LocalDatabase.current
    val vm = remember { ListCreateBottomSheetViewModel() }


    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(vm.done.value) {
        if(!vm.done.value) return@LaunchedEffect
        sheetState.hide()
        onDismiss()
    }


    ModalBottomSheet(
        onDismissRequest = {
            onDismiss()
        },
        sheetState = sheetState
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp)
        ) {
            AnimatedContent(
                transitionSpec = app.hushpod.ui.theme.AppMotion.contentSwap(),
                targetState = vm.state.value
            ) { state ->
                when(state) {
                    is ListCreateBottomSheetState.Idle -> Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            modifier = Modifier.fillMaxWidth(),
                            text = stringResource(R.string.dialog_create_new_list_title),
                            style = Typography.headlineMediumEmphasized,
                            textAlign = TextAlign.Center
                        )

                        TextField(
                            modifier = Modifier.fillMaxWidth(),
                            value = vm.name.value,
                            onValueChange = {
                                vm.name.value = it
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Label,
                                    contentDescription = stringResource(R.string.form_name)
                                )
                            },
                            label = {
                                Text(stringResource(R.string.form_name))
                            },
                            singleLine = true,
                        )

                        TextField(
                            modifier = Modifier.fillMaxWidth(),
                            value = vm.description.value,
                            onValueChange = {
                                vm.description.value = it
                            },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Description,
                                    contentDescription = stringResource(R.string.form_description)
                                )
                            },
                            label = {
                                Text(stringResource(R.string.form_description))
                            }
                        )

                        PlaylistOptions(
                            isSystemList = false,
                            removePlayed = vm.removePlayed.value,
                            onRemovePlayedChange = { vm.removePlayed.value = it }
                        )

                        Button(
                            modifier = Modifier.align(Alignment.End),
                            enabled = vm.name.value.isNotBlank(),
                            onClick = {
                                vm.create(db)
                            }
                        ) {
                            Text(stringResource(R.string.common_action_create))
                        }
                    }

                    is ListCreateBottomSheetState.Error -> {
                        ErrorLayout {
                            Text(state.reason)
                        }
                    }
                }
            }
        }
    }

}

@Composable
internal fun PlaylistOptions(
    isSystemList: Boolean,
    removePlayed: Boolean,
    onRemovePlayedChange: (Boolean) -> Unit
) {
        if (!isSystemList) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onRemovePlayedChange(!removePlayed) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Remove played episodes", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Automatically remove episodes from this playlist once finished",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.width(12.dp))
                Switch(
                    checked = removePlayed,
                    onCheckedChange = onRemovePlayedChange
                )
            }
        }
}
