package org.nitrowater.waterapi.domain.shared.common;

import lombok.Builder;
import lombok.Getter;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Batch map result, contains the map result of batch operation, including the data, success status and failed ids.
 * @param <T>   result data type
 * @param <ID>  id type
 */
@Builder
@Getter
public class BatchMapResult<ID, T> {
    private final Map<ID, T> data;
    private final boolean isSuccess;
    private final boolean isAllSuccess;

    private final List<ID> failedIds;
    private final Map<ID, Exception> exceptionMap;

    public static <ID, T> BatchMapResult<ID, T> success(Map<ID, T> data) {
        return new BatchMapResult<>(data, true, true, List.of(), new HashMap<>());
    }

    public static <ID, T> BatchMapResult<ID, T> success(Map<ID, T> data, List<ID> failedIds) {
        return new BatchMapResult<>(data, true, false, failedIds,  new HashMap<>());
    }

    public static <ID, T> BatchMapResult<ID, T> success(Map<ID, T> data, Map<ID, Exception> exceptionMap) {
        return new BatchMapResult<>(data, true, false, exceptionMap.keySet().stream().toList(), exceptionMap);
    }

    public static <ID, T> BatchMapResult<ID, T> failure(Map<ID, T> data, List<ID> failedIds) {
        return new BatchMapResult<>(data, false, false, failedIds,  new HashMap<>());
    }

    public static <ID, T> BatchMapResult<ID, T> failure(Map<ID, T> data, Map<ID, Exception> exceptionMap) {
        return new BatchMapResult<>(data, false, false, exceptionMap.keySet().stream().toList(), exceptionMap);
    }
}
