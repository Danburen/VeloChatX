package org.nitrowater.waterapi.domain.shared.common;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

/**
 * A batch result dto to show no-effect batch action
 * @param <ID> success object index type or name type
 */
@Getter
@Builder
@AllArgsConstructor
public class BatchActionResult<ID> {
    @Builder.Default private final boolean isAllSuccess = false;
    @Builder.Default private final boolean success = true;

    private List<ID> successDataIdxs;
    private List<ID> failDataIdxs;
    public BatchActionResult(boolean success, boolean isAllSuccess) {
        this.success = success;
        this.isAllSuccess = isAllSuccess;
        this.successDataIdxs = new ArrayList<>();
        this.failDataIdxs = new ArrayList<>();
    }

    public static <ID> BatchActionResult<ID> success(boolean isAllSuccess, List<ID>  successDataIdx, List<ID> failDataIdx){
        BatchActionResult<ID> newRes = new BatchActionResult<>(true, isAllSuccess);
        newRes.successDataIdxs.addAll(successDataIdx);
        newRes.failDataIdxs.addAll(failDataIdx);
        return newRes;
    }

    public static <ID> BatchActionResult<ID> fail(List<ID> successDataIdx, List<ID> failDataIdx){
        BatchActionResult<ID> newRes = new BatchActionResult<>(false, false);
        newRes.successDataIdxs.addAll(successDataIdx);
        newRes.failDataIdxs.addAll(failDataIdx);
        return newRes;
    }
}
