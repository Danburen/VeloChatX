package org.nitrowater.waterapi.domain.placeholder;

@FunctionalInterface
public interface DynamicPlaceholderResolver {
    String resolve(String fullKey, PlaceholderContext context);
}
