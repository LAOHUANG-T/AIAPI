package net.laohuangmc.aiapi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import net.laohuangmc.aiapi.R
import net.laohuangmc.aiapi.data.db.ProviderEntity
import net.laohuangmc.aiapi.data.db.SessionEntity
import net.laohuangmc.aiapi.data.model.ChatMode
import net.laohuangmc.aiapi.workspace.PermissionLevel

@Composable
fun SessionSettingsSheet(
    session: SessionEntity,
    providers: List<ProviderEntity>,
    onDismiss: () -> Unit,
    onSave: (String, ChatMode, String, Long, String) -> Unit
) {
    var systemPrompt by remember { mutableStateOf(session.systemPrompt) }
    var mode by remember { mutableStateOf(ChatMode.fromName(session.mode)) }
    var level by remember { mutableStateOf(PermissionLevel.fromName(session.permissionLevel)) }
    var providerId by remember { mutableStateOf(session.providerId) }
    var model by remember { mutableStateOf(session.model) }
    var providerMenu by remember { mutableStateOf(false) }

    val currentProvider = providers.firstOrNull { it.id == providerId }
    val availableModels = remember(currentProvider) {
        currentProvider?.let { p ->
            p.models.split(",", "\n", " ").map { it.trim() }.filter { it.isNotEmpty() }
                .ifEmpty { listOf(p.model) }
        } ?: emptyList()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                stringResource(R.string.session_settings_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                Modifier
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                FieldLabel(stringResource(R.string.session_provider))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            MaterialTheme.shapes.small
                        )
                        .clickable { providerMenu = true }
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = currentProvider?.name
                                ?: stringResource(R.string.session_not_selected),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        DropdownMenu(
                            expanded = providerMenu,
                            onDismissRequest = { providerMenu = false }
                        ) {
                            providers.filter { it.enabled }.forEach { p ->
                                DropdownMenuItem(
                                    text = { Text("${p.name} (${p.model})") },
                                    onClick = {
                                        providerId = p.id
                                        model = p.model
                                        providerMenu = false
                                    }
                                )
                            }
                        }
                        Text(
                            stringResource(R.string.common_switch),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                FieldLabel(stringResource(R.string.session_model))
                val modelMenuState = remember { mutableStateOf(false) }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant,
                            MaterialTheme.shapes.small
                        )
                        .clickable { modelMenuState.value = true }
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = model.ifBlank { stringResource(R.string.session_default_model) },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        DropdownMenu(
                            expanded = modelMenuState.value,
                            onDismissRequest = { modelMenuState.value = false }
                        ) {
                            availableModels.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m) },
                                    onClick = {
                                        model = m
                                        modelMenuState.value = false
                                    }
                                )
                            }
                        }
                        Text(
                            stringResource(R.string.common_choose),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            stringResource(R.string.session_custom_model),
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    textStyle = MaterialTheme.typography.bodySmall,
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )

                Spacer(Modifier.height(16.dp))
                FieldLabel(stringResource(R.string.session_mode))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeChip(
                        stringResource(ChatMode.CHAT.displayNameRes),
                        mode == ChatMode.CHAT,
                        Modifier.weight(1f)
                    ) { mode = ChatMode.CHAT }
                    ModeChip(
                        stringResource(ChatMode.WORK.displayNameRes),
                        mode == ChatMode.WORK,
                        Modifier.weight(1f)
                    ) { mode = ChatMode.WORK }
                }

                if (mode == ChatMode.WORK) {
                    Spacer(Modifier.height(12.dp))
                    FieldLabel(stringResource(R.string.level_permission))
                    PermissionLevel.entries.forEach { l ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(bottom = 5.dp)
                                .clip(MaterialTheme.shapes.extraSmall)
                                .background(
                                    if (level == l) {
                                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                )
                                .clickable { level = l }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = stringResource(l.displayNameRes) +
                                    " · " + stringResource(l.descriptionRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Spacer(Modifier.height(16.dp))
                FieldLabel(stringResource(R.string.session_system_prompt_edit))
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            stringResource(R.string.session_system_prompt_edit_hint),
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    textStyle = MaterialTheme.typography.bodySmall,
                    minLines = 4,
                    maxLines = 9,
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(systemPrompt, mode, level.name, providerId, model) }
            ) {
                Text(
                    stringResource(R.string.common_save),
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

@Composable
private fun ModeChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.small)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                MaterialTheme.shapes.small
            )
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
