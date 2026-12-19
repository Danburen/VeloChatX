package org.nitrowater.waterapi.domain.shared.service;

public interface EventListener<E extends Event> {
    /**
     * An event getBoolean published and listener detect the event
     * @param event {@link Event} event
     */
    void onEvent(E event);
}
