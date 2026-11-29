# AIAPI · AI 多厂商接入工作台

**简体中文** | [English](README_EN.md)

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white)](#)
[![minSdk](https://img.shields.io/badge/minSdk-24-blue)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.20-7F52FF?logo=kotlin&logoColor=white)](#)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](#)
[![Version](https://img.shields.io/badge/version-2.0-success)](#)
[![Android CI](https://github.com/LAOHUANG-T/AIAPI/actions/workflows/android.yml/badge.svg)](https://github.com/LAOHUANG-T/AIAPI/actions/workflows/android.yml)

一款面向专业用户的 **Android AI 多厂商接入工作台**。支持 OpenAI、Anthropic，以及任意 OpenAI 兼容端点（DeepSeek、Moonshot、本地 Ollama 等），提供流式对话、聊天／工作双模式、系统提示词、完整调用记录与可导出的 Markdown 分析报告。

从 2.0 起，工作模式不再只是一段提示词，而是一个能**读写文件、执行命令、联网搜索**的 Agent，配合工作目录授权与三档权限约束，把「AI 帮你动手」落到真机上。

所有数据只保存在设备本地，不带云端同步，不经过任何中间代理。

---

## 目录

- [功能特性](#功能特性)
  - [工作模式 Agent（v2.0）](#0-工作模式v20-重构)
- [性能](#性能)
- [技术架构](#技术架构)
- [快速开始](#快速开始)
- [使用流程](#使用流程)
- [数据与隐私](#数据与隐私)
- [已知限制与路线图](#已知限制与路线图)
- [参与贡献](#参与贡献)
- [许可证](#许可证)

---

## 功能特性

### 0. 工作模式（v2.0 重构）

工作模式已从「一段提示词」重构为真正能读写文件、执行命令的 **Agent**：

| 能力 | 实现方式 | 依赖 |
|---|---|---|
| 文件读写 / 建目录 / 删除 | SAF（Storage Access Framework）选真实目录 | 无需额外权限 |
| 执行 shell 命令 | Root（`su`） | 需 Root |
| 联网搜索 / 网页抓取 | Brave Search / SearXNG + Jsoup | 需自备 API Key |

#### 三档权限（用户选择，硬约束生效）

| 档位 | 读文件 | 写文件 | 执行命令 |
|---|---|---|---|
| **严格限制** | ✅ 限工作目录 | ❌ 拒绝 | ❌ 拒绝 |
| **工作区修改** | ✅ 限工作目录 | ✅ 限工作目录 | ⚠️ 需弹窗确认 |
| **完全权限** | ✅ 任意路径 | ✅ 任意路径 | ✅ 自动执行 |

> ⚠️ **完全权限**档位在 UI 常驻琥珀色警示，切换时需勾选「我已了解风险」才能确认。
> AI 可读写工作目录外的任意可达路径并直接执行命令，可能对设备造成不可逆影响。

#### Agent 循环

请求 → 模型返回 tool_calls → 权限判定 →（必要时用户确认）→ 执行 → 结果回传 → 再请求 → … → 最终回答（最多 8 轮）。

每次工具调用以**可折叠卡片**展示在消息下方，展开可看工具名 / 摘要 / 耗时 / 输出。

#### 关于 Shizuku

实测核查 `dev.rikka.shizuku:api:13.1.5` 全部公开 API 后确认：`newProcess` 已移除、`ShizukuShell` 不存在、`SystemServiceHelper` 仅能取 Binder 系统服务。Shizuku 13 唯一能执行代码的途径是自建 AIDL UserService。

**因此本版本 Shizuku 仅作状态展示与授权引导，命令执行只走 Root。** UI 会如实告知用户，不制造错误预期。文件读写完全不依赖 Shizuku。

### 1. 多厂商 API 接入

| 厂商 | 端点 | 说明 |
|---|---|---|
| OpenAI | `https://api.openai.com/v1` · `/chat/completions` | 标准 SSE 流式 |
| Anthropic | `https://api.anthropic.com/v1` · `/messages` | 含 `anthropic-version` 头与独立 `system` 字段 |
| OpenAI 兼容 | 任意第三方端点 | DeepSeek、Moonshot、本地 Ollama 等 |

每个配置可独立设置：名称、Base URL、API Key、默认模型、可选模型列表、temperature、max_tokens、启用状态。可同时保存多套配置，实现「多 AI」共存与在线切换。

### 2. 双交互模式

| 模式 | 行为 |
|---|---|
| **聊天模式** | 自由对话，保留上下文，适合问答与创作 |
| **工作模式** | 任务导向，输出结构化结果（结论 → 依据 → 步骤 → 风险）。附带三档权限级别：只读 / 辅助 / 自动，并自动注入工作模式系统提示词 |

### 3. 系统提示词

- 每个会话可独立设置系统提示词
- 内置 6 套专业模板：通用助手、技术专家、代码审查、任务规划、文档撰写、数据分析
- 工作模式下自动叠加模式指令

### 4. 会话与记录留存

- 会话列表支持置顶、重命名（由首条消息自动生成标题）、删除
- 完整消息历史持久化，含每条回复的 token 用量与耗时
- 抽屉式会话导航，按更新时间排序

### 5. 详细日志与报告

- 每次调用记录：厂商、模型、模式、请求／响应摘要、输入／输出 token、耗时、状态、错误信息
- 总览指标：调用次数、成功率、Token 总量、平均耗时
- **一键生成 Markdown 分析报告**，含 7 个章节：总体概览、按厂商统计、按模型统计、按模式统计、异常明细、调用明细、会话统计
- 报告支持系统分享，可导出到任意应用

### 6. 思考过程可视化（推理模型）

- 自动识别并分离**思维链**与正文
  - OpenAI 兼容：`reasoning_content` / `reasoning` / `thinking`
  - Anthropic：`thinking_delta` 事件
- 思考内容独立存储（`messages.reasoning` 字段），与正文互不污染
- 可折叠卡片：流式时自动展开，完成后默认折叠，点击标题栏切换
- 思考区采用等宽字体 + 低饱和背景，视觉上与正文明确区分

### 7. 自适应布局（含横屏）

- **竖屏 / 窄屏**：底部导航栏
- **横屏 / 宽屏（≥ 600dp）**：自动切换为左侧 108dp 侧边导航栏，释放纵向空间
- 消息气泡宽度按窗口宽度动态计算，宽屏下限制为阅读友好宽度
- 内容边距在横屏时自动收紧
- 旋转屏幕不重建 Activity（`configChanges`），会话与输入状态完整保留

### 8. 界面与渲染

- Material 3 + 深色石墨主题（`#0B0E14` 底色 + 青蓝主色 + 琥珀强调）
- 自研轻量 Markdown 渲染器：标题、有序／无序列表、代码块（带语言标签与横向滚动）、行内代码、粗体、斜体、引用、分隔线
- 流式输出实时渲染 + 打字指示器
- 消息长按菜单（复制 / 删除）、失败自动重试条
- 会话可导出为 Markdown

### 9. 多语言（1.2 新增）

- 完整中英双语：`res/values/`（简体中文）+ `res/values-en/`（English）
- 应用内语言切换：配置页 →「显示语言」→ 跟随系统 / 简体中文 / English
- 切换立即生效，无需重启，选择持久化到本地
- 实现方式：[LanguageManager.kt](app/src/main/java/net/laohuangmc/aiapi/i18n/LanguageManager.kt) 通过 `attachBaseContext` 应用 Configuration，并在 Compose 层用 `CompositionLocalProvider` 覆盖 `LocalContext` / `LocalConfiguration`，使 `stringResource()` 实时刷新

> 内置系统提示词模板（[DefaultTemplates.kt](app/src/main/java/net/laohuangmc/aiapi/data/db/DefaultTemplates.kt)）与发给模型的工作模式指令保持中文，因为它们是影响模型输出质量的提示词内容，与界面语言无关。

---

## 性能

在 MT6765 / Android 9（低端设备）上的实测结果：

| 指标 | 优化前 | 优化后 | 提升 |
|---|---|---|---|
| 冷启动 | 10.3 s | **0.65 s** | 16× |
| 首帧绘制 | 3204 ms | **~300 ms** | 10× |
| 静止状态丢帧 | 147 帧 | **0 帧** | — |
| 交互 Janky 率 | — | **0.00%** | — |
| 中位帧耗时 | — | **13 ms** | 远超 30 fps 要求 |

主要手段：

1. **debug 包关闭 `debuggable`** —— 让 ART 做 AOT 预编译（否则强制 `DEBUG_ALWAYS_JIT` 纯解释执行，慢 2~3 倍）
2. **移除 `material-icons-extended`** —— 该库含约 1 万个图标，改为自建 28 个图标的 [AppIcons.kt](app/src/main/java/net/laohuangmc/aiapi/ui/icons/AppIcons.kt)
3. **移除 EmojiCompat 自动初始化** —— 它在主线程加载 emoji 字体表，实测阻塞约 3 秒
4. **流式输出节流** —— 60 ms 一次 emit，避免每个 token 都触发 Markdown 重组
5. **Markdown 解析缓存** —— `AnnotatedString` 按「文本 + 配色」缓存，避免重复构建
6. **列表稳定性** —— 流式期间不再每帧重建可见列表（原先 `messages.dropLast(1)` 会导致 LazyColumn 全量重组）
7. **滚动优化** —— 用 `scrollToItem` 替代 `animateScrollToItem`，且不再监听每帧变化的流式文本
8. **移除 Tab 切换动画** —— `AnimatedContent` 切换时会同时组合新旧两页（2 倍开销）
9. **启动屏主题** —— 纯色窗口背景，消除冷启动白屏
10. **延迟加载** —— 日志与模板等非首屏数据不参与启动查询

> ⚠️ debug 包已关闭 `debuggable`，因此**无法打断点调试**。需要断点调试时，把 [app/build.gradle.kts](app/build.gradle.kts) 中 debug 块的 `isDebuggable` 临时改为 `true`。

---

## 技术架构

```
app/src/main/java/net/laohuangmc/aiapi/
├── AiApiApp.kt                 应用级依赖容器
├── MainActivity.kt             入口（edge-to-edge）
├── agent/                      Agent 运行时（v2.0）
│   ├── AgentLoop.kt            请求 → tool_calls → 执行 → 回传 → 再请求（最多 8 轮）
│   ├── ToolRegistry.kt         工具注册表与 JSON schema
│   ├── ToolExecutor.kt         权限判定 + 执行分发
│   ├── ToolModels.kt           工具调用 / 结果模型
│   ├── OpenAiToolProtocol.kt   OpenAI function calling 协议
│   ├── AnthropicToolProtocol.kt Anthropic tool_use 协议
│   └── tools/                  FileTools / CommandTools / SearchTools
├── attachment/
│   ├── AllowedTypes.kt         允许的扩展名与 MIME 过滤
│   └── AttachmentProcessor.kt  文本 / docx / pptx / 图片解析
├── capability/
│   ├── CapabilityManager.kt    Root / Shizuku 能力探测与命令路由
│   ├── RootShell.kt            su 命令执行（带超时与输出上限）
│   ├── ShizukuShell.kt         Shizuku 状态与授权（不承担命令执行）
│   └── ShellResult.kt
├── workspace/
│   ├── WorkspaceManager.kt     SAF 工作目录授权与路径校验
│   ├── WorkspaceFile.kt
│   └── PermissionLevel.kt      三档权限定义
├── search/
│   └── SearchService.kt        Brave / SearXNG 搜索 + 网页正文提取
├── data/
│   ├── ChatRepository.kt       业务协调：上下文组装、流式落库、日志写入
│   ├── ReportGenerator.kt      Markdown 报告生成
│   ├── model/                  枚举：ProviderType / ChatMode / WorkModeLevel
│   └── db/
│       ├── Entities.kt         数据模型
│       ├── AppDatabase.kt      SQLiteOpenHelper 持久层（Flow 驱动刷新）
│       └── DefaultTemplates.kt 内置提示词模板
├── i18n/
│   └── LanguageManager.kt      应用内语言切换
├── network/
│   ├── AiModels.kt             AiRequest / StreamEvent / AiApiException
│   ├── AiClient.kt             OkHttp + SSE，OpenAI / Anthropic 请求构建
│   ├── StreamParsers.kt        双厂商 SSE 事件解析器（含 tool_calls）
│   └── JsonUtils.kt            kotlinx.serialization 辅助扩展
└── ui/
    ├── AppRoot.kt              底部三 Tab 导航
    ├── theme/                  Color / Theme / Type（深色专业主题）
    ├── components/             通用组件 + MarkdownText / ToolCallCard 等
    ├── viewmodel/MainViewModel.kt   StateFlow 状态管理
    └── screens/                ChatScreen / LogsScreen / SettingsScreen + 对话框
```

### 技术选型

| 领域 | 方案 | 原因 |
|---|---|---|
| UI | Jetpack Compose + Material 3 | 声明式、现代、主题可控 |
| 状态 | ViewModel + StateFlow | 生命周期安全、单向数据流 |
| 持久化 | **手写 SQLiteOpenHelper** | 项目使用 AGP 9.5.2，其内置 Kotlin 支持与 KSP 不兼容，Room 注解处理器无法工作；手写 SQLite 零插件依赖、构建稳定。通过内部 `revision` 计数器驱动 Flow 刷新，保留声明式响应式体验 |
| 网络 | OkHttp + okhttp-sse | 完全掌控流式解析、取消、超时与错误处理，比官方 SDK 更轻量可控 |
| 序列化 | kotlinx.serialization | 编译期生成、无反射 |
| 文件访问 | SAF + DocumentFile | 用户选中的目录即权限边界，不申请 `MANAGE_EXTERNAL_STORAGE` |
| 命令执行 | `su`（Root） | Shizuku 13 已无公开 shell API，命令执行只走 Root，避免给出错误预期 |
| 网页解析 | Jsoup | 抓取正文、剥离导航噪音，供搜索与 URL 工具共用 |

---

## 快速开始

### 环境要求

| 项目 | 版本 |
|---|---|
| JDK | 25（由 Gradle daemon toolchain 指定） |
| Android SDK Platform | API 37 |
| Build-Tools | 36.0.0 |
| Gradle | 9.6.0（wrapper 已内置） |
| AGP | 9.5.2 |
| Kotlin | 2.2.20 |

### 构建

```bash
# 克隆
git clone https://github.com/LAOHUANG-T/AIAPI.git
cd AIAPI

# 调试构建
./gradlew :app:assembleDebug

# 安装到已连接设备
./gradlew :app:installDebug
```

产物路径：`app/build/outputs/apk/debug/app-debug.apk`

Windows 下若 `gradlew` 无法直接执行，改用 `.\gradlew.bat`。

> **注意**：本项目启用了 Gradle 配置缓存。若遇到配置缓存相关问题，可追加 `--no-configuration-cache`。

### 签名配置（可选）

release 构建的签名凭据从项目根目录的 `keystore.properties` 读取，该文件**不入库**：

```properties
storeFile=keystore/your-release.jks
storePassword=******
keyAlias=******
keyPassword=******
```

缺少该文件时，release 构建仍会成功，但产出**未签名** APK（便于 CI 与本地验证）。Google Play 上传用的 App Bundle 需要自行配置签名后再构建 `bundleRelease`。

---

## 使用流程

1. 打开应用 → 底部「配置」Tab
2. 点击右上角 `+` 添加配置：选择厂商 → 填入 API Key → 确认 Base URL 与模型
3. 回到「对话」Tab → 点击 `+` 新建会话：选择配置、交互模式、（工作模式下的）权限级别、系统提示词
4. 开始对话，回复流式呈现
5. `☰` 打开会话列表，切换／管理会话
6. 「日志」Tab 查看统计与调用明细，点击报告图标生成并分享 Markdown 报告

### 使用工作模式（Agent）前的准备

1. **能力与权限**：配置页查看 Root / Shizuku 状态 —— 命令执行只走 Root，未 Root 时该能力不可用
2. **工作目录**：配置页选择 AI 可访问的目录，范围即 SAF 授权范围，未授权时会提示重新选择
3. **联网搜索**（可选）：填入 Brave Search 或 SearXNG 的端点与 API Key
4. **新建会话**：选择权限档位；「完全权限」需勾选风险确认后才能启用

---

## 数据与隐私

所有数据存储于设备本地 SQLite 数据库（`aiapi.db`）：

- API Key（模型与搜索）均明文存储于应用私有目录（其他应用无法读取）
- 会话、消息、日志不含任何云端同步
- 请求直连所选厂商端点，无中间代理
- `usesCleartextTraffic` 已开启，以便连接自建的 `http://` 本地 Ollama 等端点；若只用 HTTPS 端点，可在 [AndroidManifest.xml](app/src/main/AndroidManifest.xml) 中关闭

**Agent 相关的边界**

- 文件读写严格限定在用户通过 SAF 选定的工作目录内（「完全权限」档位除外，该档位由用户显式启用）
- 附件在本地解析；随对话发送时，其正文或图片会作为请求内容发给你选择的模型厂商
- 命令通过本机 `su` 执行，不经过任何网络中继；Root 授权由系统 `su` 管理
- 联网搜索会把查询词发送给所配置的 Brave / SearXNG 服务

---

## 已知限制与路线图

**当前限制**

- API Key（模型与搜索）为本地明文存储，未使用 Android Keystore / `EncryptedSharedPreferences`
- 上下文窗口固定截取最近 30 条消息
- **命令执行只支持 Root**；Shizuku 仅用于状态展示与授权引导（Shizuku 13 无公开 shell API）
- Agent 循环最多 8 轮，达到上限后停止并返回当前结果
- 附件上限 10MB；旧版 `.doc` / `.ppt`（OLE2 二进制）不支持，请另存为 `.docx` / `.pptx`
- 工作目录基于 SAF 授权，目录被移动或授权失效后需重新选择
- 尚无自动化测试

**路线图**

- [ ] API Key 加密存储（Android Keystore）
- [ ] 可配置的上下文窗口与 token 预算
- [ ] 通过 Shizuku UserService（AIDL）实现免 Root 命令执行
- [ ] 旧版 Office 格式（`.doc` / `.ppt`）解析
- [ ] 单元测试与 CI lint 门禁
- [ ] 会话全文搜索

---

## 参与贡献

欢迎 Issue 与 Pull Request。提交前请先阅读 [CONTRIBUTING.md](CONTRIBUTING.md)。

- 报告 Bug：[新建 Issue](https://github.com/LAOHUANG-T/AIAPI/issues/new/choose)
- 安全问题：请勿公开提交，参见 [SECURITY.md](SECURITY.md)

---

## 许可证

本项目基于 [MIT License](LICENSE) 开源，Copyright (c) 2026 laohuangmc。

---

## 免责声明

本项目仅为第三方 AI API 的客户端，与 OpenAI、Anthropic 等厂商无任何关联，也未获其背书。使用本项目接入各家服务时，需自行遵守对应厂商的服务条款与计费规则。API Key 的保管与由此产生的费用由使用者自行负责。
