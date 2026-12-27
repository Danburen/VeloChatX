package cn.nitrowater.waterapi.domain.infra.velocity.adapter;

import cn.nitrowater.waterapi.domain.spi.CommandSource;
import cn.nitrowater.waterapi.utils.render.ComponentTextRenderService;
import cn.nitrowater.waterapi.utils.render.TextRenderRequest;
import cn.nitrowater.waterapi.utils.render.TextRenderService;
import net.kyori.adventure.text.Component;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Velocity implementation of {@link CommandSource}.
 * <p>
 * Wraps Velocity's native {@link com.velocitypowered.api.command.CommandSource}
 * into the platform-agnostic interface.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public class VelocityCommandSource implements CommandSource {

    private final com.velocitypowered.api.command.CommandSource nativeSource;
    private final TextRenderService<Component> textRenderService;

    /**
     * Create a new VelocityCommandSource.
     *
     * @param nativeSource the Velocity command source
     */
    public VelocityCommandSource(com.velocitypowered.api.command.CommandSource nativeSource) {
        this(nativeSource, new ComponentTextRenderService(null));
    }

    public VelocityCommandSource(com.velocitypowered.api.command.CommandSource nativeSource,
                                 TextRenderService<Component> textRenderService) {
        this.nativeSource = nativeSource;
        this.textRenderService = textRenderService == null
                ? new ComponentTextRenderService(null)
                : textRenderService;
    }

    @Override
    public String getName() {
        if (nativeSource instanceof com.velocitypowered.api.proxy.Player player) {
            return player.getUsername();
        }
        return "Console";
    }

    @Override
    public Optional<UUID> getUniqueId() {
        if (nativeSource instanceof com.velocitypowered.api.proxy.Player player) {
            return Optional.of(player.getUniqueId());
        }
        return Optional.empty();
    }

    @Override
    public boolean isPlayer() {
        return nativeSource instanceof com.velocitypowered.api.proxy.Player;
    }

    @Override
    public Optional<Locale> getLocale() {
        if (nativeSource instanceof com.velocitypowered.api.proxy.Player player) {
            return Optional.ofNullable(player.getEffectiveLocale());
        }
        return Optional.empty();
    }

    @Override
    public void sendMessage(String message) {
        Object audience = nativeSource instanceof com.velocitypowered.api.proxy.Player player ? player : null;
        Component rendered = textRenderService.render(
                TextRenderRequest.withNativeAudience(message, audience));
        nativeSource.sendMessage(rendered == null ? Component.empty() : rendered);
    }

    @Override
    public void sendComponent(Object component) {
        if (component instanceof Component adventureComponent) {
            nativeSource.sendMessage(adventureComponent);
        } else if (component instanceof String text) {
            sendMessage(text);
        }
    }

    @Override
    public boolean hasPermission(String permission) {
        return nativeSource.hasPermission(permission);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T toNative() {
        return (T) nativeSource;
    }

    /**
     * Get the underlying Velocity CommandSource.
     *
     * @return the native Velocity CommandSource
     */
    public com.velocitypowered.api.command.CommandSource getNativeSource() {
        return nativeSource;
    }
}
