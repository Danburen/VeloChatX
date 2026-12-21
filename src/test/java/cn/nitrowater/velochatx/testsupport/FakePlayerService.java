package cn.nitrowater.velochatx.testsupport;

import cn.nitrowater.velochatx.domain.player.BanEntry;
import cn.nitrowater.velochatx.domain.player.BanStatus;
import cn.nitrowater.velochatx.domain.player.PlayerAttribution;
import cn.nitrowater.velochatx.domain.player.PlayerService;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderService;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * In-memory {@link PlayerService} for event-handler tests.
 * <p>Persistence semantics are mirrored: the first {@link #storeOrUpdatePlayerBaseInfo(UPlayer)}
 * call reports "new" ({@code false}), subsequent calls report "existed" ({@code true}), and
 * attribution mutations are kept in the cache exactly like the real service.</p>
 */
public final class FakePlayerService implements PlayerService {

    private final Map<UUID, PlayerAttribution> attributions = new ConcurrentHashMap<>();
    private final Map<UUID, String> names = new ConcurrentHashMap<>();
    private final Map<UUID, BanStatus> bans = new ConcurrentHashMap<>();
    private final Set<UUID> existingPlayers = ConcurrentHashMap.newKeySet();

    public final List<UUID> leaveTimeUpdates = new CopyOnWriteArrayList<>();
    public final List<UUID> removedUuids = new CopyOnWriteArrayList<>();
    public final List<UUID> chatOfflineWrites = new CopyOnWriteArrayList<>();

    /** Seed an already-known player name (offline lookup). */
    public FakePlayerService knownPlayer(UUID uuid, String name) {
        names.put(uuid, name);
        existingPlayers.add(uuid);
        return this;
    }

    @Override
    public boolean storeOrUpdatePlayerBaseInfo(UPlayer player) {
        names.put(player.getUuid(), player.getLoginName());
        boolean existed = !existingPlayers.add(player.getUuid());
        getOrCreateAttrs(player.getUuid());
        return existed;
    }

    @Override
    public Optional<PlayerAttribution> getPlayerAttribution(UUID uuid) {
        return Optional.ofNullable(attributions.get(uuid));
    }

    @Override
    public void updateLeaveTime(UUID uuid, long time) {
        leaveTimeUpdates.add(uuid);
    }

    @Override
    public Map<UUID, PlayerAttribution> getOnlinePlayerAttributions() {
        return Map.copyOf(attributions);
    }

    @Override
    public PlayerAttribution getOrCreateAttrs(UUID uuid) {
        return attributions.computeIfAbsent(uuid, ignored -> PlayerAttribution.builder().build());
    }

    @Override
    public void removePlayer(UUID uuid) {
        removedUuids.add(uuid);
        attributions.remove(uuid);
    }

    @Override
    public Optional<String> getPlayerName(UUID uuid) {
        return Optional.ofNullable(names.get(uuid));
    }

    @Override
    public Optional<UUID> findPlayerUuidByName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        return names.entrySet().stream()
                .filter(entry -> entry.getValue().equalsIgnoreCase(name))
                .map(Map.Entry::getKey)
                .findFirst();
    }

    @Override
    public Instant banPlayer(UUID uuid, Duration duration) {
        bans.put(uuid, BanStatus.timed(duration));
        return Instant.now().plus(duration);
    }

    @Override
    public void banPlayerPermanently(UUID uuid) {
        bans.put(uuid, BanStatus.permanentBan());
    }

    @Override
    public boolean unbanPlayer(UUID uuid) {
        return bans.remove(uuid) != null;
    }

    @Override
    public Optional<BanStatus> getBanStatus(UUID uuid) {
        return Optional.ofNullable(bans.get(uuid));
    }

    @Override
    public List<BanEntry> listActiveBans() {
        return List.copyOf(bans.entrySet().stream()
                .map(entry -> new BanEntry(entry.getKey(),
                        names.getOrDefault(entry.getKey(), entry.getKey().toString()),
                        entry.getValue()))
                .toList());
    }

    @Override
    public void blockPlayer(UUID uuid, UUID targetUuid) {
        getOrCreateAttrs(uuid).blockPlayer(targetUuid);
    }

    @Override
    public void unblockPlayer(UUID uuid, UUID targetUuid) {
        getOrCreateAttrs(uuid).unblockPlayer(targetUuid);
    }

    @Override
    public void setChatOffline(UUID uuid, boolean offline) {
        getOrCreateAttrs(uuid).setChatOffLine(offline);
        chatOfflineWrites.add(uuid);
    }

    @Override
    public void contributePlaceholders(PlaceholderService service) {
        // Event-handler tests do not need player placeholders.
    }
}
