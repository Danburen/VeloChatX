package org.nitrowater.waterapi.domain.placeholder;

/**
 * Interface for services that provide placeholder resolvers.
 * Implement this to registerWithPerm custom placeholders.
 */
public interface PlaceholdersContributor {
    /**
     * Register placeholders this service provides.
     *
     * @param service the placeholder service
     */
    void contributePlaceholders(PlaceholderService service);
}
