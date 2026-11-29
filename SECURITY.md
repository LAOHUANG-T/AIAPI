# 安全策略

## 报告安全问题

**请不要通过公开 Issue 报告安全漏洞。**

请使用 GitHub 的私密渠道：

1. 打开仓库的 **Security** 标签页
2. 点击 **Report a vulnerability**（GitHub Security Advisories）
3. 描述问题、影响范围与复现方式

我会在 7 天内确认收到，并在修复发布后与你协商公开披露的时间。请给修复留出合理时间，暂不要公开细节。

## 支持范围

| 版本 | 是否接受安全修复 |
|---|---|
| 最新发布版 | ✅ |
| 更早版本 | ❌ 建议先升级 |

## 关于 API Key 的已知设计

当前版本将 API Key **明文存储**在应用私有目录的 SQLite 数据库中。这是已记录在 [README](README.md) 的已知限制，不属于漏洞：

- 应用私有目录其他应用无法直接读取，但 root 设备或备份导出可能暴露
- 加密存储（Android Keystore / `EncryptedSharedPreferences`）已列入路线图

即便如此，若你发现能**跨应用读取**、**通过日志或崩溃报告泄露**、或**经 `allowBackup` 备份规则外泄**的路径，请按上述私密渠道报告。

## Agent 能力带来的风险（2.0 起）

工作模式现在可以调用文件、命令与搜索工具，风险面显著扩大：

- **Root 命令执行**：命令以 `su` 身份运行，具备系统最高权限。模型生成的命令不保证安全，建议先用「工作区修改」档位逐条确认
- **完全权限档位**：允许读写任意可达路径并自动执行命令，可能造成不可逆损失，仅在明确需要时启用
- **提示词注入**：被搜索到的网页或读取的文件中可能包含恶意指令，诱使模型调用危险工具。这是 LLM Agent 的固有风险，应用无法完全消除
- **工作目录**：只授权必要的目录，不要把整个内部存储或 `/` 授权出去

如果你发现可以**绕过权限档位**、**越出工作目录**、或**未经用户确认就执行命令**的路径，请按上面的私密渠道报告——这类问题属于安全漏洞。

### English summary

Since 2.0, work mode can call file, command, and search tools:

- Commands run as `su` (full system privileges). Model-generated commands are not guaranteed safe; prefer the "Workspace edit" tier, which asks for confirmation each time
- The "Full access" tier can read/write any reachable path and execute commands automatically — enable it only when you really need it
- **Prompt injection** is an inherent risk of LLM agents: fetched pages or read files may try to steer the model into dangerous tool calls
- Grant only the workspace directories you actually need

Report privately if you can **bypass a permission tier**, **escape the workspace**, or **run a command without user confirmation**.

## 给使用者的建议

- 使用专用的、可随时吊销且设置了额度上限的 API Key
- 不要把带有真实 Key 的截图、日志或 `aiapi.db` 上传到公开 Issue
- 只在可信网络使用；应用开启了 `usesCleartextTraffic` 以支持自建 `http://` 端点，公共网络下请仅使用 HTTPS 端点
