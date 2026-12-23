package cn.nitrowater.waterapi.domain.infra.bungeecord.adapter;

import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.spi.TabListProvider;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.connection.ProxiedPlayer;

import java.util.UUID;

/**
 * BungeeCord implementation of {@link TabListProvider}.
 * <p>BungeeCord's public API exposes tab header/footer but not individual tab-list entries,
 * so entry add/remove/rename operations are no-ops on this platform.</p>
 *
 * @since 2.2.2
 * @author Danburen
 */
public class BungeeTabListProvider implements TabListProvider {

    @Override
    public void sendHeaderAndFooter(UPlayer player, String header, String footer) {
        BaseComponent headerComponent = new TextComponent(TextComponent.fromLegacyText(header));
        BaseComponent footerComponent = new TextComponent(TextComponent.fromLegacyText(footer));
        toNative(player).setTabHeader(headerComponent, footerComponent);
    }

    @Override
    public void addEntry(UPlayer source, UPlayer target, String displayName) {
        // BungeeCord API does not expose per-entry tab list management.
    }

    @Override
    public void removeEntry(UUID sourceUuid, UPlayer target) {
        // BungeeCord API does not expose per-entry tab list management.
    }

    @Override
    public void updateDisplayName(UPlayer player, String displayName) {
        // BungeeCord API does not expose per-entry tab list management.
    }

    private ProxiedPlayer toNative(UPlayer player) {
        return player.toNative();
    }
}
