package net.laohuangmc.aiapi.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import net.laohuangmc.aiapi.R
import net.laohuangmc.aiapi.data.db.MessageEntity
import net.laohuangmc.aiapi.data.db.ProviderEntity
import net.laohuangmc.aiapi.data.db.SessionEntity
import net.laohuangmc.aiapi.data.model.ChatMode
import net.laohuangmc.aiapi.ui.components.Badge
import net.laohuangmc.aiapi.ui.components.EmptyState
import net.laohuangmc.aiapi.ui.components.HairLine
import net.laohuangmc.aiapi.ui.components.MarkdownText
import net.laohuangmc.aiapi.ui.components.ReasoningBlock
import net.laohuangmc.aiapi.ui.components.ToolCallCard
import net.laohuangmc.aiapi.ui.components.ToolRunningBar
import net.laohuangmc.aiapi.ui.components.WorkspaceStatusBar
import net.laohuangmc.aiapi.ui.icons.AppIcons
import net.laohuangmc.aiapi.ui.theme.windowLayout
import net.laohuangmc.aiapi.ui.viewmodel.MainViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ChatScreen(vm: MainViewModel) {
    val sessions by vm.sessions.collectAsState()
    val providers by vm.providers.collectAsState()
    val currentSession by vm.currentSession.collectAsState()
    val messages by vm.currentMessages.collectAsState()
    val streamingText by vm.streamingText.collectAsState()
    val streamingReasoning by vm.streamingReasoning.collectAsState()
    val activeToolStatus by vm.activeToolStatus.collectAsState()
    val isStreaming by vm.isStreaming.collectAsState()

    var drawerOpen by remember { mutableStateOf(false) }
    var showNewSession by remember { mutableStateOf(false) }
    var showSessionMenu by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    // 附件
    val attachmentProcessor = remember {
        (context.applicationContext as net.laohuangmc.aiapi.AiApiApp).attachmentProcessor
    }
    var attachments by remember {
        mutableStateOf<List<net.laohuangmc.aiapi.attachment.ProcessedAttachment>>(emptyList())
    }
    val pickerLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val processed = attachmentProcessor.process(uri)
                attachments = attachments + processed
                if (!processed.isSuccess) {
                    vm.showNotice("${processed.name}: ${processed.error}")
                }
            }
        }
    }

    ModalNavigationDrawer(
        drawerState = androidx.compose.material3.rememberDrawerState(
            initialValue = androidx.compose.material3.DrawerValue.Closed
        ).also { state ->
            LaunchedEffect(drawerOpen) {
                if (drawerOpen) state.open() else state.close()
            }
            LaunchedEffect(state.isClosed) {
                if (state.isClosed) drawerOpen = false
            }
        },
        gesturesEnabled = true,
        drawerContent = {
            ModalDrawerSheet(
                modifier = Modifier.width(windowLayout().drawerWidth),
                drawerContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                drawerShape = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
            ) {
                SessionDrawer(
                    sessions = sessions,
                    currentId = currentSession?.id,
                    onSelect = {
                        vm.selectSession(it)
                        drawerOpen = false
                    },
                    onNew = {
                        drawerOpen = false
                        showNewSession = true
                    },
                    onDelete = vm::deleteSession,
                    onPin = vm::togglePin,
                    windowInsets = WindowInsets.statusBars
                )
            }
        }
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            ChatTopBar(
                session = currentSession,
                onMenu = { drawerOpen = true },
                onNew = { showNewSession = true },
                onSettings = { showSessionMenu = true },
                onExport = {
                    currentSession?.let { s ->
                        scope.launch {
                            val md = vm.exportSessionMarkdown(s.id)
                            if (md != null) {
                                val intent = android.content.Intent(
                                    android.content.Intent.ACTION_SEND
                                ).apply {
                                    type = "text/plain"
                                    putExtra(android.content.Intent.EXTRA_SUBJECT, s.title)
                                    putExtra(android.content.Intent.EXTRA_TEXT, md)
                                }
                                context.startActivity(
                                    android.content.Intent.createChooser(
                                        intent,
                                        context.getString(R.string.chat_export_session)
                                    )
                                )
                            }
                        }
                    }
                }
            )

            if (currentSession == null) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    EmptyState(
                        icon = AppIcons.ChatBubbleOutline,
                        title = stringResource(R.string.chat_empty_title),
                        description = if (providers.isEmpty()) {
                            stringResource(R.string.chat_empty_no_provider)
                        } else {
                            stringResource(R.string.chat_empty_no_session)
                        },
                        action = {
                            androidx.compose.material3.Button(
                                onClick = { showNewSession = true },
                                enabled = providers.isNotEmpty()
                            ) {
                                Icon(AppIcons.Add, null, Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.chat_new_session))
                            }
                        }
                    )
                }
            } else {
                // 工作模式状态条：工作目录 + 权限档位
                if (currentSession?.mode == ChatMode.WORK.name) {
                    val ctx = androidx.compose.ui.platform.LocalContext.current
                    val wsm = remember {
                        (ctx.applicationContext as net.laohuangmc.aiapi.AiApiApp)
                            .workspaceManager
                    }
                    WorkspaceStatusBar(
                        workspaceName = remember(currentSession?.workspaceUri) {
                            wsm.displayName(currentSession?.workspaceUri)
                        },
                        permissionLevel = net.laohuangmc.aiapi.workspace.PermissionLevel.fromName(
                            currentSession?.permissionLevel ?: "STRICT"
                        ),
                        searchEnabled = currentSession?.searchEnabled == true
                    )
                }

                MessageList(
                    messages = messages,
                    streamingText = streamingText,
                    streamingReasoning = streamingReasoning,
                    isStreaming = isStreaming,
                    activeToolStatus = activeToolStatus,
                    modifier = Modifier.weight(1f)
                )

                val lastFailed = !isStreaming && messages.lastOrNull()?.let {
                    it.role == "assistant" && it.error
                } == true
                if (lastFailed) {
                    RetryBar(onRetry = vm::retryLast)
                }

                Composer(
                    enabled = !isStreaming,
                    isStreaming = isStreaming,
                    attachments = attachments,
                    onSend = { text ->
                        // 把附件内容拼入本次输入
                        val attachedBlock = attachments
                            .filter { it.isSuccess }
                            .joinToString("\n\n") { it.toContextBlock() }
                        val payload = if (attachedBlock.isBlank()) {
                            text
                        } else {
                            "$attachedBlock\n\n$text"
                        }
                        vm.send(payload)
                        attachments = emptyList()
                    },
                    onStop = vm::stopStreaming,
                    onPickAttachment = {
                        pickerLauncher.launch(net.laohuangmc.aiapi.attachment.AllowedTypes.MIME_FILTERS)
                    },
                    onRemoveAttachment = { index ->
                        attachments = attachments.filterIndexed { i, _ -> i != index }
                    }
                )
            }
        }
    }

    if (showNewSession) {
        // 打开新建会话时才初始化内置模板，避免拖慢启动
        LaunchedEffect(Unit) { vm.ensureTemplatesSeeded() }
        NewSessionDialog(
            providers = providers,
            onDismiss = { showNewSession = false },
            onCreate = { provider, mode, prompt, level, workspaceUri, searchEnabled ->
                vm.createSession(
                    provider = provider,
                    mode = mode,
                    systemPrompt = prompt,
                    permissionLevel = level,
                    workspaceUri = workspaceUri,
                    searchEnabled = searchEnabled
                )
                showNewSession = false
            }
        )
    }

    if (showSessionMenu && currentSession != null) {
        SessionSettingsSheet(
            session = currentSession!!,
            providers = providers,
            onDismiss = { showSessionMenu = false },
            onSave = { prompt, mode, level, providerId, model ->
                vm.updateSessionSettings(
                    session = currentSession!!,
                    systemPrompt = prompt,
                    mode = mode,
                    permissionLevel = level,
                    providerId = providerId,
                    model = model
                )
                showSessionMenu = false
            }
        )
    }
}

// ---------------------------------------------------------------- 重试条

@Composable
private fun RetryBar(onRetry: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            AppIcons.Refresh,
            null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = stringResource(R.string.chat_retry_hint),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Surface(
            onClick = onRetry,
            shape = RoundedCornerShape(7.dp),
            color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f)
        ) {
            Text(
                text = stringResource(R.string.common_retry),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.error,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}

// ---------------------------------------------------------------- 顶栏

@Composable
private fun ChatTopBar(
    session: SessionEntity?,
    onMenu: () -> Unit,
    onNew: () -> Unit,
    onSettings: () -> Unit,
    onExport: () -> Unit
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
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onMenu) {
                Icon(
                    AppIcons.Menu,
                    contentDescription = stringResource(R.string.chat_session_list),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = session?.title ?: stringResource(R.string.chat_title_default),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (session != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val isWork = session.mode == ChatMode.WORK.name
                        Badge(
                            text = stringResource(
                                if (isWork) R.string.mode_work else R.string.mode_chat
                            ),
                            color = if (isWork) {
                                MaterialTheme.colorScheme.tertiary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            filled = true
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = session.model,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            IconButton(onClick = onExport, enabled = session != null) {
                Icon(
                    AppIcons.IosShare,
                    contentDescription = stringResource(R.string.chat_export_session),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onSettings, enabled = session != null) {
                Icon(
                    AppIcons.Settings,
                    contentDescription = stringResource(R.string.chat_session_settings),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onNew) {
                Icon(
                    AppIcons.Add,
                    contentDescription = stringResource(R.string.chat_new_session),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        HairLine()
    }
}

// ---------------------------------------------------------------- 消息列表

@Composable
private fun MessageList(
    messages: List<MessageEntity>,
    streamingText: String,
    streamingReasoning: String,
    isStreaming: Boolean,
    activeToolStatus: String? = null,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    // 关键性能优化：
    // 1) 只在“消息条数”变化时滚动，而不再监听 streamingText（它每帧都变，
    //    会让滚动动画持续重启，吃掉大量帧）。
    // 2) 用 scrollToItem（瞬时）而不是 animateScrollToItem（逐帧动画）。
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.scrollToItem(messages.lastIndex)
        }
    }

    // 流式开始时滚到底部，让用户看到生成内容；用 deriveStateOf 避免额外重组。
    val hasStreaming = isStreaming &&
        (streamingText.isNotEmpty() || streamingReasoning.isNotEmpty())

    LaunchedEffect(hasStreaming) {
        if (hasStreaming && messages.isNotEmpty()) {
            listState.scrollToItem(messages.lastIndex)
        }
    }

    // 关键性能优化：只在“已落库的消息列表”真正变化时才重新计算可见列表。
    // 原先每帧都执行 messages.dropLast(1)，会生成新 List 导致 LazyColumn 认为所有
    // item 都变了，在低端设备上引起全量重组。
    val pinnedVisible = remember(messages, hasStreaming) {
        if (hasStreaming && messages.isNotEmpty()) messages.subList(0, messages.size - 1)
        else messages
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = windowLayout().contentPadding,
            end = windowLayout().contentPadding,
            top = 12.dp,
            bottom = 14.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(pinnedVisible, key = { it.id }) { msg ->
            MessageBubble(msg)
        }
        if (hasStreaming) {
            item(key = "streaming") {
                StreamingBubble(
                    text = streamingText,
                    reasoning = streamingReasoning
                )
            }
        } else if (isStreaming) {
            item(key = "thinking") {
                ThinkingIndicator()
            }
        }
        // 工具执行实时提示
        if (isStreaming && activeToolStatus != null) {
            item(key = "tool_running") {
                ToolRunningBar(status = activeToolStatus)
            }
        }
    }
}

@Composable
private fun MessageBubble(message: MessageEntity) {
    val isUser = message.role == "user"
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }

    val bubbleShape = RoundedCornerShape(
        topStart = 14.dp,
        topEnd = 14.dp,
        bottomStart = if (isUser) 14.dp else 4.dp,
        bottomEnd = if (isUser) 4.dp else 14.dp
    )

    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        if (!isUser) {
            Avatar(
                icon = AppIcons.AutoAwesome,
                bg = MaterialTheme.colorScheme.primaryContainer,
                fg = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(10.dp))
        }

        Box {
            Column(
                Modifier
                    .widthIn(max = windowLayout().bubbleMaxWidth)
                    .clip(bubbleShape)
                    .background(
                        if (isUser) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer
                    )
                    .border(
                        1.dp,
                        if (isUser) Color.Transparent
                        else MaterialTheme.colorScheme.outlineVariant,
                        bubbleShape
                    )
                    .combinedClickable(
                        onClick = {},
                        onLongClick = { menuOpen = true }
                    )
                    .padding(horizontal = 13.dp, vertical = 10.dp)
            ) {
                if (isUser) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                } else {
                    if (message.reasoning.isNotBlank()) {
                        ReasoningBlock(text = message.reasoning)
                        Spacer(Modifier.height(8.dp))
                    }
                    // 工具调用记录（可折叠）
                    val toolRecords = remember(message.toolCalls) {
                        parseToolRecords(message.toolCalls)
                    }
                    if (toolRecords.isNotEmpty()) {
                        ToolCallCard(records = toolRecords)
                        Spacer(Modifier.height(8.dp))
                    }
                    MarkdownText(
                        text = message.content,
                        baseColor = if (message.error) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }

                if (!isUser && (message.completionTokens > 0 || message.latencyMs > 0)) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = buildString {
                            if (message.latencyMs > 0) append("${message.latencyMs} ms")
                            if (message.promptTokens > 0 || message.completionTokens > 0) {
                                if (isNotEmpty()) append(" · ")
                                append("${message.promptTokens}→${message.completionTokens} tok")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.common_copy)) },
                    leadingIcon = { Icon(AppIcons.ContentCopy, null, Modifier.size(18.dp)) },
                    onClick = {
                        val cm = context.getSystemService(
                            android.content.Context.CLIPBOARD_SERVICE
                        ) as android.content.ClipboardManager
                        cm.setPrimaryClip(
                            android.content.ClipData.newPlainText(
                                context.getString(R.string.clipboard_message_label),
                                message.content
                            )
                        )
                        menuOpen = false
                    }
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(R.string.chat_delete_message),
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    leadingIcon = {
                        Icon(
                            AppIcons.Delete,
                            null,
                            Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = { menuOpen = false }
                )
            }
        }

        if (isUser) {
            Spacer(Modifier.width(10.dp))
            Avatar(
                text = stringResource(R.string.chat_you),
                bg = MaterialTheme.colorScheme.surfaceContainerHighest,
                fg = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StreamingBubble(text: String, reasoning: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Avatar(
            icon = AppIcons.AutoAwesome,
            bg = MaterialTheme.colorScheme.primaryContainer,
            fg = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(10.dp))
        Column(
            Modifier
                .widthIn(max = windowLayout().bubbleMaxWidth)
                .clip(RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.3f),
                    RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp)
                )
                .padding(horizontal = 13.dp, vertical = 10.dp)
        ) {
            if (reasoning.isNotBlank()) {
                ReasoningBlock(text = reasoning, streaming = true)
                Spacer(Modifier.height(8.dp))
            }
            if (text.isNotBlank()) {
                MarkdownText(text = text)
                Spacer(Modifier.height(4.dp))
            }
            Text(
                text = stringResource(R.string.chat_generating),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun ThinkingIndicator() {
    val transition = rememberInfiniteTransition(label = "pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alpha"
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        Avatar(
            icon = AppIcons.AutoAwesome,
            bg = MaterialTheme.colorScheme.primaryContainer,
            fg = MaterialTheme.colorScheme.primary
        )
        Spacer(Modifier.width(10.dp))
        Row(
            Modifier
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(13.dp),
                strokeWidth = 1.6.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = alpha)
            )
            Spacer(Modifier.width(9.dp))
            Text(
                text = stringResource(R.string.chat_thinking),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
            )
        }
    }
}

@Composable
private fun Avatar(
    icon: ImageVector? = null,
    text: String? = null,
    bg: Color,
    fg: Color
) {
    Box(
        Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        if (icon != null) {
            Icon(icon, null, tint = fg, modifier = Modifier.size(16.dp))
        } else {
            Text(text ?: "", style = MaterialTheme.typography.labelMedium, color = fg)
        }
    }
}

// ---------------------------------------------------------------- 输入区

@Composable
private fun Composer(
    enabled: Boolean,
    isStreaming: Boolean,
    attachments: List<net.laohuangmc.aiapi.attachment.ProcessedAttachment> = emptyList(),
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onPickAttachment: () -> Unit = {},
    onRemoveAttachment: (Int) -> Unit = {}
) {
    var input by rememberSaveable { mutableStateOf("") }

    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .windowInsetsPadding(WindowInsets.navigationBars)
            .imePadding()
    ) {
        HairLine()

        // 已选附件预览条
        if (attachments.isNotEmpty()) {
            androidx.compose.foundation.lazy.LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(attachments.size) { index ->
                    val att = attachments[index]
                    Row(
                        modifier = Modifier
                            .background(
                                MaterialTheme.colorScheme.surfaceContainerHigh,
                                RoundedCornerShape(7.dp)
                            )
                            .padding(start = 8.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = att.name,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        IconButton(
                            onClick = { onRemoveAttachment(index) },
                            modifier = Modifier.size(20.dp)
                        ) {
                            Icon(
                                imageVector = AppIcons.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            // 附件按钮
            Surface(
                onClick = onPickAttachment,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = AppIcons.Add,
                        contentDescription = stringResource(R.string.attachment_add),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(Modifier.width(6.dp))
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        stringResource(R.string.chat_input_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                textStyle = MaterialTheme.typography.bodyMedium,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    cursorColor = MaterialTheme.colorScheme.primary
                )
            )
            Spacer(Modifier.width(8.dp))
            if (isStreaming) {
                Surface(
                    onClick = onStop,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            AppIcons.Stop,
                            contentDescription = stringResource(R.string.common_stop),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                val canSend = enabled && input.isNotBlank()
                Surface(
                    onClick = {
                        if (canSend) {
                            onSend(input)
                            input = ""
                        }
                    },
                    shape = CircleShape,
                    color = if (canSend) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHighest
                    },
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            AppIcons.ArrowUpward,
                            contentDescription = stringResource(R.string.common_send),
                            tint = if (canSend) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- 抽屉

@Composable
private fun SessionDrawer(
    sessions: List<SessionEntity>,
    currentId: Long?,
    onSelect: (Long) -> Unit,
    onNew: () -> Unit,
    onDelete: (Long) -> Unit,
    onPin: (SessionEntity) -> Unit,
    windowInsets: WindowInsets
) {
    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(windowInsets)
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(R.string.drawer_sessions),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    stringResource(R.string.drawer_session_count, sessions.size),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onNew) {
                Icon(
                    AppIcons.Add,
                    stringResource(R.string.common_new),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
        HairLine()

        if (sessions.isEmpty()) {
            EmptyState(
                icon = AppIcons.ChatBubbleOutline,
                title = stringResource(R.string.drawer_empty_title),
                description = stringResource(R.string.drawer_empty_desc)
            )
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(sessions, key = { it.id }) { s ->
                    SessionRow(
                        session = s,
                        selected = s.id == currentId,
                        onClick = { onSelect(s.id) },
                        onDelete = { onDelete(s.id) },
                        onPin = { onPin(s) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SessionRow(
    session: SessionEntity,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onPin: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    val df = remember { SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()) }
    val isWork = session.mode == ChatMode.WORK.name

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 3.dp)
            .clip(MaterialTheme.shapes.small)
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                else Color.Transparent
            )
            .clickable { onClick() }
            .padding(start = 12.dp, end = 4.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(
                    if (isWork) MaterialTheme.colorScheme.tertiary
                    else MaterialTheme.colorScheme.primary
                )
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (session.pinned) {
                    Icon(
                        AppIcons.PushPin,
                        null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = session.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = "${session.model} · ${df.format(Date(session.updatedAt))}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box {
            IconButton(onClick = { menu = true }, modifier = Modifier.size(30.dp)) {
                Icon(
                    AppIcons.MoreVert,
                    stringResource(R.string.common_more),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(
                                if (session.pinned) R.string.drawer_unpin else R.string.drawer_pin
                            )
                        )
                    },
                    leadingIcon = { Icon(AppIcons.PushPin, null, Modifier.size(18.dp)) },
                    onClick = {
                        onPin()
                        menu = false
                    }
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.drawer_delete_session)) },
                    leadingIcon = {
                        Icon(
                            AppIcons.Delete,
                            null,
                            Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = {
                        onDelete()
                        menu = false
                    }
                )
            }
        }
    }
}

/**
 * 解析持久化的工具调用 JSON。
 * 解析失败时返回空列表，不影响消息正文的渲染。
 */
private fun parseToolRecords(raw: String): List<net.laohuangmc.aiapi.agent.ToolCallRecord> {
    if (raw.isBlank() || raw == "[]") return emptyList()
    return runCatching {
        net.laohuangmc.aiapi.network.json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(
                net.laohuangmc.aiapi.agent.ToolCallRecord.serializer()
            ),
            raw
        )
    }.getOrDefault(emptyList())
}
