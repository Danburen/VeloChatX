package cn.nitrowater.velochatx.bungee;

import cn.nitrowater.velochatx.domain.event.handler.VCXEventHandler;
import cn.nitrowater.velochatx.domain.event.player.PlayerJoinServerEvent;
import cn.nitrowater.velochatx.domain.event.player.PlayerPostConnectEvent;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.model.UPlayerRegistry;
import cn.nitrowater.waterapi.domain.model.UServer;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.event.ChatEvent;
import net.md_5.bungee.api.event.PlayerDisconnectEvent;
import net.md_5.bungee.api.event.PostLoginEvent;
import net.md_5.bungee.api.event.ServerConnectedEvent;
import net.md_5.bungee.api.plugin.Listener;
import net.md_5.bungee.event.EventHandler;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Bridges BungeeCord proxy events into the platform-neutral VeloChatX event handler.
 *
 * @since 2.1.0
 */
public class BungeePlayerEventManager implements Listener {

    private final UPlayerRegistry playerCachePool;
    private final VCXEventHandler vcxEventHandler;
    private final Map<UUID, String> previousServers = new ConcurrentHashMap<>();

    public BungeePlayerEventManager(UPlayerRegistry playerCachePool,
                                    VCXEventHandler vcxEventHandler) {
        this.playerCachePool = playerCachePool;
        this.vcxEventHandler = vcxEventHandler;
    }

    @EventHandler
    public void onChat(ChatEvent event) {
        if (event.isCommand() || event.isProxyCommand()) {
            return;
        }
        if (!(event.getSender() instanceof ProxiedPlayer nativePlayer)) {
            return;
        }
        UPlayer player = playerCachePool.getOrCreate(nativePlayer);
        cn.nitrowater.waterapi.domain.event.player.PlayerChatEvent waterEvent =
                new cn.nitrowater.waterapi.domain.event.player.PlayerChatEvent(
                        player,
                        event.getMessage(),
                        player.getCurrentServer().map(UServer::getName).orElse("unknown")
                );
        vcxEventHandler.onChat(waterEvent);
    }

    @EventHandler
    public void onServerConnected(ServerConnectedEvent event) {
        UPlayer player = playerCachePool.getOrCreate(event.getPlayer());
        String currentServer = event.getServer().getInfo().getName();
        String previousServer = previousServers.put(player.getUuid(), currentServer);
        vcxEventHandler.onJoinServer(new PlayerJoinServerEvent(player, currentServer, previousServer));
        vcxEventHandler.onPostConnect(new PlayerPostConnectEvent(player));
    }

    @EventHandler
    public void onPostLogin(PostLoginEvent event) {
        UPlayer player = playerCachePool.getOrCreate(event.getPlayer());
        vcxEventHandler.onLogin(new cn.nitrowater.waterapi.domain.event.player.PlayerLoginEvent(player));
    }

    @EventHandler
    public void onDisconnect(PlayerDisconnectEvent event) {
        UPlayer player = playerCachePool.getOrCreate(event.getPlayer());
        vcxEventHandler.onDisconnect(new cn.nitrowater.waterapi.domain.event.player.PlayerDisconnectEvent(
                player,
                player.getCurrentServer().map(UServer::getName).orElse(null)
        ));
        previousServers.remove(player.getUuid());
        playerCachePool.remove(player.getUuid());
    }
}
