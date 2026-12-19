package org.nitrowater.waterapi.domain.infra.bukkit.adapter;

import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.nitrowater.waterapi.domain.spi.CommandSource;
import org.nitrowater.waterapi.utils.MessageParser;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Bukkit implementation of {@link CommandSource}.
 * <p>
 * Wraps Bukkit's native {@link CommandSender} into the platform-agnostic
 * interface, mirroring {@code VelocityCommandSource} on the Velocity side.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public class BukkitCommandSource implements CommandSource {

    private final CommandSender nativeSender;

    /**
     * Create a new BukkitCommandSource.
     *
     * @param nativeSender the Bukkit command sender
     */
    public BukkitCommandSource(CommandSender nativeSender) {
        this.nativeSender = nativeSender;
    }

    @Override
    public String getName() {
        return nativeSender.getName();
    }

    @Override
    public Optional<UUID> getUniqueId() {
        if (nativeSender instanceof Player player) {
            return Optional.of(player.getUniqueId());
        }
        return Optional.empty();
    }

    @Override
    public boolean isPlayer() {
        return nativeSender instanceof Player;
    }

    @Override
    public Optional<Locale> getLocale() {
        if (nativeSender instanceof Player player) {
            return Optional.ofNullable(player.locale());
        }
        return Optional.empty();
    }

    @Override
    public void sendMessage(String message) {
        nativeSender.sendMessage(MessageParser.parse(message));
    }

    @Override
    public void sendComponent(Object component) {
        if (component instanceof Component adventureComponent) {
            nativeSender.sendMessage(adventureComponent);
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

    /**
     * Get the underlying Bukkit CommandSender.
     *
     * @return the native Bukkit CommandSender
     */
    public CommandSender getNativeSender() {
        return nativeSender;
    }
}
