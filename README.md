# VeloChatX

<img src="https://danburen.github.io/nitrowater-plugin-docs/velochatx/logo.svg" width="480" height="480" alt="VeloChatX">

![GitHub Release](https://img.shields.io/github/v/release/Danburen/VeloChatX?label=Latest%20Release)
![GitHub License](https://img.shields.io/github/license/danburen/VeloChatX?label=License)
![GitHub Downloads (all assets, all releases)](https://img.shields.io/github/downloads/danburen/VeloChatX/total)
![bStats Servers](https://img.shields.io/bstats/servers/23273)

**[中文README](https://github.com/Danburen/VeloChatX/tree/main/docs/common/zh)**

### 📖 Document

**[EN]( https://danburen.github.io/nitrowater-plugin-docs/velochatx/en/)**/**[中国大陆(ZH_CN)](https://docs.nitrowater.cn/plugin/velochatx/)**

### 🧐 Introduction
VeloChatX is a modern cross-server chat plugin for Minecraft proxy networks. It provides formatted cross-server chat, channels, private messages, mentions, broadcasts, moderation and tab list management, with a lightweight and extensible architecture built on WaterAPI.

### 🖥️ Supported Platforms

| Platform | Status | Notes                                                                       |
|---|---|-----------------------------------------------------------------------------|
| [Velocity](https://docs.papermc.io/velocity/) | Full support | 4.0.0+ recommended, below please use 2.1.1 Release                          |
| [BungeeCord](https://www.spigotmc.org/wiki/bungeecord/) | Supported | some effects limited by platform APIs |

See [Platform Support](https://danburen.github.io/nitrowater-plugin-docs/velochatx/en/guide/intro/platforms) for feature differences between Velocity and BungeeCord.

### 🤠 plugin features
- **Cross-server chat & channels**: formatted cross-server chat, channel isolation and global mode, private messages (`/vcmsg`) and mentions with title and sound.
- **Player controls**: per-player blocking, chat toggle (`/vcx on` / `/vcx off`) and self status (`/vcx me`), persisted in the database.
- **Moderation**: banned word filtering and cross-server chat bans (`/vcx ban`, `/vcx unban`, `/vcx ban list`).
- **Broadcasts**: scheduled announcements plus player join/leave and channel-switch broadcasts with configurable scopes.
- **Tab list & placeholders**: server-prefixed tab list with unified header/footer, plus server, channel, online count and ping placeholders.
- **Server bindings**: `server.list` with display names and channels, legacy config auto-migration.
- **Hierarchical join/leave broadcasts**: proxy / channel / backend levels.
- **LuckPerms integration**: player data and metadata via LuckPerms.
- **i18n**: en_US / zh_CN support, auto language matching on player join.
- **Config maintenance**: `/velochatx config diff | update | migration | reload`.
- **Per-command permissions**: with permission-filtered tab completion.
- **Auto update**: optional update checks.

> [!NOTE]
> See version changes:
> 
> 📖 Change Log: [简体中文](https://github.com/Danburen/VeloChatX/tree/main/docs/zh/changelog) / [English](https://github.com/Danburen/VeloChatX/tree/main/docs/en/changelog)
> 
> 🔧 To Upgrade : [简体中文](https://github.com/Danburen/VeloChatX/tree/main/docs/common/en/upgrade) / [English](https://github.com/Danburen/VeloChatX/tree/main/docs/common/zh/upgrade)

### 👉 Getting Start
* Download the plugin from latest [Release](https://github.com/Danburen/VeloChatX/releases)
* Put ```VeloChatX``` file to your ```Velocity``` plugin file
* **Start** the server and the plugin will generate config files for you
* **Stop** the server and configurate the configs file
* **Restart** the server and enjoy.

*We recommend you take a look at the plugin's configuration guide and our documentation, for your first installation.*

### 🧱 How to Build

Requires Java 25.

```bash
git clone https://github.com/Danburen/VeloChatX.git
cd VeloChatX
./gradlew build
```

On Windows:
```powershell
.\gradlew.bat build
```

The plugin jar will be in `build/libs/`.
### 📊 Stats
![Bstats](https://bstats.org/signatures/velocity/VeloChatX.svg)

### 🤝 Contributing
Contributions are welcome! 

Before opening an issue or pull request, please read [CONTRIBUTING.md](docs/CONTRIBUTING.md) for issue templates, branch naming, commit conventions, and pull request requirements. 

中文指南见 [CONTRIBUTING.zh-CN.md](docs/CONTRIBUTING.zh-CN.md).

### ❤️ Support Us
[![](https://pic1.afdiancdn.com/static/img/welcome/button-sponsorme.png)](https://afdian.com/a/WaterWood/plan)
