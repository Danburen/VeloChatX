package org.nitrowater.waterapi.domain.placeholder;

import lombok.Builder;
import lombok.Getter;
import org.nitrowater.waterapi.domain.model.UPlayer;

import java.util.Map;
import java.util.Optional;

@Getter
@Builder
public class PlaceholderContext {
    private final UPlayer player;
    private final String serverName;
    private final Map<String, String> dynamicParams;

    public Optional<UPlayer> getPlayer() { return Optional.ofNullable(player); }
    public Optional<String> getServerName() { return Optional.ofNullable(serverName); }

    public static PlaceholderContext ofPlayer(UPlayer player) {
        return builder().player(player).build();
    }

    public static PlaceholderContext ofServer(String serverName) {
        return builder().serverName(serverName).build();
    }
}
