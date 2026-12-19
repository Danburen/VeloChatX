package org.nitrowater.waterapi.domain.kernel;

import org.nitrowater.waterapi.domain.shared.config.ConfigData;
import org.nitrowater.waterapi.domain.config.application.SourceType;
import org.nitrowater.waterapi.domain.shared.config.ConfigParser;
import org.nitrowater.waterapi.domain.shared.config.FileConfigData;
import org.nitrowater.waterapi.domain.infra.io.Storage;
import org.nitrowater.waterapi.domain.kernel.storage.LocaleResourceExtractor;
import org.nitrowater.waterapi.domain.kernel.storage.ResourceExtractor;
import org.nitrowater.waterapi.domain.logger.LoggerService;
import org.nitrowater.waterapi.utils.CollectionUtil;
import org.nitrowater.waterapi.utils.PathUtil;
import org.nitrowater.waterapi.utils.StringUtil;

import java.io.*;
import java.net.URL;
import java.util.*;
import java.util.regex.Pattern;

public class FileConfigLoader implements ConfigLoader {
    private final LoggerService loggerService;
    private final ConfigParser parser;
    private final Storage storage;
    private final File pluginDataFolder;

    private static final Pattern CONFIG_VERSION_PATTERN =
            Pattern.compile("config-version\\s*[=:]\\s*[\"']?([^\"'\\r\\n]+)");

    public FileConfigLoader(LoggerService loggerService, ConfigParser parser, Storage storage, File pluginDataFolder) {
        this.loggerService = loggerService;
        this.parser = parser;
        this.storage = storage;
        this.pluginDataFolder = pluginDataFolder;
    }

    @Override
    public ConfigData load(ConfigData origin, String baseName, SourceType sourceType) throws IOException {
        String fileName = baseName + "." + parser.getFileExtension().getExt();
        File file = new File(pluginDataFolder, fileName);
        // RESOURCE_ONLY reads from the jar, so the on-disk file is not required.
        if(sourceType != SourceType.RESOURCE_ONLY && ! file.exists()) {
            throw new IOException("Configuration file " + fileName + " does not exist.");
        }

        if(origin == null) {
            throw new IllegalArgumentException("Origin config data getBoolean null.");
        }

        Map<String, Object> newData = new HashMap<>(origin.getData());

        String resourcePath = PathUtil.toResourcePath(fileName);
        newData.putAll(processFileAnsSourceLoad(sourceType, resourcePath, file));
        return new FileConfigData(newData);
    }

    @Override
    public ConfigData load(String baseName, SourceType sourceType) throws IOException {
        String fileName = baseName + "." + parser.getFileExtension().getExt();
        File file = new File(pluginDataFolder, fileName);
        // RESOURCE_ONLY reads from the jar, so the on-disk file is not required.
        if(sourceType != SourceType.RESOURCE_ONLY && ! file.exists()) {
            throw new IOException("Configuration file " + baseName + " does not exist.");
        }

        return new FileConfigData(
                processFileAnsSourceLoad(sourceType, PathUtil.toResourcePath(fileName), file)
        );
    }

    @Override
    public ConfigData load(String baseName, SourceType sourceType, Locale locale) throws IOException {
        File file = new File(pluginDataFolder, baseName + "." + parser.getFileExtension().getExt());
        // RESOURCE_ONLY reads from the jar, so the on-disk file is not required.
        if(sourceType != SourceType.RESOURCE_ONLY && ! file.exists()) {
            throw new IOException("Configuration file " + baseName + " does not exist.");
        }

        return new FileConfigData(
                processFileAnsSourceLoad(sourceType,
                        PathUtil
                                .buildResourcePath(baseName ,
                                        locale.getLanguage() +  "." + parser.getFileExtension().getExt()
                                ),
                        file)
        );
    }

    @Override
    public ConfigData loadAll(SourceType sourceType, String... baseNames) throws IllegalArgumentException {
        List<String> fileNames = resolveFileNames(baseNames);

        if (CollectionUtil.isEmtpy(fileNames)) {
            throw new IllegalArgumentException("Files are empty.");
        }

        return fileNames.stream().map(fileName ->
                        loadBySourceType(
                                new File(pluginDataFolder, fileName),
                                PathUtil.toResourcePath(fileName),
                                sourceType
                        ))
                .filter(Objects::nonNull)
                .map(FileConfigData::new)
                .reduce((first, second) -> (FileConfigData) first.mergeData(second))
                .orElseThrow(() -> new IllegalStateException("No configuration files could be loaded."));

    }

    @Override
    public ConfigData loadOrCreate(String baseName, List<String> languageChain) throws IOException {
        ResourceExtractor extractor = new LocaleResourceExtractor(
                storage,
                languageChain == null ? List.of() : languageChain,
                parser.getFileExtension()
        );
        // Create the file from the shipped default resource on first run, then read it.
        extractor.extractResourceToDefault(baseName);
        return load(baseName, SourceType.FILE_ONLY);
    }

    private Map<String, Object> processFileAnsSourceLoad(SourceType sourceType, String resourcePath, File file) throws IOException {
        Map<String, Object> data;
        data = switch (sourceType) {
            case FILE_ONLY -> loadFile(file);
            case RESOURCE_ONLY -> loadResource(resourcePath);
            case BOTH_FILE_AND_RESOURCE -> {
                data = loadFile(file);
                data.putAll(loadResource(resourcePath));
                yield data;
            }
            case DEFAULT_FFRF -> {
                try {
                    yield loadFile(file);
                } catch (IOException e) {
                    loggerService.debug("Failed to load file {0}, fallback trying resource load.", resourcePath);
                    yield  loadResource(resourcePath);
                }

            }
        };
        return data;
    }

    private Map<String, Object> loadBySourceType(File file, String resourcePath, SourceType sourceType) {
        try {
            return switch (sourceType) {
                case FILE_ONLY -> {
                    if (!file.exists()) {
                        loggerService.debug("File not found: {0}", file.getName());
                        yield null;
                    }
                    yield loadFile(file);
                }
                case RESOURCE_ONLY -> loadResource(resourcePath);
                case BOTH_FILE_AND_RESOURCE -> {
                    if (!file.exists()) {
                        loggerService.debug("File not found, skip file part: {0}", file.getName());
                        yield loadResource(resourcePath);
                    }
                    Map<String, Object> data = loadFile(file);
                    data.putAll(loadResource(resourcePath));
                    yield data;
                }
                case DEFAULT_FFRF -> {
                    if (file.exists()) {
                        yield loadFile(file);
                    }
                    loggerService.debug("Failed to load file {0}, fallback trying resource load.", resourcePath);
                    yield loadResource(resourcePath);
                }
            };
        } catch (IOException e) {
            loggerService.debug("Failed to load configuration: {0}. Error: {1}", resourcePath, e.getMessage());
            return null;
        }
    }

    private Map<String, Object> loadFile(File file) throws IOException {
        if(file == null ||  !file.exists()){
            throw new IllegalArgumentException("File not found. ");
        }
        return parser.parse(storage.readFile(file));
    }

    private Map<String, Object> loadResource(String fileName) throws IOException {
        if(StringUtil.isBlank(fileName)){
            loggerService.warning("File name getBoolean blank, returning empty map.");
            return new HashMap<>();
        }
        URL resource = storage.getResource(fileName);
        if (resource == null) {
            throw new FileNotFoundException("Resource not found in jar: " + fileName);
        }
        try(InputStream is = resource.openStream()){
            return parser.parse(is);
        }
    }

    private List<String> resolveFileNames(String... baseNames) {
        return Arrays.stream(baseNames)
                .map(baseName -> baseName + "." + parser.getFileExtension().getExt())
                .distinct()
                .toList();
    }
}
