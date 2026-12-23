# Upgrade Guide

[简体中文](upgrade.zh-CN.md)

Applies to upgrades from **2.1.0** onward.

## General upgrade steps
1. Download the new jar and replace the old jar in `plugins/VeloChatX/` (on BungeeCord, place it in BungeeCord's `plugins/` directory).
2. Restart the proxy once; database migrations run automatically and the plugin loads its configuration.
3. Run `/velochatx config update` (updates all config files by default). It fills in new config keys and comments and syncs `config-version` while preserving existing values and comments; changed files are automatically backed up to `bak/`.
4. Run `/velochatx config reload` or restart the proxy to apply the updated configuration.

> [!NOTE]
> If a release adds new permission nodes or experimental features, check that version's changelog.

## Legacy upgrade: Stable 1.3.x → 2.0.0

### `config.yml`

> **Changes that are required:**
> * Copy the **server-display** attribute from the **old version** into the new version's **server-display** section (copy all content completely).
> * Depending on your needs, add the server ID under the `channel` field to enable local cross-server chat.
>
> **Changes that may be required:**
> * The two fields related to `server-broadcast` have been moved to `broadcast.yml`; no changes are needed if you have not modified this setting before.
> * The `proxy` escape sequences originally under `server-display.display` have been replaced under the **server-display** attribute.

### `message.yml`

> **Changes that are required:**
> Please **completely delete** the `message.yml` file. The plugin will automatically generate a new one for you.
> Keeping the old version may cause new issues.
