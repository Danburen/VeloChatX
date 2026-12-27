package cn.nitrowater.waterapi.hock;

/**
 * Common contract for optional third-party plugin hooks.
 * <p>
 * Implementations stay usable when the hooked plugin is absent: {@link #getAPI()} returns
 * {@code null} and {@link #isAvailable()} reports {@code false} instead of throwing.
 * </p>
 *
 * @since 1.0.0
 */
public interface HockBase {

    /**
     * Return the hooked plugin API handle.
     *
     * @return API handle, or {@code null} when the plugin is unavailable
     */
    Object getAPI();

    /**
     * Whether the hooked plugin API is currently available.
     *
     * @return {@code true} when an API handle is present
     */
    default boolean isAvailable() {
        return getAPI() != null;
    }
}
