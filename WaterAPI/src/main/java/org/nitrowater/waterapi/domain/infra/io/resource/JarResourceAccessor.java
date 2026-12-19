package org.nitrowater.waterapi.domain.infra.io.resource;

import org.jetbrains.annotations.Nullable;

import java.io.*;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.CodeSource;
import java.security.ProtectionDomain;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class JarResourceAccessor implements ResourceAccessor{
    private final ClassLoader classLoader;
    private static final Map<String, Pattern> PATTERN_CACHE = new ConcurrentHashMap<>();


    public JarResourceAccessor(ClassLoader classLoader) {
        this.classLoader = classLoader;
    }

    @Override
    public boolean isResourceExists(String resourcePath) {
        return classLoader.getResource(resourcePath) != null;
    }

    @Override
    public String getJarPath() {
        try {
            ProtectionDomain domain = this.getClass().getProtectionDomain();
            CodeSource source = domain.getCodeSource();
            URL location = source.getLocation();
            File jarFile = new File(location.toURI());
            File jarDir = jarFile.getParentFile();
            return jarDir.getAbsolutePath();
        } catch (URISyntaxException e) {
            return null;
        }
    }

    @Override
    public URL getResourceAsUrl(String source) {
        return classLoader.getResource(source);
    }

    @Override
    public @Nullable String sniffConfigContext(InputStream is, String key) throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            int linesRead = 0;
            final int MAX_LINES = 50;  // maximum number of lines to read to find the config-version
            while ((line = reader.readLine()) != null && linesRead < MAX_LINES) {
                linesRead++;
                line = line.trim();

                if (line.isEmpty() || line.startsWith("#")) continue;

                Matcher matcher = getPattern(key).matcher(line);
                if (matcher.find()) {
                    return matcher.group(1).trim();
                }
            }
        }
        return null;
    }

    private static Pattern getPattern(String prefix) {
        return PATTERN_CACHE.computeIfAbsent(prefix, key -> {
            String escapedPrefix = Pattern.quote(key);
            return Pattern.compile(escapedPrefix + "\\s*[=:]\\s*[\"']?([^\"'\\r\\n]+)");
        });
    }

}
