# VeloChatX

<img src="https://danburen.github.io/nitrowater-plugin-docs/velochatx/logo.svg" width="480" height="480" alt="VeloChatX">

![GitHub Release](https://img.shields.io/github/v/release/Danburen/VeloChatX?label=Latest%20Release)
![GitHub License](https://img.shields.io/github/license/danburen/VeloChatX?label=License)
![GitHub Downloads (all assets, all releases)](https://img.shields.io/github/downloads/danburen/VeloChatX/total)
![bStats Servers](https://img.shields.io/bstats/servers/23273)

**[English README](https://github.com/Danburen/VeloChatX/blob/main/README.md)**

### 📖 文档

**[English](https://danburen.github.io/nitrowater-plugin-docs/velochatx/en/)** / **[简体中文](https://docs.nitrowater.cn/plugin/velochatx/)**

### 📝 简介

VeloChatX 是一款面向 Minecraft 代理服的现代跨服聊天插件，提供格式化跨服聊天、频道、私聊、提及、广播、审核与 Tab 列表管理，采用轻量、可扩展的架构并基于 WaterAPI 构建。

## 支持的平台

| 平台 | 状态 | 说明 |
|---|---|---|
| [Velocity](https://docs.papermc.io/velocity/) | 完整支持 | 推荐 4.0.0+，更低版本请使用 2.1.1 Release |
| [BungeeCord](https://www.spigotmc.org/wiki/bungeecord/) | 支持 | 部分效果受平台 API 限制 |

平台功能差异见 [平台支持](https://docs.nitrowater.cn/plugin/velochatx/guide/intro/platforms)。

### ✨ 插件功能

- **跨服聊天与频道**：格式化跨服聊天、频道隔离与全局模式、私聊（`/vcmsg`）、带标题和音效的提及。
- **玩家控制**：玩家屏蔽、聊天开关（`/vcx on` / `/vcx off`）与个人状态（`/vcx me`），数据持久化到数据库。
- **审核**：违禁词过滤与跨服聊天封禁（`/vcx ban`、`/vcx unban`、`/vcx ban list`）。
- **广播**：定时公告，以及玩家进出与切换频道广播，支持配置发送范围。
- **Tab 列表与占位符**：带服务器前缀的 Tab 列表与统一 header/footer，以及服务器、频道、在线人数、延迟等占位符。
- **服务器绑定**：`server.list` 支持显示名与频道，并自动迁移旧版配置。
- **分层进出广播**：支持代理 / 频道 / 后端服务器层级。
- **LuckPerms 集成**：通过 LuckPerms 获取玩家数据与元数据。
- **国际化**：支持 en_US / zh_CN，玩家加入时自动匹配语言。
- **配置维护**：`/velochatx config diff | update | migration | reload`。
- **细粒度命令权限**：支持按权限过滤 Tab 补全。
- **自动更新**：可选检查新版本。

> [!NOTE]
> 查看版本变更：
>
> 📖 更新日志：[简体中文](https://github.com/Danburen/VeloChatX/tree/main/docs/common/zh/changelog) / [English](https://github.com/Danburen/VeloChatX/tree/main/docs/common/en/changelog)
>
> 📖 升级指南：[简体中文](https://github.com/Danburen/VeloChatX/tree/main/docs/common/zh/upgrade) / [English](https://github.com/Danburen/VeloChatX/tree/main/docs/common/en/upgrade)

### 🚀 快速开始

* 从最新 [Release](https://github.com/Danburen/VeloChatX/releases) 下载插件
* 将 `VeloChatX` 文件放入 `Velocity`（或 `BungeeCord`）的插件文件夹
* **启动**服务器，插件会自动生成配置文件
* **停止**服务器并编辑配置文件
* **重启**服务器即可开始使用

*首次安装时，建议先阅读插件配置指南和我们的文档。*

### 🛠️ 如何构建

需要 Java 25。

```bash
git clone https://github.com/Danburen/VeloChatX.git
cd VeloChatX
./gradlew build
```

Windows：

```powershell
.\gradlew.bat build
```

构建完成后，jar 位于 `build/libs/`。

### 📊 统计

![Bstats](https://bstats.org/signatures/velocity/VeloChatX.svg)

### 🤝 贡献

欢迎参与贡献！

在提交 Issue 或 Pull Request 之前，请阅读 [CONTRIBUTING.md](../../CONTRIBUTING.md) 了解 Issue 模板、分支命名、提交信息规范和 Pull Request 要求。

中文指南见 [CONTRIBUTING.zh-CN.md](../../CONTRIBUTING.zh-CN.md)。

### ❤️ 支持我们

[![](https://pic1.afdiancdn.com/static/img/welcome/button-sponsorme.png)](https://afdian.com/a/WaterWood/plan)
