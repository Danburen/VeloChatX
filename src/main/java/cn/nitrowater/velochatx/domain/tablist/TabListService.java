package cn.nitrowater.velochatx.domain.tablist;

import cn.nitrowater.waterapi.domain.kernel.application.KernelConfigUpdateEvent;
import cn.nitrowater.waterapi.domain.model.UPlayer;
import cn.nitrowater.waterapi.domain.shared.service.ConfigurableService;
import cn.nitrowater.waterapi.domain.shared.service.EventListener;

import java.util.UUID;

/**
 * Service interface for tab list customization.
 * <p>
 * Handles tab list header, footer, and player entry formatting.
 * Supports both event-driven and scheduled refresh modes.
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 * @see TabListConfigKey
 * @see TabListUpdateTask
 */
public interface TabListService extends ConfigurableService<TabListConfigKey>,
        EventListener<KernelConfigUpdateEvent> {

    /**
     * Update the tab list header and footer for a player.
     *
     * @param player the player to update
     */
    void updateHeaderAndFooter(UPlayer player);

    /**
     * Update a player's tab list entry display name.
     *
     * @param player the player whose entry to update
     */
    void updateTabListEntry(UPlayer player);

    /**
     * Add a player to another player's tab list.
     *
     * @param sourcePlayer the player to add
     * @param targetPlayer the player whose tab list to modify
     */
    void addPlayerToTabList(UPlayer sourcePlayer, UPlayer targetPlayer);

    /**
     * Remove a player from another player's tab list.
     * <p>
     * The source is identified by UUID so an entry can be removed after its player left the
     * proxy (a {@link UPlayer} handle is no longer resolvable then).
     * </p>
     *
     * @param sourceUuid   the UUID of the player to remove
     * @param targetPlayer the player whose tab list to modify
     */
    void removePlayerFromTabList(UUID sourceUuid, UPlayer targetPlayer);

    /**
     * Refresh all players' tab lists.
     * This is a full refresh operation, typically used as a fallback
     * to ensure data consistency.
     */
    void refreshAllTabLists();

    /**
     * Queue a tab list update task for processing.
     * <p>
     * The task will be processed either by the scheduled consumer
     * or immediately in event-driven mode.
     * </p>
     *
     * @param task the update task to queue
     */
    void queueUpdate(TabListUpdateTask task);
}
