package net.laohuangmc.aiapi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import net.laohuangmc.aiapi.R
import net.laohuangmc.aiapi.data.db.ProviderEntity
import net.laohuangmc.aiapi.data.model.ChatMode
import net.laohuangmc.aiapi.ui.components.PermissionWarningDialog
import net.laohuangmc.aiapi.ui.components.WorkspacePicker
import net.laohuangmc.aiapi.ui.icons.AppIcons
import net.laohuangmc.aiapi.workspace.PermissionLevel

@Composable
fun NewSessionDialog(
    providers: List<ProviderEntity>,
    onDismiss: () -> Unit,
    onCreate: (ProviderEntity, ChatMode, String, String, String?, Boolean) -> Unit
) {
    val enabledProviders = remember(providers) { providers.filter { it.enabled } }
    var selectedProvider by remember { mutableStateOf(enabledProviders.firstOrNull()) }
    var mode by remember { mutableStateOf(ChatMode.CHAT) }
    var workLevel by remember { mutableStateOf(PermissionLevel.STRICT) }
    var systemPrompt by remember { mutableStateOf("") }
    var searchEnabled by remember { mutableStateOf(false) }
    var workspaceUri by remember { mutableStateOf<String?>(null) }
    var showFullWarning by remember { mutableStateOf(false) }

    // 工作目录选取器
    val context = androidx.compose.ui.platform.LocalContext.current
    val workspaceManager = remember {
        (context.applicationContext as net.laohuangmc.aiapi.AiApiApp).workspaceManager
    }
    val pickDirLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            workspaceManager.persistPermission(uri)
            workspaceUri = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                stringResource(R.string.session_new_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                Modifier
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                FieldLabel(stringResource(R.string.session_choose_provider))
                if (enabledProviders.isEmpty()) {
                    Text(
                        stringResource(R.string.session_no_provider_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    enabledProviders.forEach { p ->
                        ProviderChoiceRow(
                            provider = p,
                            selected = selectedProvider?.id == p.id,
                            onClick = { selectedProvider = p }
                        )
                    }
                }

                Spacer(Modifier.height(16.dp))
                FieldLabel(stringResource(R.string.session_mode))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ModeCard(
                        title = stringResource(ChatMode.CHAT.displayNameRes),
                        desc = stringResource(R.string.mode_chat_short),
                        selected = mode == ChatMode.CHAT,
                        modifier = Modifier.weight(1f)
                    ) { mode = ChatMode.CHAT }
                    ModeCard(
                        title = stringResource(ChatMode.WORK.displayNameRes),
                        desc = stringResource(R.string.mode_work_short),
                        selected = mode == ChatMode.WORK,
                        modifier = Modifier.weight(1f)
                    ) { mode = ChatMode.WORK }
                }

                if (mode == ChatMode.WORK) {
                    Spacer(Modifier.height(14.dp))
                    FieldLabel(stringResource(R.string.level_permission))
                    PermissionLevel.entries.forEach { level ->
                        LevelRow(
                            level = level,
                            selected = workLevel == level,
                            onClick = {
                                if (level == PermissionLevel.FULL &&
                                    workLevel != PermissionLevel.FULL
                                ) {
                                    showFullWarning = true
                                } else {
                                    workLevel = level
                                }
                            }
                        )
                        // 当前选中档位的警告说明
                        if (workLevel == level) {
                            Text(
                                text = stringResource(level.warningRes),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (level == PermissionLevel.FULL) {
                                    net.laohuangmc.aiapi.ui.theme.AccentAmber
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.padding(start = 10.dp, bottom = 6.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    FieldLabel(stringResource(R.string.workspace_section))
                    WorkspacePicker(
                        displayName = remember(workspaceUri) {
                            workspaceManager.displayName(workspaceUri)
                        },
                        accessible = workspaceUri == null ||
                            workspaceManager.isAccessible(workspaceUri),
                        onPick = { pickDirLauncher.launch(null) },
                        onClear = { workspaceUri = null }
                    )
                }

                Spacer(Modifier.height(14.dp))
                // 联网搜索（两种模式均可用）
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.search_enabled),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.search_subtitle),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    androidx.compose.material3.Switch(
                        checked = searchEnabled,
                        onCheckedChange = { searchEnabled = it }
                    )
                }

                Spacer(Modifier.height(16.dp))
                FieldLabel(stringResource(R.string.session_system_prompt))
                OutlinedTextField(
                    value = systemPrompt,
                    onValueChange = { systemPrompt = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            stringResource(R.string.session_system_prompt_hint),
                            style = MaterialTheme.typography.bodySmall
                        )
                    },
                    textStyle = MaterialTheme.typography.bodySmall,
                    minLines = 3,
                    maxLines = 6,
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
                onClick = {
                    selectedProvider?.let {
                        onCreate(
                            it,
                            mode,
                            systemPrompt,
                            workLevel.name,
                            if (mode == ChatMode.WORK) workspaceUri else null,
                            searchEnabled
                        )
                    }
                },
                enabled = selectedProvider != null
            ) {
                Text(
                    stringResource(R.string.common_create),
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )

    // 完全权限二次确认
    if (showFullWarning) {
        PermissionWarningDialog(
            onConfirm = {
                workLevel = PermissionLevel.FULL
                showFullWarning = false
            },
            onDismiss = { showFullWarning = false }
        )
    }
}

@Composable
internal fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}

@Composable
private fun ProviderChoiceRow(
    provider: ProviderEntity,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 6.dp)
            .clip(MaterialTheme.shapes.small)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                MaterialTheme.shapes.small
            )
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = provider.name,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "${provider.type} · ${provider.model}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (selected) {
            Icon(
                AppIcons.Check,
                null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun ModeCard(
    title: String,
    desc: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier
            .clip(MaterialTheme.shapes.small)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outlineVariant,
                MaterialTheme.shapes.small
            )
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            color = if (selected) MaterialTheme.colorScheme.primary
            else MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(2.dp))
        Text(
            desc,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LevelRow(
    level: PermissionLevel,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(bottom = 5.dp)
            .clip(MaterialTheme.shapes.extraSmall)
            .background(
                if (selected) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.5f)
                else Color.Transparent
            )
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.tertiary
                else MaterialTheme.colorScheme.outlineVariant,
                MaterialTheme.shapes.extraSmall
            )
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (level == PermissionLevel.FULL) {
                AppIcons.Construction
            } else {
                AppIcons.Chat
            },
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.tertiary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(9.dp))
        Column {
            Text(
                stringResource(level.displayNameRes),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
            Text(
                stringResource(level.descriptionRes),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
