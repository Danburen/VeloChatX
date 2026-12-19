package org.nitrowater.waterapi.domain.shared.common;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public final class Message {
    private final KernelMessage template;
    private final Object[] args;
}
