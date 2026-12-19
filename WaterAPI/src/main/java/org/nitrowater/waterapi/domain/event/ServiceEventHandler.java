package org.nitrowater.waterapi.domain.event;

import org.nitrowater.waterapi.domain.kernel.application.KernelConfigUpdateEvent;

/**
 * Service event handler interface.
 * <p>
 * All methods have default no-op implementations.
 * Override only the methods you need.
 * </p>
 */
public interface ServiceEventHandler {

    /**
     * Handle kernel config update event.
     *
     * @param event the config update event
     */
    default void onConfigUpdate(KernelConfigUpdateEvent event) {
    }
}
