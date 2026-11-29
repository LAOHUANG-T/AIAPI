package net.laohuangmc.aiapi.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import net.laohuangmc.aiapi.R
import net.laohuangmc.aiapi.data.db.ProviderEntity
import net.laohuangmc.aiapi.data.model.ProviderType
import net.laohuangmc.aiapi.ui.components.Badge
import net.laohuangmc.aiapi.ui.components.EmptyState
import net.laohuangmc.aiapi.ui.components.HairLine
import net.laohuangmc.aiapi.ui.components.LanguageSelector
import net.laohuangmc.aiapi.ui.components.SectionHeader
import net.laohuangmc.aiapi.ui.icons.AppIcons
import net.laohuangmc.aiapi.ui.theme.AccentAmber
import net.laohuangmc.aiapi.ui.theme.AccentCyan
import net.laohuangmc.aiapi.ui.theme.AccentGreen
import net.laohuangmc.aiapi.ui.theme.AccentPurple
import net.laohuangmc.aiapi.ui.components.CapabilitySection
import net.laohuangmc.aiapi.ui.viewmodel.MainViewModel

@Composable
fun SettingsScreen(vm: MainViewModel) {
    val providers by vm.providers.collectAsState()
    val searchConfigs by vm.searchConfigs.collectAsState()
    var editing by remember { mutableStateOf<ProviderEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<ProviderEntity?>(null) }
    var editingSearch by remember {
        mutableStateOf<net.laohuangmc.aiapi.data.db.SearchConfigEntity?>(null)
    }
    var showSearchEditor by remember { mutableStateOf(false) }

    // 能力检测：进入页面时自动探测一次
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val capabilityManager = remember {
        (context.applicationContext as net.laohuangmc.aiapi.AiApiApp).capabilityManager
    }
    val capabilityState by capabilityManager.state.collectAsState()
    LaunchedEffect(Unit) { capabilityManager.refresh() }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .windowInsetsPadding(WindowInsets.statusBars)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        stringResource(R.string.settings_subtitle, providers.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = {
                    editing = null
                    showEditor = true
                }) {
                    Icon(
                        AppIcons.Add,
                        stringResource(R.string.settings_add_config),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            HairLine()
        }

        if (providers.isEmpty()) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                EmptyState(
                    icon = AppIcons.Key,
                    title = stringResource(R.string.settings_empty_title),
                    description = stringResource(R.string.settings_empty_desc),
                    action = {
                        Button(onClick = {
                            editing = null
                            showEditor = true
                        }) {
                            Icon(AppIcons.Add, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.settings_add_config))
                        }
                    }
                )
            }
        } else {
            LazyColumn(
                Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    SectionHeader(
                        title = stringResource(R.string.settings_configured),
                        subtitle = stringResource(R.string.settings_configured_sub),
                        accentColor = AccentCyan
                    )
                }
                items(providers, key = { it.id }) { p ->
                    ProviderCard(
                        provider = p,
                        onEdit = {
                            editing = p
                            showEditor = true
                        },
                        onDelete = { deleting = p }
                    )
                }

                // ------------------------------------------------ 联网搜索
                item {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.weight(1f)) {
                            SectionHeader(
                                title = stringResource(R.string.search_section),
                                subtitle = stringResource(R.string.search_subtitle),
                                accentColor = AccentCyan
                            )
                        }
                        TextButton(onClick = {
                            editingSearch = null
                            showSearchEditor = true
                        }) {
                            Text(
                                stringResource(R.string.common_add),
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
                item {
                    if (searchConfigs.isEmpty()) {
                        Text(
                            text = stringResource(R.string.search_provider_none),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 6.dp)
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            searchConfigs.forEach { config ->
                                SearchConfigRow(
                                    config = config,
                                    onEdit = {
                                        editingSearch = config
                                        showSearchEditor = true
                                    },
                                    onDelete = { vm.deleteSearchConfig(config.id) }
                                )
                            }
                        }
                    }
                }

                // ------------------------------------------------ 能力与权限
                item {
                    Spacer(Modifier.height(10.dp))
                    SectionHeader(
                        title = stringResource(R.string.capability_section),
                        subtitle = stringResource(R.string.capability_subtitle),
                        accentColor = AccentAmber
                    )
                }
                item {
                    CapabilitySection(
                        state = capabilityState,
                        onRefresh = {
                            scope.launch { capabilityManager.refresh(force = true) }
                        },
                        onRequestShizuku = { capabilityManager.requestShizukuPermission() }
                    )
                }

                // ------------------------------------------------ 语言设置
                item {
                    Spacer(Modifier.height(10.dp))
                    SectionHeader(
                        title = stringResource(R.string.language_section),
                        subtitle = stringResource(R.string.language_subtitle),
                        accentColor = AccentGreen
                    )
                }
                item {
                    LanguageSelector()
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    SectionHeader(
                        title = stringResource(R.string.settings_about),
                        subtitle = stringResource(R.string.settings_about_sub),
                        accentColor = AccentPurple
                    )
                }
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .background(MaterialTheme.colorScheme.surfaceContainer)
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.outlineVariant,
                                MaterialTheme.shapes.medium
                            )
                            .padding(14.dp)
                    ) {
                        Text(
                            stringResource(R.string.app_name),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(
                            stringResource(R.string.settings_about_text),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }

    if (showEditor) {
        ProviderEditorDialog(
            initial = editing,
            onDismiss = { showEditor = false },
            onSave = { p ->
                vm.saveProvider(p) { showEditor = false }
            }
        )
    }

    if (showSearchEditor) {
        net.laohuangmc.aiapi.ui.components.SearchConfigEditor(
            initial = editingSearch,
            onDismiss = { showSearchEditor = false },
            onSave = { config ->
                vm.saveSearchConfig(config)
                showSearchEditor = false
            }
        )
    }

    deleting?.let { target ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text(stringResource(R.string.settings_delete_title)) },
            text = { Text(stringResource(R.string.settings_delete_message, target.name)) },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteProvider(target.id)
                    deleting = null
                }) {
                    Text(
                        stringResource(R.string.common_delete),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

@Composable
private fun ProviderCard(
    provider: ProviderEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val typeColor = when (provider.type) {
        ProviderType.OPENAI.name -> AccentCyan
        ProviderType.ANTHROPIC.name -> AccentAmber
        else -> AccentPurple
    }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, typeColor.copy(alpha = 0.3f), MaterialTheme.shapes.medium)
            .padding(13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(typeColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    AppIcons.SmartToy,
                    null,
                    tint = typeColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        provider.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.width(6.dp))
                    Badge(
                        stringResource(
                            if (provider.enabled) R.string.settings_enabled
                            else R.string.settings_disabled
                        ),
                        if (provider.enabled) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        filled = true
                    )
                }
                Text(
                    provider.model,
                    style = MaterialTheme.typography.labelSmall,
                    color = typeColor
                )
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(
                    AppIcons.Edit,
                    stringResource(R.string.common_edit),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(
                    AppIcons.Delete,
                    stringResource(R.string.common_delete),
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
        Spacer(Modifier.height(9.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = provider.type,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = maskKey(provider.apiKey),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "T=${provider.temperature} · ${provider.maxTokens}tok",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun maskKey(key: String): String = when {
    key.isBlank() -> stringResource(R.string.settings_no_key)
    key.length <= 10 -> "•".repeat(key.length)
    else -> key.take(6) + "•".repeat(6) + key.takeLast(4)
}

@Composable
private fun ProviderEditorDialog(
    initial: ProviderEntity?,
    onDismiss: () -> Unit,
    onSave: (ProviderEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var type by remember {
        mutableStateOf(ProviderType.fromName(initial?.type ?: ProviderType.OPENAI.name))
    }
    var baseUrl by remember {
        mutableStateOf(initial?.baseUrl ?: ProviderType.OPENAI.defaultBaseUrl)
    }
    var apiKey by remember { mutableStateOf(initial?.apiKey ?: "") }
    var model by remember { mutableStateOf(initial?.model ?: "gpt-4o") }
    var models by remember { mutableStateOf(initial?.models ?: "") }
    var temperature by remember { mutableStateOf(initial?.temperature ?: 0.7f) }
    var maxTokens by remember { mutableStateOf((initial?.maxTokens ?: 2048).toString()) }
    var enabled by remember { mutableStateOf(initial?.enabled ?: true) }
    var showKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                stringResource(
                    if (initial == null) R.string.settings_editor_add
                    else R.string.settings_editor_edit
                ),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                FieldLabel(stringResource(R.string.settings_provider))
                Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    ProviderType.entries.forEach { t ->
                        TypeChip(
                            label = if (t.compatibleDisplayNameRes != 0) {
                                stringResource(t.compatibleDisplayNameRes)
                            } else {
                                t.displayName
                            },
                            selected = type == t,
                            modifier = Modifier.weight(1f)
                        ) {
                            type = t
                            if (baseUrl.isBlank() ||
                                baseUrl == ProviderType.OPENAI.defaultBaseUrl ||
                                baseUrl == ProviderType.ANTHROPIC.defaultBaseUrl
                            ) {
                                baseUrl = t.defaultBaseUrl
                            }
                            if (model.isBlank() || model == "gpt-4o") {
                                model = if (t == ProviderType.ANTHROPIC) {
                                    "claude-sonnet-4-5"
                                } else {
                                    "gpt-4o"
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                SettingsTextField(
                    label = stringResource(R.string.settings_name),
                    value = name,
                    onChange = { name = it },
                    placeholder = stringResource(R.string.settings_name_hint)
                )

                Spacer(Modifier.height(12.dp))
                SettingsTextField(
                    label = stringResource(R.string.settings_base_url),
                    value = baseUrl,
                    onChange = { baseUrl = it },
                    placeholder = type.defaultBaseUrl
                )

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = {
                        Text(
                            stringResource(R.string.settings_api_key),
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    placeholder = { Text("sk-…", style = MaterialTheme.typography.bodySmall) },
                    textStyle = MaterialTheme.typography.bodySmall,
                    singleLine = true,
                    visualTransformation = if (showKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        Text(
                            stringResource(
                                if (showKey) R.string.common_hide else R.string.common_show
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clickable { showKey = !showKey }
                                .padding(6.dp)
                        )
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = textFieldColors()
                )

                Spacer(Modifier.height(12.dp))
                SettingsTextField(
                    label = stringResource(R.string.settings_default_model),
                    value = model,
                    onChange = { model = it },
                    placeholder = "gpt-4o / claude-sonnet-4-5"
                )

                Spacer(Modifier.height(12.dp))
                SettingsTextField(
                    label = stringResource(R.string.settings_model_list),
                    value = models,
                    onChange = { models = it },
                    placeholder = "gpt-4o, gpt-4o-mini, o3-mini",
                    singleLine = false,
                    minLines = 2
                )

                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.settings_temperature),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        "%.2f".format(temperature),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Slider(
                    value = temperature,
                    onValueChange = { temperature = it },
                    valueRange = 0f..2f,
                    steps = 19,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    )
                )

                Spacer(Modifier.height(6.dp))
                SettingsTextField(
                    label = stringResource(R.string.settings_max_tokens),
                    value = maxTokens,
                    onChange = { v -> maxTokens = v.filter { it.isDigit() }.take(6) },
                    placeholder = "2048"
                )

                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.settings_enable_config),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            stringResource(R.string.settings_enable_config_desc),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { enabled = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        ProviderEntity(
                            id = initial?.id ?: 0,
                            name = name.trim().ifBlank { type.displayName },
                            type = type.name,
                            baseUrl = baseUrl.trim().ifBlank { type.defaultBaseUrl },
                            apiKey = apiKey.trim(),
                            model = model.trim().ifBlank { "gpt-4o" },
                            models = models.trim(),
                            temperature = temperature,
                            maxTokens = maxTokens.toIntOrNull() ?: 2048,
                            enabled = enabled,
                            createdAt = initial?.createdAt ?: System.currentTimeMillis()
                        )
                    )
                }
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
private fun SettingsTextField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label, style = MaterialTheme.typography.labelSmall) },
        placeholder = { Text(placeholder, style = MaterialTheme.typography.bodySmall) },
        textStyle = MaterialTheme.typography.bodySmall,
        singleLine = singleLine,
        minLines = minLines,
        shape = RoundedCornerShape(10.dp),
        colors = textFieldColors()
    )
}

@Composable
private fun textFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
    focusedBorderColor = MaterialTheme.colorScheme.primary,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    cursorColor = MaterialTheme.colorScheme.primary
)

@Composable
private fun TypeChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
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
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

/** 搜索配置行。 */
@Composable
private fun SearchConfigRow(
    config: net.laohuangmc.aiapi.data.db.SearchConfigEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                MaterialTheme.shapes.medium
            )
            .padding(13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = if (config.provider == "BRAVE") "Brave Search" else "SearXNG",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = config.endpoint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
            )
        }
        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
            Icon(
                AppIcons.Edit,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(
                AppIcons.Delete,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(15.dp)
            )
        }
    }
}
