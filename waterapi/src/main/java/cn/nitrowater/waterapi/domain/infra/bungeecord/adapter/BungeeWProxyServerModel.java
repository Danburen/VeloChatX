package cn.nitrowater.waterapi.domain.infra.bungeecord.adapter;

import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.model.UServer;
import cn.nitrowater.waterapi.domain.model.WProxyServer;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.config.ServerInfo;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * BungeeCord implementation of {@link WProxyServer}.
 *
 * @since 2.2.2
 * @author Danburen
 */
public class BungeeWProxyServerModel implements WProxyServer {

    private final ProxyServer proxyServer;
    private final BungeePlayerPlatformStrategy strategy;

    public BungeeWProxyServerModel(ProxyServer proxyServer, BungeePlayerPlatformStrategy strategy) {
        this.proxyServer = proxyServer;
        this.strategy = strategy;
    }

    @Override
    public List<UServer> getAllRegisteredServers() {
        return proxyServer.getServers().values().stream()
                .sorted(Comparator.comparing(ServerInfo::getName))
                .map(info -> new UServer(info.getName(), info.getName(), this))
                .toList();
    }

    @Override
    public boolean isServerRegistered(String name) {
        return proxyServer.getServerInfo(name) != null;
    }

    @Override
    public List<UPlayer> getServerCurrentUsers(String serverName) {
        ServerInfo info = proxyServer.getServerInfo(serverName);
        if (info == null || info.getPlayers() == null) {
            return List.of();
        }
        return info.getPlayers().stream()
                .map(player -> new UPlayer(player, strategy, this))
                .toList();
    }

    @Override
    public List<UPlayer> getAllOnlinePlayers() {
        return proxyServer.getPlayers().stream()
                .map(player -> new UPlayer(player, strategy, this))
                .toList();
    }

    @Override
    public Optional<UPlayer> getPlayer(UUID playerUuid) {
        return Optional.ofNullable(proxyServer.getPlayer(playerUuid))
                .map(player -> new UPlayer(player, strategy, this));
    }

    @Override
    public Optional<UPlayer> getPlayer(String name) {
        return Optional.ofNullable(proxyServer.getPlayer(name))
                .map(player -> new UPlayer(player, strategy, this));
    }

    @Override
    public String getProxyName() {
        return proxyServer.getName();
    }

    @Override
    public String getProxyVersion() {
        return proxyServer.getVersion();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T toNative() {
        return (T) proxyServer;
    }
}
