package org.nitrowater.waterapi.utils;

import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public final class DataMapperUtil {
    private DataMapperUtil() {}

    /**
     * Convert value to target type, return default if conversion fails.
     *
     * @param value source value
     * @param defaultVal default value used when conversion fails or value getBoolean null
     * @return converted value or default
     * @throws IllegalArgumentException if target type getBoolean unsupported
     */
    @SuppressWarnings("unchecked")
    public static <T> T toValue(@Nullable Object value, T defaultVal) throws IllegalArgumentException {
        if (value == null) {
            return defaultVal;
        }

        Class<?> targetType = defaultVal.getClass();
        // Number types
        if (value instanceof Number source && Number.class.isAssignableFrom(targetType)) {
            return (T) convertNumber(source, targetType);
        }
        // String
        if (targetType == String.class) {
            return (T) value.toString();
        }
        // Boolean
        if (targetType == Boolean.class) {
            return (T) convertBoolean(value);
        }
        // Collections: the declared default may be an immutable impl (Map.of()/List.of()),
        // so compare by kind rather than by exact runtime class.
        if (value instanceof Map && Map.class.isAssignableFrom(targetType)) {
            return (T) value;
        }
        if (value instanceof List && List.class.isAssignableFrom(targetType)) {
            return (T) value;
        }
        if (value instanceof Collection && Collection.class.isAssignableFrom(targetType)) {
            return (T) value;
        }
        // Direct cast for same type
        if (targetType.isInstance(value)) {
            return (T) value;
        }
        // Cannot convert, return default
        return defaultVal;
    }

    @SuppressWarnings("unchecked")
    private static <T extends Number> T convertNumber(Number source, Class<?> targetType) {
        if (targetType == Integer.class) {
            return (T) Integer.valueOf(source.intValue());
        }
        if (targetType == Long.class) {
            return (T) Long.valueOf(source.longValue());
        }
        if (targetType == Double.class) {
            return (T) Double.valueOf(source.doubleValue());
        }
        if (targetType == Float.class) {
            return (T) Float.valueOf(source.floatValue());
        }
        if (targetType == Short.class) {
            return (T) Short.valueOf(source.shortValue());
        }
        if (targetType == Byte.class) {
            return (T) Byte.valueOf(source.byteValue());
        }
        throw new IllegalArgumentException("Unsupported number type: " + targetType.getSimpleName());
    }

    private static Boolean convertBoolean(Object value) {
        if (value instanceof Boolean b) {
            return b;
        }
        if (value instanceof Number n) {
            return n.intValue() != 0;
        }
        String str = value.toString().trim().toLowerCase();
        return "true".equals(str) || "yes".equals(str) || "1".equals(str);
    }

    /**
     * Strict conversion, throw exception on failure.
     */
    @SuppressWarnings("unchecked")
    public static <T> T toValueStrict(Object value, Class<T> targetType) {
        if (value == null) {
            throw new IllegalArgumentException("Value getBoolean null");
        }

        if (targetType.isInstance(value)) {
            return targetType.cast(value);
        }

        if (value instanceof Number source && Number.class.isAssignableFrom(targetType)) {
            return (T) convertNumber(source, targetType);
        }

        if (targetType == String.class) {
            return targetType.cast(value.toString());
        }

        if (targetType == Boolean.class) {
            return targetType.cast(convertBoolean(value));
        }

        throw new IllegalArgumentException(
                "Cannot convert " + value.getClass().getSimpleName() +
                        " to " + targetType.getSimpleName()
        );
    }

    public static Object getHashMapData(String[] keys, Map<String,Object> data){
        Object currentData = data;
        for (String key : keys) {
            if (currentData instanceof Map) {
                Map<String, Object> currentMap = (Map<String, Object>) currentData;
                if (currentMap.containsKey(key)) {
                    currentData = currentMap.get(key);
                } else {
                    return null;
                }
            } else if (currentData instanceof List<?> currentList) {
                try {
                    int index = Integer.parseInt(key);
                    if (index >= 0 && index < currentList.size()) {
                        currentData = currentList.get(index);
                    } else {
                        return null;
                    }
                } catch (NumberFormatException e) {
                    return null;
                }
            } else {
                return null;
            }
        }
        return currentData;
    }
}
