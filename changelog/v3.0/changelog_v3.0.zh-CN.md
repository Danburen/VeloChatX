## [3.0.1] - [2026.12.27]

### 新特性
- **统一文本渲染**：Velocity 与 BungeeCord 使用统一的文本渲染流程。
- **可选的 MiniPlaceholders 支持**：在 Velocity 上使用 `chat-format-model: mini-message` 时启用。

### 修复
- **更新下载**：更新 jar 已存在时跳过重复下载。
- **消息**：移除重复的消息键。

### 改动
- `check-update.auto-download` 默认值改为 `false`。
- 清理远程平台与第三方 Hook 的日志输出。

**完整更新日志**：https://github.com/Danburen/VeloChatX/compare/3.0.0...3.0.1

## [3.0.0] - [2026.12.23]

**重大更新**

本次更新新增 **BungeeCord** 支持、持久化的跨服聊天封禁功能，以及实验性的 NitroWater 远程平台连接。Java 基线升级至 **Java 25 / Velocity 4.x**。

> [!IMPORTANT]
> **现在必须使用 Java 25。** 本次发布面向 Velocity *4.0.0+*，同一个 jar 中新增的 BungeeCord 构建同样需要 Java 25。
>
> 如果你的代理服**仍运行在 Java 25 以下（包括 Velocity 4.0.0 以下）**，请改用 **[2.1.1 Release](https://github.com/Danburen/VeloChatX/releases/tag/2.1.1)**。

### 新特性
- **BungeeCord 支持**：同一个 jar 现在可同时在 Velocity 和 BungeeCord 上运行，共享核心逻辑并通过平台适配器接入。BungeeCord 限制：不支持提及音效，Tab 列表仅支持 header/footer，不解析 MiniMessage，不支持 bStats。
- **持久化跨服聊天封禁**：
  - `/vcx ban <player> [duration]`、`/vcx unban <player>`、`/vcx ban list`
  - 仅屏蔽公共跨服聊天，不影响后端服务器内聊天。
  - 权限：`velochatx.admin.ban`、`velochatx.admin.unban`
- **`/vcx me`**：显示跨服聊天开关、封禁状态和屏蔽玩家列表。权限：`velochatx.player.me`。
- **实验性 [NitroWater 远程平台](https://nitrowater.site/account/instances)**：现已可用，默认关闭、需手动开启；使用 `/vcx remote` 管理。
- 启用前请阅读[隐私政策](https://docs.nitrowater.cn/plugin/velochatx/privacy.html)。
- **配置更新改进**：`/velochatx config update` 现在会补齐模板中缺失的注释，同时保留用户已有的值和注释。出厂模板升级至 `config-version: 2.1.1`，新增 `remote` 配置段。

### 改动
- **构建**：Java 25、Velocity API 4.3.2、BungeeCord API 26.1、Paper API 26.3、Gradle Wrapper 9.9.4。
- **命名空间**：包根名由 `org.nitrowater` 改为 `cn.nitrowater`；WaterAPI `2.2.2` 已发布至 Maven Central，坐标为 `cn.nitrowater:waterapi`。
- **日志与控制台**：平台日志后端、ANSI 控制台输出、全新启动横幅以及统一的首次启动检测。
- **重构**：拆分命令处理器与 remote 包；在 `ServiceFactory` 中加入有序的服务生命周期管理。
- **工具与文档**：新增 `verifyConfigVersions` Gradle 任务与 CI 测试工作流，更新插件描述符校验、贡献指南、中英文 Issue/PR 模板以及 README/文档。

### 升级须知
1. 替换 jar 并重启代理服一次；数据库迁移 `V003` 会自动执行。
2. 执行 `/velochatx config update`（默认更新全部配置），补充新的 `remote` 配置段和缺失注释，并同步 `config-version: 2.1.1`。发生改动的文件会自动备份到 `bak/`。
3. 在 BungeeCord 上，将同一个 jar 放入 BungeeCord 的 `plugins/` 目录即可。
4. 按需授予新权限：`velochatx.player.me`、`velochatx.admin.ban`、`velochatx.admin.unban`、`velochatx.admin.remote`。
5. 远程平台功能默认关闭；启用前请阅读隐私政策，并妥善保管 `remote.key`。

> [!NOTE]
> **完整更新日志**：https://github.com/Danburen/VeloChatX/compare/2.1.1...3.0.0
