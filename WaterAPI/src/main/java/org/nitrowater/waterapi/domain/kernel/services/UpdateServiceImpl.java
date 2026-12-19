package org.nitrowater.waterapi.domain.kernel.services;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import org.nitrowater.waterapi.domain.config.application.ConfigService;
import org.nitrowater.waterapi.domain.config.application.SourceType;
import org.nitrowater.waterapi.domain.shared.common.BatchMapResult;
import org.nitrowater.waterapi.domain.shared.common.Constants;
import org.nitrowater.waterapi.domain.shared.common.KernelMessage;
import org.nitrowater.waterapi.domain.infra.web.DownloadableFile;
import org.nitrowater.waterapi.domain.infra.web.FetchException;
import org.nitrowater.waterapi.domain.infra.web.FetchResult;
import org.nitrowater.waterapi.domain.infra.web.HttpStatus;
import org.nitrowater.waterapi.domain.infra.io.Storage;
import org.nitrowater.waterapi.domain.infra.io.web.WebFetcher;
import org.nitrowater.waterapi.domain.shared.common.SemVer;
import org.nitrowater.waterapi.domain.kernel.services.meta.ConfigFileVersionMeta;
import org.nitrowater.waterapi.domain.kernel.services.meta.PluginUpdateMeta;
import org.nitrowater.waterapi.domain.logger.LoggerService;
import org.nitrowater.waterapi.utils.CollectionUtil;
import org.nitrowater.waterapi.utils.PathUtil;
import org.nitrowater.waterapi.utils.StringUtil;

import java.io.*;
import java.net.URL;
import java.text.MessageFormat;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

public class UpdateServiceImpl implements UpdateService {
    private static final String GITHUB_API_REPO_PREFIX = "https://api.github.com/repos";
    private static final String RESOURCE_PATH = "src/main/resources";
    private static final String OWNER = "danburen";

    private static final Pattern CONFIG_VERSION_PATTERN =
            Pattern.compile("config-version\\s*[=:]\\s*[\"']?([^\"'\\r\\n]+)");

    private final LoggerService loggerService;
    private final Storage storage;
    private final Locale locale;

    public UpdateServiceImpl(LoggerService loggerService, Storage storage, Locale locale) {
        this.loggerService = loggerService;
        this.storage = storage;
        this.locale = locale;
    }
    /**
     * Checking for update , config  will automatically loadFile.
     *
     * @param repo       your project's repositories
     * @param currentVer current version
     * @return CompletableFuture contains update auto
     */
    private CompletableFuture<FetchResult<PluginUpdateMeta>> checkForUpdateFromGitHub(String repo, SemVer currentVer) throws FetchException{
        return CompletableFuture.supplyAsync(() -> {
            String url = PathUtil.buildResourcePath(
                    GITHUB_API_REPO_PREFIX, OWNER, repo,
                    Constants.RELEASES, Constants.LATEST
            );
            loggerService.debug("Update check request: GET {0}", url);
            // send request
            FetchResult<JsonObject> fetchResult;
            try {
                fetchResult = WebFetcher.GET(url);
            } catch (FetchException e) {
                loggerService.debug("Update check request failed: {0}", e.getMessage());
                return FetchResult.error(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "Failed to connect to GitHub API: " + e.getMessage()
                );
            }
            // response
            if (!fetchResult.isSuccess() || fetchResult.getData() == null) {
                loggerService.debug(
                        "Update check response not usable: status={0}, message={1}",
                        fetchResult.getHttpStatus(), fetchResult.getMessage()
                );
                return FetchResult.error(
                        fetchResult.getHttpStatus(),
                        "GitHub API request failed: " + fetchResult.getMessage()
                );
            }

            JsonObject json = fetchResult.getData();
            // parse data
            try {
                String tagName = json.get("tag_name").getAsString();
                String markdownChangeLog = json.get("body").getAsString();
                SemVer latest = SemVer.parse(tagName);
                loggerService.debug(
                        "Update check parsed: latestTag={0}, latest={1}, current={2}",
                        tagName, latest, currentVer
                );

                DownloadableFile file = null;
                JsonArray assets = json.getAsJsonArray("assets");
                for (JsonElement asset : assets) {
                    JsonObject assetObj = asset.getAsJsonObject();
                    String assetName = assetObj.get("name").getAsString();

                    if (assetName.endsWith(".jar")) {
                        String downloadLink = assetObj.get("browser_download_url").getAsString();
                        long downloadSize = assetObj.get("size").getAsLong();
                        file = new DownloadableFile(assetName, downloadSize, new URL(downloadLink));
                        break;
                    }
                }
                if (file == null) {
                    return FetchResult.error(
                            HttpStatus.UNPROCESSABLE_ENTITY,
                            "No .jar file found in release assets for repo: " + repo
                    );
                }
                // SemVar compare
                if (currentVer.compareTo(latest) >= 0) {
                    loggerService.debug("Update check: already up to date ({0} >= {1})", currentVer, latest);
                    return FetchResult.success(PluginUpdateMeta.ofNilNew());
                } else {
                    loggerService.debug("Update check: new version available ({0} -> {1})", currentVer, latest);
                    return FetchResult.success(
                            PluginUpdateMeta.success(
                                    currentVer,
                                    latest,
                                    true,
                                    file,
                                    markdownChangeLog
                            )
                    );
                }
            } catch (Exception e) {
                return FetchResult.error(
                        HttpStatus.UNPROCESSABLE_ENTITY,
                        "Failed to parse GitHub response: " + e.getMessage()
                );
            }
        });
    }

    /**
     * Check updates, will check whether the original
     *
     * @param repositoryNameOfPlugin repository of project name
     * @param mainConfigVersion      {@link SemVer} main config version
     * @return CompletableFuture contains update auto
     */
    @Override
    public CompletableFuture<PluginUpdateMeta> checkPluginUpdate(String repositoryNameOfPlugin, SemVer mainConfigVersion) {
        return  checkForUpdateFromGitHub(repositoryNameOfPlugin, mainConfigVersion)
                .thenApply(result -> {
                    if(! result.isSuccess()) {
                        loggerService.debug(result.getMessage());
                        return PluginUpdateMeta.error(KernelMessage.UPDATE_ERROR_CHECK_UPDATE_MESSAGE, result.getHttpStatus());
                    }
                    return result.getData();
                });
    }

    @Override
    public CompletableFuture<Boolean> downloadUpdate(PluginUpdateMeta pluginMeta, File downloadPathFile) {
        if (pluginMeta == null || !pluginMeta.isNewVersionAvailable()) {
            return CompletableFuture.completedFuture(false);
        }

        DownloadableFile file = pluginMeta.getDownloadableFile();
        if (file == null) {
            loggerService.debug("No download file available.");
            return CompletableFuture.completedFuture(false);
        }
        return CompletableFuture.supplyAsync(() -> {
            try {
                WebFetcher.downloadAndSaveToDist(
                        file.getDownloadLink(),
                        downloadPathFile.getAbsolutePath(),
                        file.getFileSize()
                );
                return true;
            } catch (IOException e) {
                loggerService.debug("Failed to download file: " + e.getMessage());
                return false;
            }
        });
    }

    @Override
    public CompletableFuture<List<ConfigFileVersionMeta>> checkConfigVersions(List<ConfigService> configServices) {
        return CompletableFuture.supplyAsync(() -> {
            List<String> configServiceBaseNames = configServices.stream()
                    .map(ConfigService::getConfigBaseName).toList();

            Map<String, SemVer> localConfigVer = getConfigVersion(
                    SourceType.FILE_ONLY,
                    configServiceBaseNames,
                    locale
            ).getData();
            Map<String, SemVer> jarConfigVer = getConfigVersion(
                    SourceType.RESOURCE_ONLY,
                    configServiceBaseNames,
                    locale
            ).getData();

            loggerService.debug("Config version check - local (on disk): {0}", localConfigVer);
            loggerService.debug("Config version check - jar  (shipped) : {0}", jarConfigVer);

            List<ConfigFileVersionMeta> metas = new ArrayList<>();
            localConfigVer.forEach((baseName, curVer) -> {
                SemVer jarVer = jarConfigVer.getOrDefault(baseName, SemVer.parse("0.0.0"));
                if (curVer.isLessThan(jarVer)) {
                    metas.add(new ConfigFileVersionMeta(baseName, curVer, jarVer, false));
                } else {
                    metas.add(new ConfigFileVersionMeta(baseName, curVer, jarVer, true));
                }
            });
            return metas;
        });
    }

    private BatchMapResult<String, SemVer> getConfigVersion(SourceType sourceType, List<String> configBaseNames, Locale locale){
        if (CollectionUtil.isEmtpy(configBaseNames)) {
            return BatchMapResult.success(new HashMap<>(), new HashMap<>());
        }

        if(! List.of(SourceType.RESOURCE_ONLY, SourceType.FILE_ONLY).contains(sourceType)) {
            throw new IllegalArgumentException(MessageFormat.format("Unsupported source type: {0}.", sourceType));
        }

        Map<String, SemVer> result = new HashMap<>();
        Map<String, Exception> exceptions = new HashMap<>();
        for(String baseName : configBaseNames) {
            try {
                SemVer version;
                InputStream is;
                if (sourceType == SourceType.RESOURCE_ONLY) {
                    String path = locale != null ?
                            PathUtil.buildResourcePath(baseName, locale.getLanguage() + ".yml") :
                            PathUtil.buildResourcePath(baseName, ".yml");
                    URL resource = storage.getResource(path);
                    if (resource == null) {
                        throw new FileNotFoundException("Resource not found: " + path);
                    }
                    is = resource.openStream();
                } else if (sourceType == SourceType.FILE_ONLY) {
                    File file = new File(storage.getDefaultFolder(), baseName + ".yml");
                    is = new FileInputStream(file);
                } else {
                    throw new IllegalArgumentException("Unsupported source type: " + sourceType);
                }
                String versionValue = storage.gerResourceAccessor().sniffConfigContext(is, "config-version");
                version = SemVer.parse(StringUtil.isBlank(versionValue) ? "0.0.0" : versionValue);
                result.put(baseName, version);
            } catch (IOException e) {
                exceptions.put(baseName, e);
            }
        }

        return BatchMapResult.success(result, exceptions);
    }

}
