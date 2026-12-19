package org.nitrowater.waterapi.domain.kernel;

import org.nitrowater.waterapi.domain.shared.service.EventListener;
import org.nitrowater.waterapi.domain.shared.service.Event;
import org.nitrowater.waterapi.utils.CollectionUtil;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A class to holder all event actions and listeners
 */
public class EventBus {
    private final Map<Class<?>, List<EventListener<?>>> listeners = new ConcurrentHashMap<>();

    /**
     * Subscribe a listener
     * @param eventType     event
     * @param listener      {@link EventListener} listener
     * @param <T>           type of {@link Event}
     */
    public <T extends Event> void subscribe(Class<T> eventType, EventListener<T> listener) {
        listeners.computeIfAbsent(eventType, k -> new CopyOnWriteArrayList<>()).add(listener);
    }

    /**
     * Unsubscribe a listener
     * @param eventType     event
     * @param listener      {@link EventListener} listener
     * @param <T>           type of {@link Event}
     */
    public <T extends Event> void unsubscribe(Class<T> eventType, EventListener<T> listener) {
        List<EventListener<?>> list = listeners.get(eventType);
        if (list != null) {
            list.remove(listener);
        }
    }

    /***
     * Public an event to all listener
     * @param event     {@link Event} event
     * @param <T>       type of {@link Event}
     */
    @SuppressWarnings("unchecked")
    public <T extends Event> void publish(T event) {
        List<EventListener<?>> list = listeners.get(event.getClass());
        if(CollectionUtil.isEmtpy(list)) return;

        for (EventListener<?> listener : list) {
            try {
                ((EventListener<T>) listener).onEvent(event);
            } catch (ClassCastException e) {
                // do nothing
            }
        }
    }

    /**
     * Clear all listeners
     */
    public void clear(){
        listeners.clear();
    }

    /**
     * Get subscribed listener counts for a type
     * @param eventType     {@link Event} event type
     * @return   number of subscribed listeners
     */
    public int getListenerCount(Class<?> eventType) {
        return listeners.getOrDefault(eventType, Collections.emptyList()).size();
    }


}
