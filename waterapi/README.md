# WaterAPI

A useful library for building Minecraft Velocity and Bukkit plugins.

## Introduction
WaterAPI is a shared core library for Minecraft plugins, including server hooks such as [LuckPerms](https://luckperms.net/).

## Features
* Inherit and refactor [JavaPlugin](https://bukkit.windit.net/javadoc/org/bukkit/plugin/java/JavaPlugin.html)
* For [Velocity](https://papermc.io/software/velocity) and other platforms, use [WaterPlugin](https://github.com/Danburen/VeloChatX/blob/main/waterapi/src/main/java/cn/nitrowater/waterapi/plugin/WaterPlugin.java) to start up
* Automatic plugin updater with changelog support
* Easy local file access
* Colorful logger output
* i18n support

## Getting Started
Add WaterAPI from Maven Central:

```groovy
repositories {
    mavenCentral()
}

dependencies {
    implementation 'cn.nitrowater:waterapi:2.2.0'
}
```

## Docs
See the [VeloChatX documentation](https://docs.nitrowater.cn/plugin/velochatx/).

## How to Build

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

## Support us

[![](https://pic1.afdiancdn.com/static/img/welcome/button-sponsorme.png)](https://afdian.com/a/WaterWood/plan)
