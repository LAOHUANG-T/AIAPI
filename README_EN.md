# AIAPI · Multi-Vendor AI Workbench

[简体中文](README.md) | **English**

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Platform](https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white)](#)
[![minSdk](https://img.shields.io/badge/minSdk-24-blue)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.2.20-7F52FF?logo=kotlin&logoColor=white)](#)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](#)
[![Version](https://img.shields.io/badge/version-2.0-success)](#)
[![Android CI](https://github.com/LAOHUANG-T/AIAPI/actions/workflows/android.yml/badge.svg)](https://github.com/LAOHUANG-T/AIAPI/actions/workflows/android.yml)

An **Android multi-vendor AI workbench** built for professional use. It speaks to OpenAI, Anthropic, and any OpenAI-compatible endpoint (DeepSeek, Moonshot, local Ollama, …), with streaming conversations, chat/work dual modes, system prompts, full call logging, and exportable Markdown analytics reports.

Since 2.0, work mode is no longer just a prompt: it is an **Agent** that can read and write files, run shell commands, and search the web — bounded by a SAF-granted workspace and three explicit permission tiers.

Everything stays on-device: no cloud sync, no intermediate proxy.

---

## Contents

- [Features](#features)
  - [Work mode Agent (v2.0)](#0-work-mode-rebuilt-in-v20)
- [Performance](#performance)
- [Architecture](#architecture)
- [Getting Started](#getting-started)
- [Usage](#usage)
- [Data & Privacy](#data--privacy)
- [Limitations & Roadmap](#limitations--roadmap)
- [Contributing](#contributing)
- [License](#license)

---

## Features

### 0. Work mode (rebuilt in v2.0)

Work mode is no longer "a long prompt" — it is an **Agent** that can actually read and write files, run commands, and search the web:

| Capability | How | Requirement |
|---|---|---|
| Read / write / create / delete files | SAF (Storage Access Framework) on a real directory | None |
| Run shell commands | Root (`su`) | Root |
| Web search / page fetch | Brave Search / SearXNG + Jsoup | Your own API key |

#### Three permission tiers (user-selected, enforced)

| Tier | Read | Write | Run commands |
|---|---|---|---|
| **Strict** | ✅ workspace only | ❌ denied | ❌ denied |
| **Workspace edit** | ✅ workspace only | ✅ workspace only | ⚠️ confirm each time |
| **Full access** | ✅ any path | ✅ any path | ✅ automatic |

> ⚠️ The **Full access** tier shows a persistent amber warning in the UI, and switching to it requires ticking "I understand the risk".
> The model can then read or write any reachable path and run commands directly, which may be irreversible. Use with care.

#### Agent loop

Request → model returns `tool_calls` → permission check → (user confirmation when required) → execute → send results back → request again → … → final answer (up to 8 rounds).

Every tool call appears under the message as a collapsible card showing tool name, arguments, duration, and output.

#### About Shizuku

After auditing the public API of `dev.rikka.shizuku:api:13.1.5`: `newProcess` is gone, `ShizukuShell` does not exist, and `SystemServiceHelper` only exposes Binder system services. The only way to execute code under Shizuku 13 is a custom AIDL UserService via `bindUserService()`.

**So in this version Shizuku is status display and permission guidance only; command execution goes through Root exclusively.** The UI says so plainly instead of implying otherwise. File access never depends on Shizuku.

### 1. Multi-vendor API integration

| Vendor | Endpoint | Notes |
|---|---|---|
| OpenAI | `https://api.openai.com/v1` · `/chat/completions` | Standard SSE streaming |
| Anthropic | `https://api.anthropic.com/v1` · `/messages` | Sends `anthropic-version` and a dedicated `system` field |
| OpenAI-compatible | Any third-party endpoint | DeepSeek, Moonshot, local Ollama, … |

Each profile stores name, base URL, API key, default model, selectable model list, temperature, max tokens, and enabled state. Multiple profiles can coexist and be switched on the fly.

### 2. Dual interaction modes

| Mode | Behavior |
|---|---|
| **Chat** | Free-form conversation with context retention; good for Q&A and drafting |
| **Work** | Task-oriented, structured output (Conclusion → Evidence → Steps → Risks), with three permission levels: read-only / assist / automatic, plus an injected work-mode system prompt |

### 3. System prompts

- Per-session system prompt
- Six built-in templates: general assistant, technical expert, code review, task planning, documentation, data analysis
- Work mode layers its own instructions on top

### 4. Sessions and history

- Pin, rename (auto-titled from the first message), and delete sessions
- Full message history persisted, including per-reply token usage and latency
- Drawer-style navigation sorted by last update

### 5. Logs and reports

- Per-call record: vendor, model, mode, request/response summaries, input/output tokens, duration, status, error
- Overview metrics: call count, success rate, total tokens, average latency
- **One-tap Markdown analysis report** with seven sections: overview, by vendor, by model, by mode, errors, call details, session stats
- Reports can be shared to any app via the system share sheet

### 6. Reasoning visualization

- Automatically separates **chain-of-thought** from the answer
  - OpenAI-compatible: `reasoning_content` / `reasoning` / `thinking`
  - Anthropic: `thinking_delta` events
- Reasoning is stored separately (`messages.reasoning`) and never mixed into the message body
- Collapsible card: expands while streaming, collapses when done, toggled from the header
- Monospace type on a low-saturation background keeps it visually distinct

### 7. Adaptive layout

- **Portrait / narrow**: bottom navigation bar
- **Landscape / wide (≥ 600dp)**: a custom 108dp side rail that frees vertical space
- Bubble width follows the window and is capped for comfortable line length on wide screens
- Content margins tighten in landscape
- Rotation does not recreate the Activity (`configChanges`); session and draft input survive

### 8. UI and rendering

- Material 3 with a dark graphite theme (`#0B0E14` base, cyan-blue primary, amber accent)
- Custom lightweight Markdown renderer: headings, ordered/unordered lists, fenced code blocks with language labels and horizontal scroll, inline code, bold, italic, quotes, dividers
- Live streaming render with a typing indicator
- Long-press message menu (copy / delete), automatic retry bar on failure
- Export a session as Markdown

### 9. Bilingual UI (new in 1.2)

- Full Chinese and English resources: `res/values/` and `res/values-en/`
- In-app language switch: Settings → Display language → Follow system / 简体中文 / English
- Applies immediately without a restart, and the choice is persisted
- Implemented in [LanguageManager.kt](app/src/main/java/net/laohuangmc/aiapi/i18n/LanguageManager.kt) via `attachBaseContext` plus a Compose-level `CompositionLocalProvider` override of `LocalContext` / `LocalConfiguration`, so `stringResource()` refreshes live

> Built-in prompt templates ([DefaultTemplates.kt](app/src/main/java/net/laohuangmc/aiapi/data/db/DefaultTemplates.kt)) and work-mode instructions stay in Chinese: they shape model output quality and are independent of the UI language.

---

## Performance

Measured on an MT6765 / Android 9 low-end device:

| Metric | Before | After | Improvement |
|---|---|---|---|
| Cold start | 10.3 s | **0.65 s** | 16× |
| First frame | 3204 ms | **~300 ms** | 10× |
| Idle dropped frames | 147 | **0** | — |
| Interactive jank rate | — | **0.00%** | — |
| Median frame time | — | **13 ms** | Well beyond 30 fps |

Main levers:

1. **`debuggable` disabled for debug builds** — lets ART AOT-compile instead of falling back to `DEBUG_ALWAYS_JIT` interpretation (2–3× slower)
2. **Dropped `material-icons-extended`** — ~10,000 icons replaced by 28 hand-built ones in [AppIcons.kt](app/src/main/java/net/laohuangmc/aiapi/ui/icons/AppIcons.kt)
3. **No EmojiCompat auto-init** — it loaded emoji font tables on the main thread, blocking ~3 s
4. **Streaming throttle** — emit at most every 60 ms instead of per token
5. **Markdown parse cache** — `AnnotatedString` cached by text + color scheme
6. **List stability** — the visible list is no longer rebuilt every frame while streaming
7. **Scroll tuning** — `scrollToItem` instead of `animateScrollToItem`, and no per-frame listener on streaming text
8. **No tab transition animation** — `AnimatedContent` composes both pages during the switch (2× cost)
9. **Splash theme** — solid window background removes the cold-start white flash
10. **Deferred loading** — logs and templates stay out of the startup query path

> ⚠️ Because `debuggable` is off in debug builds, **breakpoint debugging does not work**. Set `isDebuggable` to `true` in the debug block of [app/build.gradle.kts](app/build.gradle.kts) temporarily when you need it.

---

## Architecture

```
app/src/main/java/net/laohuangmc/aiapi/
├── AiApiApp.kt                 App-level dependency container
├── MainActivity.kt             Entry point (edge-to-edge)
├── agent/                      Agent runtime (v2.0)
│   ├── AgentLoop.kt            request → tool_calls → execute → feed back → repeat (max 8 rounds)
│   ├── ToolRegistry.kt         Tool registry and JSON schemas
│   ├── ToolExecutor.kt         Permission check + dispatch
│   ├── ToolModels.kt           Tool call / result models
│   ├── OpenAiToolProtocol.kt   OpenAI function-calling protocol
│   ├── AnthropicToolProtocol.kt Anthropic tool_use protocol
│   └── tools/                  FileTools / CommandTools / SearchTools
├── attachment/
│   ├── AllowedTypes.kt         Allowed extensions and MIME filters
│   └── AttachmentProcessor.kt  Text / docx / pptx / image parsing
├── capability/
│   ├── CapabilityManager.kt    Root / Shizuku detection and command routing
│   ├── RootShell.kt            su execution with timeout and output cap
│   ├── ShizukuShell.kt         Shizuku status and permission (no command execution)
│   └── ShellResult.kt
├── workspace/
│   ├── WorkspaceManager.kt     SAF workspace grant and path validation
│   ├── WorkspaceFile.kt
│   └── PermissionLevel.kt      The three permission tiers
├── search/
│   └── SearchService.kt        Brave / SearXNG search + article extraction
├── data/
│   ├── ChatRepository.kt       Context assembly, streaming persistence, log writing
│   ├── ReportGenerator.kt      Markdown report generation
│   ├── model/                  Enums: ProviderType / ChatMode / WorkModeLevel
│   └── db/
│       ├── Entities.kt         Data models
│       ├── AppDatabase.kt      SQLiteOpenHelper layer (Flow-driven refresh)
│       └── DefaultTemplates.kt Built-in prompt templates
├── i18n/
│   └── LanguageManager.kt      In-app language switching
├── network/
│   ├── AiModels.kt             AiRequest / StreamEvent / AiApiException
│   ├── AiClient.kt             OkHttp + SSE, request building for both vendors
│   ├── StreamParsers.kt        Per-vendor SSE event parsers (incl. tool_calls)
│   └── JsonUtils.kt            kotlinx.serialization helpers
└── ui/
    ├── AppRoot.kt              Three-tab shell
    ├── theme/                  Color / Theme / Type
    ├── components/             Shared components + MarkdownText / ToolCallCard
    ├── viewmodel/MainViewModel.kt   StateFlow state management
    └── screens/                ChatScreen / LogsScreen / SettingsScreen + dialogs
```

### Stack rationale

| Area | Choice | Why |
|---|---|---|
| UI | Jetpack Compose + Material 3 | Declarative, modern, fully themeable |
| State | ViewModel + StateFlow | Lifecycle-safe unidirectional data flow |
| Persistence | **Hand-written SQLiteOpenHelper** | AGP 9.5.2's bundled Kotlin support does not work with KSP, so Room's annotation processor cannot run. Hand-written SQLite has zero plugin dependencies and builds reliably; an internal `revision` counter drives Flow refresh to keep the declarative feel |
| Networking | OkHttp + okhttp-sse | Full control over streaming parse, cancellation, timeouts, and errors; lighter than the official SDKs |
| Serialization | kotlinx.serialization | Compile-time codegen, no reflection |
| File access | SAF + DocumentFile | The directory you pick is the permission boundary; no `MANAGE_EXTERNAL_STORAGE` |
| Command execution | `su` (Root) | Shizuku 13 exposes no public shell API, so commands go through Root only rather than promising something that cannot work |
| HTML parsing | Jsoup | Extracts article text and strips navigation noise for search and URL tools |

---

## Getting Started

### Requirements

| Item | Version |
|---|---|
| JDK | 25 (pinned by the Gradle daemon toolchain) |
| Android SDK Platform | API 37 |
| Build-Tools | 36.0.0 |
| Gradle | 9.6.0 (wrapper included) |
| AGP | 9.5.2 |
| Kotlin | 2.2.20 |

### Build

```bash
git clone https://github.com/LAOHUANG-T/AIAPI.git
cd AIAPI

# Debug build
./gradlew :app:assembleDebug

# Install to a connected device
./gradlew :app:installDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

On Windows, use `.\gradlew.bat` if `gradlew` is not directly executable.

> **Note**: Gradle configuration caching is enabled. Add `--no-configuration-cache` if you hit cache-related issues.

### Signing (optional)

Release signing credentials are read from `keystore.properties` in the project root, which is **not** committed:

```properties
storeFile=keystore/your-release.jks
storePassword=******
keyAlias=******
keyPassword=******
```

Without that file, release builds still succeed but produce an **unsigned** APK, which keeps CI and local verification working. Play Store App Bundles need your own signing configured before `bundleRelease`.

---

## Usage

1. Open the app → **Config** tab
2. Tap `+` to add a profile: pick a vendor → enter the API key → confirm base URL and model
3. Back on the **Chat** tab → tap `+` for a new session: choose the profile, interaction mode, (in work mode) permission level, and system prompt
4. Chat; replies stream in
5. `☰` opens the session list to switch or manage sessions
6. The **Logs** tab shows stats and call details; tap the report icon to generate and share a Markdown report

### Preparing work mode (Agent)

1. **Capabilities**: on the Config screen, check Root / Shizuku status — command execution requires Root; Shizuku cannot run commands
2. **Workspace**: pick the directory the Agent may access; that SAF grant *is* the boundary, and you are prompted to re-pick if it lapses
3. **Web search** (optional): enter your Brave Search or SearXNG endpoint and API key
4. **New session**: choose a permission tier; **Full access** requires ticking the risk acknowledgement

---

## Data & Privacy

All data lives in a local SQLite database (`aiapi.db`) on the device:

- API keys (model and search) are stored in plaintext inside the app's private directory (other apps cannot read them)
- No cloud sync for sessions, messages, or logs
- Requests go straight to the selected vendor; no intermediary
- Cleartext traffic is enabled so self-hosted `http://` endpoints such as local Ollama work; disable it in [AndroidManifest.xml](app/src/main/AndroidManifest.xml) if you only use HTTPS

**Agent boundaries**

- File access is confined to the SAF-granted workspace, except under the **Full access** tier, which you enable explicitly
- Attachments are parsed on-device; when you send them, their text or image data becomes part of the request to the vendor you selected
- Commands run through the local `su` binary — no network relay; Root grants are managed by the system `su`
- Web search sends your query to the Brave / SearXNG service you configured

---

## Limitations & Roadmap

**Known limitations**

- API keys (model and search) are stored in plaintext; no Android Keystore / `EncryptedSharedPreferences` yet
- Context window is fixed to the last 30 messages
- **Command execution requires Root**; Shizuku is limited to status display and permission guidance (Shizuku 13 has no public shell API)
- The Agent loop stops after 8 rounds and returns whatever it has
- Attachments are capped at 10 MB; legacy `.doc` / `.ppt` (OLE2 binary) are unsupported — re-save as `.docx` / `.pptx`
- Workspace grants are SAF-based, so a moved or lapsed directory must be re-selected
- No automated tests yet

**Roadmap**

- [ ] Encrypted API key storage (Android Keystore)
- [ ] Configurable context window and token budget
- [ ] Root-free command execution via a Shizuku UserService (AIDL)
- [ ] Legacy Office formats (`.doc` / `.ppt`)
- [ ] Unit tests and a CI lint gate
- [ ] Full-text session search

---

## Contributing

Issues and pull requests are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) first.

- Report a bug: [open an issue](https://github.com/LAOHUANG-T/AIAPI/issues/new/choose)
- Security issues: please do not file them publicly — see [SECURITY.md](SECURITY.md)

---

## License

Released under the [MIT License](LICENSE). Copyright (c) 2026 laohuangmc.

---

## Disclaimer

This project is an independent client for third-party AI APIs. It is not affiliated with or endorsed by OpenAI, Anthropic, or any other vendor. Using it to reach a vendor's service means accepting that vendor's terms of service and billing rules. You are responsible for safeguarding your API keys and for any charges incurred.
