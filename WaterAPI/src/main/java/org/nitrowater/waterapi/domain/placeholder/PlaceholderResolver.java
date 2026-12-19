package org.nitrowater.waterapi.domain.placeholder;

@FunctionalInterface
public interface PlaceholderResolver {
    String resolve(PlaceholderContext context);
}
