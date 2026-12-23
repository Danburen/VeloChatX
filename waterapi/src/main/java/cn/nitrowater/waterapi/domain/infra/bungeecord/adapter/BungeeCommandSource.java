package cn.nitrowater.waterapi.domain.infra.bungeecord.adapter;

import cn.nitrowater.waterapi.domain.spi.CommandSource;
import net.md_5.bungee.api.CommandSender;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.connection.ProxiedPlayer;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * BungeeCord implementation of {@link CommandSource}.
 *
 * @since 2.2.2
 * @author Danburen
 */
public class BungeeCommandSource implements CommandSource {

    private final CommandSender nativeSender;

    public BungeeCommandSource(CommandSender nativeSender) {
        this.nativeSender = nativeSender;
    }

    @Override
    public String getName() {
        if (nativeSender instanceof ProxiedPlayer player) {
            return player.getName();
        }
        return "Console";
    }

    @Override
    public Optional<UUID> getUniqueId() {
        if (nativeSender instanceof ProxiedPlayer player) {
            return Optional.of(player.getUniqueId());
        }
        return Optional.empty();
    }

    @Override
    public boolean isPlayer() {
        return nativeSender instanceof ProxiedPlayer;
    }

    @Override
    public Optional<Locale> getLocale() {
        if (nativeSender instanceof ProxiedPlayer player) {
            return Optional.ofNullable(player.getLocale());
        }
        return Optional.empty();
    }

    @Override
    public void sendMessage(String message) {
        nativeSender.sendMessage(TextComponent.fromLegacyText(message));
    }

    @Override
    public void sendComponent(Object component) {
        if (component instanceof BaseComponent[] components) {
            nativeSender.sendMessage(components);
        } else if (component instanceof BaseComponent base) {
            nativeSender.sendMessage(base);
        } else if (component instanceof String text) {
            sendMessage(text);
        } else {
            throw new IllegalArgumentException("Component must be a BungeeCord BaseComponent");
        }
    }

    @Override
    public boolean hasPermission(String permission) {
        return nativeSender.hasPermission(permission);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T toNative() {
        return (T) nativeSender;
    }

    public CommandSender getNativeSender() {
        return nativeSender;
    }
}
