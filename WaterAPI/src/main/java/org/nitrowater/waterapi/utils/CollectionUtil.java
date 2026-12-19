package org.nitrowater.waterapi.utils;

import java.util.Collection;
import java.util.List;

public final class CollectionUtil {
    private CollectionUtil() {}


    public static <T> boolean isEmtpy(Collection<T> collection) {
        return collection == null || collection.isEmpty();
    }

    public static <T> boolean isNotEmtpy(Collection<T> collection) {
        return ! isEmtpy(collection);
    }
}
