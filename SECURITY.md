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

## 给使用者的建议

- 使用专用的、可随时吊销且设置了额度上限的 API Key
- 不要把带有真实 Key 的截图、日志或 `aiapi.db` 上传到公开 Issue
- 只在可信网络使用；应用开启了 `usesCleartextTraffic` 以支持自建 `http://` 端点，公共网络下请仅使用 HTTPS 端点
