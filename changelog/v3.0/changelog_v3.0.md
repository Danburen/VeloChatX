## [3.0.1] - [2026.12.27]

### Features
- **Unified text rendering** across Velocity and BungeeCord.
- **Optional MiniPlaceholders support** on Velocity (`chat-format-model: mini-message`).

### Fixes
- **Update download**: skip re-downloading when the update jar is already present.
- **Messages**: removed a duplicate message key.

### Changes
- `check-update.auto-download` now defaults to `false`.
- Logging cleanup for remote and third-party hooks.

**Full Changelog**: https://github.com/Danburen/VeloChatX/compare/3.0.0...3.0.1

## [3.0.0] - [2026.12.23]

**Major update**

This release adds **BungeeCord** support, persistent cross-server chat bans, and an experimental NitroWater remote platform connection. The Java baseline moves to **Java 25 / Velocity 4.x**.

> [!IMPORTANT]
> **Java 25 is now required.** This release targets Velocity *4.0.0+*, and the new BungeeCord build in the same jar also requires Java 25.
>
> If your proxy is **still below Java 25 (including Velocity below 4.0.0)**, download the **[2.1.1 Release](https://github.com/Danburen/VeloChatX/releases/tag/2.1.1)** instead.

### Features
- **BungeeCord support**: the same jar now works on Velocity and BungeeCord with a shared core and platform adapters. BungeeCord limitations: no mention sound, header/footer-only tab list, no MiniMessage parsing, no bStats.
- **Persistent cross-server chat bans**:
  - `/vcx ban <player> [duration]`, `/vcx unban <player>`, `/vcx ban list`
  - Blocks public cross-server chat only; backend server chat is unaffected.
  - Permissions: `velochatx.admin.ban`, `velochatx.admin.unban`
- **`/vcx me`**: shows chat toggle, ban status and blocked player list. Permission: `velochatx.player.me`.
- **Experimental [NitroWater remote platform](https://nitrowater.site/account/instances)**: available now, opt-in and disabled by default; manage with `/vcx remote`.
- Read the [Privacy Policy](https://danburen.github.io/nitrowater-plugin-docs/velochatx/en/privacy.html) before enabling.
- **Config update improvements**: `/velochatx config update` now fills missing template comments while preserving user values and comments. Shipped templates move to `config-version: 2.1.1` with the new `remote` section.

### Changes
- **Build**: Java 25, Velocity API 4.3.2, BungeeCord API 26.1, Paper API 26.3, Gradle Wrapper 9.9.4.
- **Namespace**: package root renamed from `org.nitrowater` to `cn.nitrowater`, WaterAPI `2.2.2` is published to Maven Central as `cn.nitrowater:waterapi`.
- **Logging and console**: platform logger backends, ANSI console output, refreshed banner and unified first-launch detection.
- **Refactoring**: split command handlers and remote packages; added ordered service lifecycle handling in `ServiceFactory`.
- **Tooling and docs**: added `verifyConfigVersions` Gradle task and CI test workflow, updated plugin descriptor validation, contribution guides, bilingual issue/PR templates and README/docs.

### Upgrade Notes
1. Replace the jar and restart the proxy once; database migration `V003` runs automatically.
2. Run `/velochatx config update` (updates all configs by default) to add the new `remote` section and missing comments and sync `config-version: 2.1.1`. Changed files are automatically backed up to `bak/`.
3. On BungeeCord, place the same jar in BungeeCord's `plugins/` directory.
4. Grant new permissions if needed: `velochatx.player.me`, `velochatx.admin.ban`, `velochatx.admin.unban`, `velochatx.admin.remote`.
5. The remote platform feature is disabled by default; read the Privacy Policy before enabling and keep `remote.key` private.

> [!NOTE]
> **Full Changelog**: https://github.com/Danburen/VeloChatX/compare/2.1.1...3.0.0
