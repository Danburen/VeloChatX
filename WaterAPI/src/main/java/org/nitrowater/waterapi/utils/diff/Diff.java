package org.nitrowater.waterapi.utils.diff;

import lombok.Getter;

@Getter
public final class Diff <T>{
    private final DiffType type;
    private final T value;

    public Diff(DiffType type, T value) {
        this.type = type;
        this.value = value;
    }
}
