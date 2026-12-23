package cn.nitrowater.waterapi.domain.banner;

import cn.nitrowater.waterapi.common.AnsiColor;
import cn.nitrowater.waterapi.domain.infra.io.Storage;
import cn.nitrowater.waterapi.domain.logger.JavaLoggerServiceImpl;
import cn.nitrowater.waterapi.domain.logger.JulLoggerBackend;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.domain.spi.ConsoleOutput;
import cn.nitrowater.waterapi.utils.AnsiTextRenderer;
import cn.nitrowater.waterapi.utils.StringUtil;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Console banner service.
 *
 * <p>Preferred: place a {@code banner.txt} under {@code src/main/resources/} (or jar resources root)
 * and use Spring Boot-style placeholders such as {@code ${plugin.name}}, {@code ${plugin.version}},
 * {@code ${plugin.author}} and color placeholders like {@code ${AnsiColor.BRIGHT_GREEN}}. Color
 * declarations persist across lines until another color or {@code DEFAULT}/{@code RESET} appears.</p>
 *
 * <p>Like LuckPerms, the banner is sent to the platform console one visible line at a time through
 * an injected {@link ConsoleOutput} (the platform console sender), so it does not carry the plugin
 * logger prefix while platform console formatting and encoding still apply. When no console output
 * is available it falls back to the standard logging path ({@link LoggerService} and its platform
 * backend). Lines pass through the shared color gate
 * ({@link LoggerService#renderForConsole(String)}) in both paths, never raw {@code System.out}.</p>
 *
 * <p>Fallback: when no banner resource is configured or it has no visible content, a simple
 * single-line identity message is output.</p>
 */
public class ConsoleBannerService implements BannerService {
    private static final String DEFAULT_BANNER_RESOURCE = "banner.txt";
    private static final Pattern ANSI_ESCAPE_PATTERN = Pattern.compile("\\u001B\\[[0-9;]*m");

    private final LoggerService loggerService;
    private final Storage storage;
    private final ConsoleOutput consoleOutput;
    private final String bannerResourcePath;

    /**
     * Creates a banner service that loads {@code banner.txt} from resources.
     *
     * @param loggerService logger used for the color gate and fallback log output
     * @param storage       storage used to access jar resources
     * @param consoleOutput platform console output used for prefixless banner lines
     */
    public ConsoleBannerService(LoggerService loggerService, Storage storage, ConsoleOutput consoleOutput) {
        this(loggerService, storage, consoleOutput, DEFAULT_BANNER_RESOURCE);
    }

    /**
     * Creates a banner service that falls back to the standard logger path.
     *
     * @param loggerService logger used for the color gate and banner log output
     * @param storage       storage used to access jar resources
     */
    public ConsoleBannerService(LoggerService loggerService, Storage storage) {
        this(loggerService, storage, null, DEFAULT_BANNER_RESOURCE);
    }

    /**
     * Creates a banner service with a custom resource path using the logger fallback.
     *
     * @param loggerService      logger used for the color gate and banner log output
     * @param storage            storage used to access jar resources
     * @param bannerResourcePath banner resource path
     */
    public ConsoleBannerService(LoggerService loggerService, Storage storage, String bannerResourcePath) {
        this(loggerService, storage, null, bannerResourcePath);
    }

    /**
     * Creates a banner service with a custom resource path.
     *
     * @param loggerService      logger used for the color gate and fallback log output
     * @param storage            storage used to access jar resources
     * @param consoleOutput      platform console output, or {@code null} to use the logger fallback
     * @param bannerResourcePath banner resource path
     */
    public ConsoleBannerService(LoggerService loggerService, Storage storage, ConsoleOutput consoleOutput,
                                String bannerResourcePath) {
        this.loggerService = loggerService;
        this.storage = storage;
        this.consoleOutput = consoleOutput;
        this.bannerResourcePath = bannerResourcePath;
    }

    /**
     * Legacy constructor.
     *
     * @deprecated Declare {@code banner.txt} under resources (Spring Boot-style placeholders supported)
     *             and use {@link #ConsoleBannerService(LoggerService, Storage)}.
     */
    @Deprecated(since = "2.1.1", forRemoval = false)
    public ConsoleBannerService(BannerTheme theme, AsciiArtStyle fontStyle) {
        this.loggerService = fallbackLoggerService();
        this.storage = null;
        this.consoleOutput = null;
        this.bannerResourcePath = DEFAULT_BANNER_RESOURCE;
    }

    /**
     * Legacy constructor.
     *
     * @deprecated Declare {@code banner.txt} under resources (Spring Boot-style placeholders supported)
     *             and use {@link #ConsoleBannerService(LoggerService, Storage)}.
     */
    @Deprecated(since = "2.1.1", forRemoval = false)
    public ConsoleBannerService(BannerTheme theme) {
        this.loggerService = fallbackLoggerService();
        this.storage = null;
        this.consoleOutput = null;
        this.bannerResourcePath = DEFAULT_BANNER_RESOURCE;
    }

    /**
     * Legacy constructor.
     *
     * @deprecated Declare {@code banner.txt} under resources (Spring Boot-style placeholders supported)
     *             and use {@link #ConsoleBannerService(LoggerService, Storage)}.
     */
    @Deprecated(since = "2.1.1", forRemoval = false)
    public ConsoleBannerService() {
        this.loggerService = fallbackLoggerService();
        this.storage = null;
        this.consoleOutput = null;
        this.bannerResourcePath = DEFAULT_BANNER_RESOURCE;
    }

    /** Legacy constructors still log through the JUL fallback rather than raw {@code System.out}. */
    private static LoggerService fallbackLoggerService() {
        return new JavaLoggerServiceImpl(new JulLoggerBackend("waterapi"));
    }

    @Override
    public void showBanner(String title, BannerContext ctx) {
        List<String> lines = loadBannerLines(ctx);
        if (lines.isEmpty()) {
            String name = ctx != null && !StringUtil.isBlank(ctx.getPluginName()) ? ctx.getPluginName() : title;
            if (!StringUtil.isBlank(name)) {
                StringBuilder fallback = new StringBuilder(name);
                if (ctx != null && !StringUtil.isBlank(ctx.getVersion())) {
                    fallback.append(" v").append(ctx.getVersion());
                }
                if (ctx != null && !StringUtil.isBlank(ctx.getAuthor())) {
                    fallback.append(" by ").append(ctx.getAuthor());
                }
                outputLine(fallback.toString());
            }
            return;
        }
        String activeAnsi = "";
        for (String line : lines) {
            String nextActive = updateActiveAnsi(activeAnsi, line);
            // Pure color declarations / blank lines are not printed, but still update the active color.
            if (stripAnsi(line).trim().isEmpty()) {
                activeAnsi = nextActive;
                continue;
            }
            // Re-apply active color per line and close with RESET; LoggerService handles color gating.
            String output = activeAnsi.isEmpty() ? line : activeAnsi + line;
            if (!activeAnsi.isEmpty() || (line != null && ANSI_ESCAPE_PATTERN.matcher(line).find())) {
                output = output + AnsiColor.RESET.code();
            }
            outputLine(output);
            activeAnsi = nextActive;
        }
    }

    private List<String> loadBannerLines(BannerContext ctx) {
        if (storage == null || StringUtil.isBlank(bannerResourcePath)) {
            return List.of();
        }
        URL resource = storage.getResource(bannerResourcePath);
        if (resource == null) {
            return List.of();
        }
        String name = ctx != null && ctx.getPluginName() != null ? ctx.getPluginName() : "";
        String version = ctx != null && ctx.getVersion() != null ? ctx.getVersion() : "";
        String author = ctx != null && ctx.getAuthor() != null ? ctx.getAuthor() : "";
        Map<String, String> values = new HashMap<>();
        values.put("plugin.name", name);
        values.put("plugin.version", version);
        values.put("plugin.author", author);
        values.put("name", name);
        values.put("version", version);
        values.put("author", author);
        List<String> rawLines = new ArrayList<>();
        boolean hasContent = false;
        try (InputStream is = resource.openStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String rendered = AnsiTextRenderer.render(line, values);
                rawLines.add(rendered);
                if (!stripAnsi(rendered).trim().isEmpty()) {
                    hasContent = true;
                }
            }
        } catch (IOException ignored) {
            return List.of();
        }
        return hasContent ? rawLines : List.of();
    }

    private static String updateActiveAnsi(String activeAnsi, String renderedLine) {
        Matcher matcher = ANSI_ESCAPE_PATTERN.matcher(renderedLine);
        String current = activeAnsi;
        while (matcher.find()) {
            String code = matcher.group();
            if (AnsiColor.RESET.code().equals(code) || AnsiColor.DEFAULT.code().equals(code)) {
                current = "";
            } else {
                current = current + code;
            }
        }
        if (current.length() > 256) { // Keep active state bounded.
            Matcher tail = ANSI_ESCAPE_PATTERN.matcher(current);
            String last = "";
            while (tail.find()) {
                last = tail.group();
            }
            current = last;
        }
        return current;
    }

    private static String stripAnsi(String text) {
        if (text == null || text.isEmpty()) {
            return text;
        }
        return ANSI_ESCAPE_PATTERN.matcher(text).replaceAll("");
    }

    /**
     * Output one banner line to the platform console sender when available, otherwise fall back to
     * the logger. Both paths apply the logger service's shared color gate.
     */
    private void outputLine(String line) {
        if (loggerService == null) {
            return;
        }
        if (consoleOutput != null) {
            consoleOutput.sendLine(loggerService.renderForConsole(line));
            return;
        }
        loggerService.info(line);
    }
}
