package cn.nitrowater.waterapi.domain.infra.velocity.adapter;

import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.proxy.server.RegisteredServer;
import lombok.Getter;
import cn.nitrowater.waterapi.domain.model.WProxyServer;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.model.UServer;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Getter
public class VelocityWProxyServerModel implements WProxyServer {
    private final com.velocitypowered.api.proxy.ProxyServer velocityProxyServer;
    private final VelocityPlayerPlatformStrategy strategy;

    public VelocityWProxyServerModel(ProxyServer proxyServer, VelocityPlayerPlatformStrategy strategy) {
        this.velocityProxyServer = proxyServer;
        this.strategy = strategy;
    }

    @Override
    public List<UServer> getAllRegisteredServers() {
        return velocityProxyServer.getAllServers().stream()
                .map(vs -> new UServer(
                        vs.getServerInfo().getName(),
                        vs.getServerInfo().getName(),
                        this
                ))
                .toList();
    }

    @Override
    public boolean isServerRegistered(String name) {
        return velocityProxyServer.getServer(name).isPresent();
    }

    @Override
    public List<UPlayer> getServerCurrentUsers(String serverName) {
        return velocityProxyServer.getServer(serverName)
                .map(RegisteredServer::getPlayersConnected)
                .stream()
                .flatMap(Collection::stream)
                .map(player -> new UPlayer(player, strategy, this))
                .toList();
    }

    @Override
    public List<UPlayer> getAllOnlinePlayers() {
        return velocityProxyServer.getAllPlayers().stream()
                .map(player -> new UPlayer(player, strategy, this))
                .toList();
    }

    @Override
    public Optional<UPlayer> getPlayer(UUID playerUuid) {
        return velocityProxyServer.getPlayer(playerUuid)
                .map(player -> new UPlayer(player, strategy, this));
    }

    @Override
    public Optional<UPlayer> getPlayer(String name) {
        return velocityProxyServer.getPlayer(name)
                .map(player -> new UPlayer(player, strategy, this));
    }


    @Override
    public String getProxyName() {
        return velocityProxyServer.getVersion().getName();
    }

    @Override
    public String getProxyVersion() {
        return velocityProxyServer.getVersion().getVersion();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T toNative() {
        return (T) velocityProxyServer;
    }
}
