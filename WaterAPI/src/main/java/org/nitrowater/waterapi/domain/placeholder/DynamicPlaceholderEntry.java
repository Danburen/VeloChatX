package org.nitrowater.waterapi.domain.placeholder;

import lombok.Getter;

@Getter
public class DynamicPlaceholderEntry {
    private final String pattern;
    private final DynamicPlaceholderResolver resolver;

    public DynamicPlaceholderEntry(String pattern, DynamicPlaceholderResolver resolver) {
        this.pattern = pattern;
        this.resolver = resolver;
    }
}
