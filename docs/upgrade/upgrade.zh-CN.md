# 升级指南

[English](upgrade.md)

适用于从 **2.1.0** 及以上版本升级到新版本。

## 通用升级步骤
1. 下载新版本 jar，替换 `plugins/VeloChatX/` 中的旧 jar（BungeeCord 请放入 BungeeCord 的 `plugins/` 目录）。
2. 重启代理服一次；插件会自动执行数据库迁移并加载配置。
3. 执行 `/velochatx config update`（默认更新全部配置）。它会补齐新版本新增的配置项和注释，并同步 `config-version`，同时保留已有的配置值和注释；发生改动的文件会自动备份到 `bak/`。
4. 执行 `/velochatx config reload` 或直接重启代理服，使配置生效。

> [!NOTE]
> 如果新版本新增了权限节点或实验性功能，请参考对应版本的更新日志。

## 旧版升级：Stable 1.3.x → 2.0.0

### `config.yml`

> **必须更改的内容：**
> * 将**旧版本**的 `server-display` 属性完整复制到新版本配置文件的 `server-display` 下（需要完整复制所有内容）。
> * 根据你的需求在 `channel` 字段下添加服务器的 ID，以实现区服聊天。
>
> **可能需要更改的内容：**
> * `server-broadcast` 相关的两个字段已经移动至 `broadcast.yml` 文件中；如果之前未对此属性进行更改，则无须改动。
> * 原 `server-display.display` 下的 `proxy` 转义已经替换到 `server-display` 属性之下，不做更改也可以。

### `message.yml`

> **必须更改的内容：**
> 请完全删除 `message.yml` 文件，插件会自动生成新的文件。
> 若保留旧版文件，可能会出现新的问题。
