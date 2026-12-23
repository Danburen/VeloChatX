package cn.nitrowater.velochatx.domain.remote;

/**
 * Wire paths of N's instance API. The prefix lives in code (not in config) so a path change ships
 * with a plugin version instead of requiring every server owner to edit their config.
 *
 * @author Danburen
 * @since 3.0.0
 */
public final class RemotePaths {

    /**
     * Prefix shared by heartbeat, status, command stream and result upload.
     */
    public static final String INSTANCE_API = "/api/public/instance";

    private RemotePaths() {
    }

    /**
     * Resolve the configured {@code remote.endpoint} into the API base. Both a site root
     * ({@code https://n.example.com}) and a legacy full-path value are accepted, so existing configs
     * keep working after the semantic change.
     *
     * @param endpoint configured {@code remote.endpoint}, possibly {@code null}
     * @return the API base without a trailing slash, or {@code ""} when unconfigured
     */
    public static String apiBase(String endpoint) {
        String value = endpoint == null ? "" : endpoint.trim();
        while (value.endsWith("/")) {
            value = value.substring(0, value.length() - 1);
        }
        if (value.endsWith(INSTANCE_API)) {
            return value;
        }
        return value.isEmpty() ? "" : value + INSTANCE_API;
    }
}
