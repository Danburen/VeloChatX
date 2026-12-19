package org.nitrowater.waterapi.domain.event;

import org.nitrowater.waterapi.domain.event.player.PlayerChatEvent;
import org.nitrowater.waterapi.domain.event.player.PlayerDisconnectEvent;
import org.nitrowater.waterapi.domain.event.player.PlayerLoginEvent;

/**
 * Game event handler interface.
 * <p>
 * All methods have default no-op implementations.
 * Override only the methods you need.
 * </p>
 *
 * <p>Example usage:</p>
 * <pre>{@code
 * public class MyChatHandler implements GameEventHandler {
 *     @Override
 *     public void onChat(PlayerChatEvent event) {
 *         // Handle chat event
 *     }
 * }
 * }</pre>
 */
public interface GameEventHandler {

    /**
     * Handle player chat event.
     *
     * @param event the chat event
     */
    default void onChat(PlayerChatEvent event) {
        // do nothing by default
    }

    /**
     * Handle player login event.
     *
     * @param event the login event
     */
    default void onLogin(PlayerLoginEvent event) {
        // do nothing by default
    }

    /**
     * Handle player disconnect event.
     *
     * @param event the disconnect event
     */
    default void onDisconnect(PlayerDisconnectEvent event) {
        // do nothing by default
    }
}
