# 贡献指南

感谢你愿意参与改进 AIAPI。本文说明开发环境、代码约定与提交规范。

## 行为准则

参与本项目即表示你同意保持友善、专业、就事论事的讨论氛围。任何形式的骚扰、人身攻击或歧视性言论都会被拒绝。

## 开发环境

| 项目 | 版本 |
|---|---|
| JDK | 25 |
| Android SDK Platform | API 37 |
| Build-Tools | 36.0.0 |
| Gradle | 9.6.0（使用仓库内 wrapper） |
| Android Studio | 支持 AGP 9.5.2 的版本 |

首次构建前，请在本机项目根目录创建 `local.properties`（该文件不入库）：

```properties
sdk.dir=/path/to/Android/Sdk
```

Windows 示例：`sdk.dir=C\:\\AndroidStudioSDK`。

## 构建与检查

```bash
./gradlew :app:assembleDebug        # 编译 debug APK
./gradlew :app:lintDebug            # 静态检查
./gradlew --no-configuration-cache :app:assembleDebug   # 配置缓存异常时的兜底
```

Windows 下把 `./gradlew` 换成 `.\gradlew.bat`。

## 提交 Pull Request

1. 先开 Issue 描述问题或方案，避免大改后才发现方向不一致
2. Fork 仓库，从 `main` 切出分支：`feat/xxx`、`fix/xxx`、`docs/xxx`
3. 保持改动聚焦，一个 PR 只做一件事
4. 提交信息使用 [Conventional Commits](https://www.conventionalcommits.org/) 风格：
   - `feat: 新增会话全文搜索`
   - `fix: 修复横屏下输入框被遮挡`
   - `docs: 补充签名配置说明`
   - `refactor: 抽离 SSE 解析逻辑`
5. 在 PR 描述里写清：改了什么、为什么、如何验证（截图或步骤）

## 代码约定

- 语言：Kotlin，遵循 `kotlin.code.style=official`
- UI 一律使用 Jetpack Compose，不新增 XML 布局
- 字符串必须同时提供 `res/values/strings.xml`（中文）与 `res/values-en/strings.xml`（英文），不要在 Composable 里硬编码界面文案
- 不要重新引入 `material-icons-extended`、EmojiCompat 自动初始化等已知会拖慢启动的依赖，理由见 README 的「性能」一节
- 新依赖请加到 [gradle/libs.versions.toml](gradle/libs.versions.toml)，不要在 `build.gradle.kts` 里写死版本号
- 网络层改动请保持流式解析可取消、可超时，并覆盖 Anthropic 与 OpenAI 兼容两种事件格式

## 绝对不要提交的内容

- `keystore.properties`、`keystore/`、任何 `*.jks` / `*.keystore` 签名文件
- 真实的 API Key、Token、账号凭据
- `local.properties`、IDE 配置、构建产物

这些路径已在 [.gitignore](.gitignore) 中排除。如果你误提交了凭据，请立即吊销对应 Key，并在 Issue 中说明（不要贴出凭据本身）。

## 报告问题

请使用 Issue 模板，并尽量提供：设备型号与 Android 版本、应用版本、复现步骤、预期与实际结果、相关日志。截图请先隐去 API Key 与会话隐私内容。
