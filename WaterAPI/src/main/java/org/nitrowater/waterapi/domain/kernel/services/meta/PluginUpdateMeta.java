package org.nitrowater.waterapi.domain.kernel.services.meta;

import lombok.Getter;
import org.nitrowater.waterapi.domain.shared.common.KernelMessage;
import org.nitrowater.waterapi.domain.shared.common.Message;
import org.nitrowater.waterapi.domain.infra.web.DownloadableFile;
import org.nitrowater.waterapi.domain.shared.common.SemVer;

/**
 * A class to storing update auto
 * @since 1.1.0
 * @author Danburen
 * @version 0.0.2
 */
@Getter
public final class PluginUpdateMeta {

    private final DownloadableFile downloadableFile;
    private final SemVer currentVersion;
    private final SemVer latestVersion;
    private final boolean isNewVersionAvailable;
    private final String changeLogRaw;

    private final Boolean isSuccess;
    private final Message errorMessage;

    public PluginUpdateMeta(SemVer currentVersion, SemVer latestVersion, boolean newVersionAvailable, DownloadableFile file, String changeLogRaw, Boolean isSuccess, Message errorMessage) {
        this.latestVersion = latestVersion;
        this.isNewVersionAvailable = newVersionAvailable;
        this.currentVersion = currentVersion;
        this.changeLogRaw = changeLogRaw;
        this.downloadableFile = file;
        this.isSuccess = isSuccess;
        this.errorMessage = errorMessage;
    }

    public static PluginUpdateMeta success(SemVer currentVersion, SemVer latestVersion, boolean newVersionAvailable, DownloadableFile file, String changeLogRaw) {
        return new PluginUpdateMeta(
                currentVersion,
                latestVersion,
                newVersionAvailable,
                file,
                changeLogRaw,
                true,
                null
        );
    }

    public static PluginUpdateMeta error(KernelMessage errorMessage, Object... args) {
        return new PluginUpdateMeta(
                null,
                null,
                false,
                null,
                null,
                false,
                new Message(errorMessage, args)
        );
    }

    public static PluginUpdateMeta ofNilNew() {
        return new PluginUpdateMeta(null, null, false, null, null, true, null);
    }
}
