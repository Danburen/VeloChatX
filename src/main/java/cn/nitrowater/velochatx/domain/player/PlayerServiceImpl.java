package cn.nitrowater.velochatx.domain.player;

import cn.nitrowater.velochatx.domain.player.infra.PlayerBan;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBanMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerBlockedMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerMapper;
import cn.nitrowater.velochatx.domain.player.infra.PlayerStatusMapper;
import cn.nitrowater.velochatx.domain.shared.Startable;
import cn.nitrowater.waterapi.domain.infra.io.database.DatabaseException;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderService;
import cn.nitrowater.waterapi.domain.shared.service.SchedulerService;
import cn.nitrowater.waterapi.domain.spi.PermissionService;
import cn.nitrowater.waterapi.utils.Colors;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

/**
 * Implementation of {@link PlayerService} and {@link PlaceholdersContributor}.
 */
public class PlayerServiceImpl implements PlayerService, Startable {

    private static final long BAN_CLEANUP_PERIOD_SECONDS = 30L;

    private final PermissionService permissionService;
    private final PlayerMapper playerMapper;
    private final PlayerStatusMapper statusMapper;
    private final PlayerBlockedMapper blockedMapper;
    private final PlayerBanMapper banMapper;
    private final Clock clock;
    private final SchedulerService scheduler;

    private final Map<UUID, PlayerAttribution> attributions = new ConcurrentHashMap<>();
    private volatile SchedulerService.TaskHandle banCleanupTask;

    public PlayerServiceImpl(PermissionService permissionService,
                             PlayerMapper playerMapper,
                             PlayerStatusMapper statusMapper,
                             PlayerBlockedMapper blockedMapper,
                             PlayerBanMapper banMapper) {
        this(permissionService, playerMapper, statusMapper, blockedMapper, banMapper,
                Clock.systemUTC(), null);
    }

    public PlayerServiceImpl(PermissionService permissionService,
                             PlayerMapper playerMapper,
                             PlayerStatusMapper statusMapper,
                             PlayerBlockedMapper blockedMapper,
                             PlayerBanMapper banMapper,
                             SchedulerService scheduler) {
        this(permissionService, playerMapper, statusMapper, blockedMapper, banMapper,
                Clock.systemUTC(), scheduler);
    }

    PlayerServiceImpl(PermissionService permissionService,
                      PlayerMapper playerMapper,
                      PlayerStatusMapper statusMapper,
                      PlayerBlockedMapper blockedMapper,
                      PlayerBanMapper banMapper,
                      Clock clock) {
        this(permissionService, playerMapper, statusMapper, blockedMapper, banMapper, clock, null);
    }

    PlayerServiceImpl(PermissionService permissionService,
                      PlayerMapper playerMapper,
                      PlayerStatusMapper statusMapper,
                      PlayerBlockedMapper blockedMapper,
                      PlayerBanMapper banMapper,
                      Clock clock,
                      SchedulerService scheduler) {
        this.permissionService = permissionService;
        this.playerMapper = playerMapper;
        this.statusMapper = statusMapper;
        this.blockedMapper = blockedMapper;
        this.banMapper = banMapper;
        this.clock = clock;
        this.scheduler = scheduler;
    }

    @Override
    public void start() {
        if (scheduler == null || banCleanupTask != null) {
            return;
        }
        banCleanupTask = scheduler.scheduleAtFixedRate(this::cleanupExpiredBans,
                BAN_CLEANUP_PERIOD_SECONDS, BAN_CLEANUP_PERIOD_SECONDS, TimeUnit.SECONDS);
    }

    @Override
    public void stop() {
        if (banCleanupTask != null) {
            banCleanupTask.cancel();
            banCleanupTask = null;
        }
    }

    /**
     * Remove expired timed cross-server chat bans in one batch. Called by the periodic
     * watchdog; lazy expiry in {@link #getBanStatus(UUID)} remains the correctness guarantee.
     *
     * @return number of deleted rows, or 0 when the database is unavailable
     */
    int cleanupExpiredBans() {
        try {
            return banMapper.deleteExpired(clock.instant());
        } catch (DatabaseException e) {
            return 0;
        }
    }

    @Override
    public boolean storeOrUpdatePlayerBaseInfo(UPlayer player) {
        UUID uuid = player.getUuid();

        // Ensure the attribution is cached (loads from DB on first sight).
        getOrCreateAttrs(uuid);

        String playerName = playerMapper.getPlayerName(uuid);
        if (playerName == null) {
            playerMapper.insertPlayerRecord(uuid, player.getLoginName());
            return false;
        } else {
            if (!playerName.equals(player.getLoginName())) {
                playerMapper.updatePlayerName(uuid, player.getLoginName());
            }
            return true;
        }
    }

    @Override
    public Optional<PlayerAttribution> getPlayerAttribution(UUID uuid) {
        return Optional.ofNullable(attributions.get(uuid));
    }

    @Override
    public void updateLeaveTime(UUID uuid, long time) {
        statusMapper.updateLeftTime(uuid, new java.sql.Timestamp(time));
    }

    @Override
    public Map<UUID, PlayerAttribution> getOnlinePlayerAttributions() {
        return Map.copyOf(attributions);
    }

    @Override
    public PlayerAttribution getOrCreateAttrs(UUID uuid) {
        return this.attributions.computeIfAbsent(uuid, this::loadAttributionFromDb);
    }

    @Override
    public void removePlayer(UUID uuid) {
        this.attributions.remove(uuid);
    }

    @Override
    public Optional<String> getPlayerName(UUID uuid) {
        try {
            return Optional.ofNullable(playerMapper.getPlayerName(uuid));
        } catch (DatabaseException e) {
            // Display-only lookup: degrade to "Unknown" instead of failing the list command.
            return Optional.empty();
        }
    }

    @Override
    public Optional<UUID> findPlayerUuidByName(String name) {
        if (name == null || name.isBlank()) {
            return Optional.empty();
        }
        try {
            return playerMapper.findUuidByName(name.trim());
        } catch (DatabaseException e) {
            return Optional.empty();
        }
    }

    @Override
    public Instant banPlayer(UUID uuid, Duration duration) {
        if (duration == null || duration.isZero() || duration.isNegative()) {
            throw new IllegalArgumentException("Ban duration must be positive");
        }
        Instant expiresAt;
        try {
            expiresAt = clock.instant().plus(duration);
        } catch (DateTimeException | ArithmeticException e) {
            throw new IllegalArgumentException("Ban duration is too large", e);
        }
        banMapper.save(uuid, expiresAt);
        return expiresAt;
    }

    @Override
    public void banPlayerPermanently(UUID uuid) {
        banMapper.save(uuid, null);
    }

    @Override
    public boolean unbanPlayer(UUID uuid) {
        PlayerBan ban = banMapper.findById(uuid.toString()).orElse(null);
        if (ban == null) {
            return false;
        }
        boolean active = ban.getExpiresAt() == null || ban.getExpiresAt().isAfter(clock.instant());
        banMapper.delete(uuid.toString());
        return active;
    }

    @Override
    public Optional<BanStatus> getBanStatus(UUID uuid) {
        try {
            PlayerBan ban = banMapper.findById(uuid.toString()).orElse(null);
            if (ban == null) {
                return Optional.empty();
            }
            if (ban.getExpiresAt() == null) {
                return Optional.of(BanStatus.permanentBan());
            }
            Duration remaining = Duration.between(clock.instant(), ban.getExpiresAt());
            if (remaining.isZero() || remaining.isNegative()) {
                // Lazy cleanup: expired rows never keep a player banned.
                banMapper.delete(uuid.toString());
                return Optional.empty();
            }
            return Optional.of(BanStatus.timed(remaining));
        } catch (DatabaseException e) {
            return Optional.empty();
        }
    }

    @Override
    public List<BanEntry> listActiveBans() {
        try {
            Instant now = clock.instant();
            List<PlayerBan> bans = banMapper.findActive(now);
            List<BanEntry> entries = new ArrayList<>(bans.size());
            for (PlayerBan ban : bans) {
                UUID uuid = UUID.fromString(ban.getUuid());
                String name = playerMapper.getPlayerName(uuid);
                if (name == null || name.isBlank()) {
                    name = uuid.toString();
                }
                BanStatus status = ban.getExpiresAt() == null
                        ? BanStatus.permanentBan()
                        : BanStatus.timed(Duration.between(now, ban.getExpiresAt()));
                entries.add(new BanEntry(uuid, name, status));
            }
            return entries;
        } catch (DatabaseException | IllegalArgumentException e) {
            return List.of();
        }
    }

    @Override
    public void blockPlayer(UUID uuid, UUID targetUuid) {
        PlayerAttribution attrs = getOrCreateAttrs(uuid);
        attrs.blockPlayer(targetUuid);
        blockedMapper.addBlock(uuid, targetUuid);
    }

    @Override
    public void unblockPlayer(UUID uuid, UUID targetUuid) {
        PlayerAttribution attrs = getOrCreateAttrs(uuid);
        attrs.unblockPlayer(targetUuid);
        blockedMapper.removeBlock(uuid, targetUuid);
    }

    @Override
    public void setChatOffline(UUID uuid, boolean offline) {
        PlayerAttribution attrs = getOrCreateAttrs(uuid);
        attrs.setChatOffLine(offline);
        statusMapper.updateChatOffline(uuid, offline);
    }

    @Override
    public void contributePlaceholders(PlaceholderService service) {
        service.register("player", ctx -> ctx.getPlayer()
                .map(UPlayer::getLoginName).orElse(""));
        service.register("ping", ctx -> ctx.getPlayer()
                .map(p -> String.valueOf(p.getPing())).orElse("0"));
// LuckPerms uses '&' codes; normalise to '§' so chat/tab/broadcast parsing works.
        service.register("prefix", ctx -> ctx.getPlayer()
                .flatMap(permissionService::getPrefix)
                .map(Colors::translateAlternateColorCodes).orElse(""));
        service.register("suffix", ctx -> ctx.getPlayer()
                .flatMap(permissionService::getSuffix)
                .map(Colors::translateAlternateColorCodes).orElse(""));
        service.register("group", ctx -> ctx.getPlayer()
                .flatMap(permissionService::getGroup).orElse(""));
    }

    // ======================== Private methods ========================

    private PlayerAttribution loadAttributionFromDb(UUID uuid) {
        Set<UUID> blockedList = blockedMapper.getBlockedList(uuid);
        boolean chatOffLine = statusMapper.isChatOffline(uuid);

        // NOTE: must NOT mutate the cache here - this runs inside computeIfAbsent.
        PlayerAttribution attribution = PlayerAttribution.builder()
                .chatOffLine(chatOffLine)
                .build();
        attribution.getBlockedPlayers().addAll(blockedList);
        return attribution;
    }
}
