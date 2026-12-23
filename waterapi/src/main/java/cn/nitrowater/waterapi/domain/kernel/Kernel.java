package cn.nitrowater.waterapi.domain.kernel;

import cn.nitrowater.waterapi.domain.kernel.services.*;
import lombok.Getter;
import cn.nitrowater.waterapi.domain.banner.BannerContext;
import cn.nitrowater.waterapi.domain.banner.BannerService;
import cn.nitrowater.waterapi.domain.banner.ConsoleBannerService;
import cn.nitrowater.waterapi.domain.command.CommandManager;
import cn.nitrowater.waterapi.domain.command.ConfigCommandHandler;
import cn.nitrowater.waterapi.domain.command.ReloadCommandHandler;
import cn.nitrowater.waterapi.domain.config.application.ConfigService;
import cn.nitrowater.waterapi.domain.config.application.ConfigManager;
import cn.nitrowater.waterapi.domain.config.application.ConfigUpdateResult;
import cn.nitrowater.waterapi.domain.config.audit.ConfigNote;
import cn.nitrowater.waterapi.domain.config.migration.MigrationResult;
import cn.nitrowater.waterapi.domain.config.schema.SchemaViolation;
import cn.nitrowater.waterapi.domain.shared.common.KernelMessage;
import cn.nitrowater.waterapi.domain.shared.config.Config;
import cn.nitrowater.waterapi.domain.shared.permission.PermissionBuilder;
import cn.nitrowater.waterapi.domain.shared.config.YamlConfigParser;
import cn.nitrowater.waterapi.domain.shared.config.PropertiesConfigParser;
import cn.nitrowater.waterapi.domain.infra.io.file.FileExtension;
import cn.nitrowater.waterapi.domain.infra.io.file.FileSystemAccessor;
import cn.nitrowater.waterapi.domain.infra.io.resource.JarResourceAccessor;
import cn.nitrowater.waterapi.domain.shared.service.EventListener;
import cn.nitrowater.waterapi.domain.shared.service.Event;
import cn.nitrowater.waterapi.domain.spi.CommandRegistrar;
import cn.nitrowater.waterapi.domain.spi.ConsoleOutput;
import cn.nitrowater.waterapi.domain.kernel.application.BannerContextProvider;
import cn.nitrowater.waterapi.domain.kernel.application.KernelConfigUpdateEvent;
import cn.nitrowater.waterapi.domain.kernel.services.meta.ConfigDiffMeta;
import cn.nitrowater.waterapi.domain.logger.JavaLoggerServiceImpl;
import cn.nitrowater.waterapi.domain.logger.JulLoggerBackend;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.domain.spi.LoggerBackend;
import cn.nitrowater.waterapi.domain.infra.io.Storage;
import cn.nitrowater.waterapi.domain.logger.MessageLoggerService;
import cn.nitrowater.waterapi.domain.logger.MessageLoggerServiceImpl;
import cn.nitrowater.waterapi.domain.message.MessageService;
import cn.nitrowater.waterapi.domain.message.MessageServiceImpl;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderService;
import cn.nitrowater.waterapi.domain.placeholder.PlaceholderServiceImpl;
import cn.nitrowater.waterapi.plugin.Plugin;
import cn.nitrowater.waterapi.plugin.PluginContext;
import cn.nitrowater.waterapi.plugin.PluginMeta;
import cn.nitrowater.waterapi.utils.PathUtil;
import cn.nitrowater.waterapi.utils.diff.ConfigDiff;

import java.io.File;
import java.io.IOException;
import java.util.*;
import java.util.function.Supplier;

public class Kernel implements KernelEventHandler {


    @Getter
    private PluginContext pluginContext;
    @Getter
    private Storage storage;
    @Getter
    private LoggerService loggerService;
    @Getter
    private PluginConfigService pluginConfigService;
    @Getter
    private BannerService bannerService;
    @Getter
    private PluginMessageService pluginMessageService;
    @Getter
    private MessageLoggerService messageLoggerService;
    @Getter
    private MessageService messageService;
    @Getter
    private PlaceholderService placeholderService;

    private final Plugin plugin;
    private final EventBus eventBus;
    private Config kernelConfig;
    /** Explicit logger backend override, resolved before {@link #enable()}. */
    private LoggerBackend loggerBackend;
    /** Explicit console output override, resolved before {@link #enable()}. */
    private ConsoleOutput consoleOutput;
    private ConfigLoader yamlConfigLoader;
    private ConfigLoader propertiesConfigLoader;
    private UpdateService updateService;
    private UpdateManager updateManager;
    private CommandManager commandManager;
    private final List<Runnable> reloadHooks = new ArrayList<>();
    /** "Config needs attention" checks, aggregated by {@link #checkConfigContent()}. */
    private final List<Supplier<List<ConfigNote>>> configChecks = new ArrayList<>();

    private ConfigManager configManager;

    /** Whether config.yml was missing before {@link #enable()} created it. */
    @Getter
    private boolean firstLaunch;

    private boolean isDisabled;

    public Kernel(final Plugin plugin) {
        this.plugin = plugin;
        this.eventBus = new EventBus();
    }

    public void enable() {
        loadPluginContext();
        if (isDisabled) return;
        // Record before plugin config loading extracts the shipped default config.yml.
        this.firstLaunch = !PathUtil.fileExists(storage.getDefaultFolder(), "config.yml");
        placeholderService = new PlaceholderServiceImpl();
        bannerService = new ConsoleBannerService(loggerService, storage, consoleOutput);
        this.yamlConfigLoader = new FileConfigLoader(
                loggerService,
                new YamlConfigParser(),
                storage,
                plugin.getDataFolder()
        );
        this.propertiesConfigLoader = new FileConfigLoader(
                loggerService,
                new PropertiesConfigParser(),
                storage,
                plugin.getDataFolder()
        );

        pluginConfigService = new PluginConfigServiceImpl(
                yamlConfigLoader,
                loggerService,
                this
        );
        if (isDisabled) return;

        if (!pluginConfigService.getConfigData().getBoolean("enable", true)) {
            if (loggerService != null) {
                loggerService.warning("Plugin is disabled");
            }
            this.disable();
            return;
        }
        this.kernelConfig = new Config(this.pluginConfigService.getConfigData());
        // must run after pluginConfigService is initialized.
        bannerService.showBanner(pluginContext.getPluginName(), getBannerContext());
        // debug level
        loggerService.setDebugMode(pluginConfigService.getConfigData().getBoolean("debug", false));
        loggerService.debug("Debug mode enabled");
        LocaleConfig localeConfig = pluginConfigService.getLocaleConfig();
        pluginMessageService = new PluginMessageServiceImpl(
                loggerService,
                localeConfig,
                propertiesConfigLoader,
                this
        );
        // Config file lifecycle management (registration order = reload/update order)
        this.configManager = new ConfigManager(
                storage,
                loggerService,
                pluginMessageService,
                () -> pluginConfigService == null ? null : pluginConfigService.getLocaleConfig()
        );
        if (isDisabled) return;
        messageService = new MessageServiceImpl(
                loggerService,
                localeConfig,
                yamlConfigLoader,
                this
        );

        configManager.registerAll(messageService, pluginConfigService);

        messageLoggerService = new MessageLoggerServiceImpl(
                loggerService,
                pluginMessageService,
                placeholderService
        );
        // Update Service
        updateService = new UpdateServiceImpl(
                loggerService,
                storage,
                pluginConfigService.getLocaleConfig().getLocale()
        );
        this.updateManager = new UpdateManager(
                updateService,
                loggerService,
                messageLoggerService,
                pluginContext,
                PathUtil.getJarPath(plugin.getClass()),
                () -> this.kernelConfig,
                () -> configManager == null ? List.of() : configManager.managed(),
                () -> configDiffs("all")
        );
        registerConfigChecks();
        messageLoggerService.auto(KernelMessage.INIT_CONFIG_FILES_LOAD_MESSAGE);
    }

    @Override
    public void handlePluginError() {
        this.clearCacheAnsShutDown();
        plugin.onAbortError();
    }

    @Override
    public void skipPlayerMessageLoad() {
        this.messageService = null;
    }

    @Override
    public void handleKernelConfigUpdate() {
        this.kernelConfig = new Config(this.pluginConfigService.getConfigData());
        if (loggerService != null) {
            loggerService.setDebugMode(pluginConfigService.getConfigData().getBoolean("debug", false));
        }
        this.publish(new KernelConfigUpdateEvent(this.kernelConfig));
    }

    /**
     * Override the platform logger backend used by this kernel.
     * <p>Must be called before {@link #enable()}; when unset, the plugin's
     * {@link Plugin#createLoggerBackend()} hook is used and finally a JUL fallback.</p>
     *
     * @param loggerBackend platform logger backend, or {@code null} to use the plugin hook
     */
    public void setLoggerBackend(LoggerBackend loggerBackend) {
        this.loggerBackend = loggerBackend;
    }

    /**
     * Override the console output used for prefixless lines such as the startup banner.
     * <p>Must be called before {@link #enable()}; when unset, the plugin's
     * {@link Plugin#createConsoleOutput()} hook is used and the banner falls back to the logger
     * when no console output is provided.</p>
     *
     * @param consoleOutput console output, or {@code null} to use the plugin hook
     */
    public void setConsoleOutput(ConsoleOutput consoleOutput) {
        this.consoleOutput = consoleOutput;
    }

    /**
     * Disable this kernel
     */
    public void disable() {
        if(isDisabled) return;
        // Mark as disabled before notifying the plugin: plugin.disable() delegates
        // back to kernel.disable(), so the guard must be set first to avoid recursion.
        isDisabled = true;
        this.clearCacheAnsShutDown();
        plugin.disable();
    }

    /**
     * Whether the kernel has been disabled (via config or a fatal error).
     *
     * @return true when disabled
     */
    public boolean isDisabled() {
        return isDisabled;
    }

    /**
     * Get config loader by file extension
     * @param fileExtension  {@link FileExtension} ext
     * @return  {@link ConfigLoader} config loader
     */
    public ConfigLoader getConfigLoader(FileExtension fileExtension) {
        return switch (fileExtension) {
            case YML -> yamlConfigLoader;
            case PROPERTIES -> propertiesConfigLoader;
            default -> throw new IllegalArgumentException("Unsupported file extension: " + fileExtension);
        };
    }

    /**
     * Register a config service, kernel will handle the config service life circle.
     * @param configService {@link ConfigService}
     */
    public void registerConfigService(final ConfigService configService) {
        if (configManager != null) {
            configManager.register(configService);
        }
    }

    /**
     * Reload every managed config file.
     * <p>Reloading the main config also publishes a {@link KernelConfigUpdateEvent}, which
     * refreshes the services that consume it.</p>
     *
     * @throws IOException if any config file cannot be reloaded
     */
    public void reloadConfigServices() throws IOException {
        configManager.reloadAll();
    }

    /**
     * Register a hook that runs after every managed config has been reloaded by
     * {@link #reloadAll()}. Use it to re-schedule tasks that read config values (e.g. the
     * broadcast interval), which otherwise only take effect after a restart.
     *
     * @param hook reload hook (ignored when {@code null})
     */
    public void registerReloadHook(Runnable hook) {
        if (hook != null) {
            reloadHooks.add(hook);
        }
    }

    /**
     * Reload every managed config file and then run the plugin-registered reload hooks.
     * <p>The main config reload publishes a {@link KernelConfigUpdateEvent} first, so services
     * already see the new values when the hooks run. A failing hook is logged and does not
     * abort the remaining hooks.</p>
     *
     * @throws IOException if any config file cannot be reloaded
     */
    public void reloadAll() throws IOException {
        reloadConfigServices();
        runReloadHooks();
    }

    private void runReloadHooks() {
        for (Runnable hook : reloadHooks) {
            try {
                hook.run();
            } catch (RuntimeException e) {
                if (loggerService != null) {
                    loggerService.warning("Reload hook failed: " + e.getMessage());
                }
            }
        }
    }

    /**
     * Reload a single managed config file by its base name.
     *
     * @param baseName config file base name, e.g. {@code config}, {@code broadcast}, {@code message}
     * @return {@code true} when a matching config file was reloaded, {@code false} if unknown
     * @throws IOException if the file cannot be reloaded
     */
    public boolean reloadConfigService(String baseName) throws IOException {
        return configManager.reload(baseName);
    }

    /**
     * Self-update a single config file: add keys the user is missing, preserving comments and
     * user values. The original file is backed up.
     *
     * @param baseName config file base name, e.g. {@code config}, {@code broadcast}
     * @return applied key diffs and whether the file changed; {@code changed=false} when
     *         already up to date or the name is unknown
     * @throws IOException when the file cannot be read or written
     */
    public ConfigUpdateResult supplementConfig(String baseName) throws IOException {
        return configManager.supplement(baseName);
    }

    /**
     * Self-update every updatable config file.
     *
     * @return applied key diffs across all files and whether anything changed
     * @throws IOException when a file cannot be read or written
     */
    public ConfigUpdateResult supplementAllConfigs() throws IOException {
        return configManager.supplementAll();
    }

    /**
     * Run the registered config migrations for one file, or for every file that has any.
     * Comment-preserving; {@code dryRun} only previews. Reloads after a successful write.
     *
     * @param baseName config file base name, or {@code all} for every registered migration set
     * @param dryRun   when {@code true}, nothing is written and no reload happens
     * @return migration results (one per checked file)
     * @throws IOException when a file cannot be read or written
     */
    public List<MigrationResult> migrateConfigs(String baseName, boolean dryRun) throws IOException {
        if (configManager == null) {
            return List.of();
        }
        if ("all".equalsIgnoreCase(baseName)) {
            return configManager.migrateAll(dryRun);
        }
        return List.of(configManager.migrate(baseName, dryRun));
    }

    /**
     * Whether a config file with the given base name is managed by the kernel.
     *
     * @param baseName config file base name
     * @return {@code true} when a matching config file is registered
     */
    public boolean hasConfigService(String baseName) {
        return configManager != null && configManager.find(baseName).isPresent();
    }

    /**
     * Key-level diffs between the on-disk config file(s) and the shipped defaults.
     *
     * @param baseName config file base name, or {@code all}/{@code null} for every managed file
     * @return diffs per config file
     */
    public List<ConfigDiffMeta> configDiffs(String baseName) {
        List<ConfigService> services = (baseName == null || "all".equalsIgnoreCase(baseName))
                ? configManager.managed()
                : configManager.find(baseName).map(List::of).orElse(List.of());
        return configManager.diffOnDisk(services);
    }

    /**
     * Initialise the command manager. It owns the plugin's command identity and the generic
     * config command ({@code config reload|update|diff|migration}) plus the full {@code reload} command;
     * the permission node is supplied by
     * the plugin because permission conventions differ per platform.
     *
     * @param registrar       platform command registrar
     * @param commandName     primary command name
     * @param commandAliases  command aliases
     * @param adminPermission permission required by the generic subcommands
     * @return the created {@link CommandManager}
     */
    public CommandManager initCommandManager(CommandRegistrar registrar, String commandName,
                                             List<String> commandAliases, String adminPermission) {
        CommandManager manager = new CommandManager(this, registrar, commandName, commandAliases);
        ConfigCommandHandler handler = new ConfigCommandHandler(this);
        // Derive the sub-nodes from the injected admin node via the permission tree instead
        // of string concatenation, keeping the same "any-of" order as before.
        PermissionBuilder adminTree = PermissionBuilder.base(adminPermission);
        // Single generic subcommand: /<cmd> config <reload|update|diff|migration> [name|all]
        // Any-of nodes: "<admin>.config" first, then the bare admin group node.
        manager.registerGeneric("config",
                List.of(adminTree.node("config").build(), adminTree.build()), handler);
        // Full plugin reload: all configs + plugin-registered reload hooks.
        manager.registerGeneric("reload",
                List.of(adminTree.node("reload").build(), adminTree.build()),
                new ReloadCommandHandler(this));
        this.commandManager = manager;
        return manager;
    }

    /**
     * @return the command manager, or {@code null} when commands have not been initialised yet
     */
    public CommandManager getCommandManager() {
        return commandManager;
    }

    /**
     * Report config problems as one aggregated "config needs attention" block: a header followed
     * by one indented line per note, each with its remedy command. Call after the config services
     * and command manager are ready. New checks can be appended via
     * {@link #registerConfigCheck(Supplier)}.
     */
    public void checkConfigContent() {
        List<ConfigNote> notes = new ArrayList<>();
        for (Supplier<List<ConfigNote>> check : configChecks) {
            try {
                List<ConfigNote> produced = check.get();
                if (produced != null && !produced.isEmpty()) {
                    notes.addAll(produced);
                }
            } catch (RuntimeException e) {
                loggerService.debug("Config check failed: " + e);
            }
        }
        if (notes.isEmpty()) {
            loggerService.debug(getPluginMessage(KernelMessage.CONFIG_OK));
            return;
        }
        loggerService.warning(getPluginMessage(KernelMessage.CONFIG_ATTENTION_HEADER,
                pluginContext.getPluginName()));
        for (String line : ConfigNote.renderLines(notes)) {
            loggerService.warning(line);
        }
    }

    /**
     * Register a "config needs attention" check. Each check returns zero or more
     * {@link ConfigNote}s; the presentation is handled centrally.
     *
     * @param check the check (may be {@code null}, which is ignored)
     */
    public void registerConfigCheck(Supplier<List<ConfigNote>> check) {
        if (check != null) {
            configChecks.add(check);
        }
    }

    /** Command label for hints, e.g. {@code /velochatx} (falls back before commands are ready). */
    private String commandLabel() {
        return commandManager == null ? "/" + pluginContext.getPluginName() : commandManager.getCommandLabel();
    }

    /** Resolve a kernel message in the server locale, falling back to the key. */
    private String getPluginMessage(KernelMessage key, Object... args) {
        if (messageLoggerService == null || messageLoggerService.getPluginMessageService() == null) {
            return key.getKey();
        }
        return messageLoggerService.getPluginMessageService().getPluginMessage(key.getKey(), args);
    }

    /** Register the built-in "config needs attention" checks (order = display order). */
    private void registerConfigChecks() {
        // Version lag + missing keys + pending migrations, merged per file so one upgrade
        // yields one line and one remedy (config update runs migrations before supplementing).
        registerConfigCheck(() -> {
            List<MigrationResult> pending = new ArrayList<>();
            if (configManager != null) {
                for (ConfigService service : configManager.managed()) {
                    try {
                        // migrate(baseName, true) returns none immediately for unregistered files.
                        MigrationResult result = configManager.migrate(service.getConfigBaseName(), true);
                        if (result.hasChanges()) {
                            pending.add(result);
                        }
                    } catch (IOException e) {
                        loggerService.debug("Config migration check failed: " + e);
                    }
                }
            }
            return updateManager.attentionNotes(commandLabel(), pending);
        });
        registerConfigCheck(() -> {
            int issues = schemaViolations(null).size();
            return issues == 0 ? List.of()
                    : List.of(new ConfigNote(getPluginMessage(KernelMessage.CONFIG_SCHEMA_VIOLATIONS, issues),
                            commandLabel() + " config update"));
        });
    }

    /**
     * @return the config file lifecycle manager (registration, reload, self-update,
     *         dynamic-path whitelist), or {@code null} before the kernel has been enabled
     */
    public ConfigManager getConfigManager() {
        return configManager;
    }

    /**
     * Item-schema violations of the user-owned dynamic collections in the loaded config.
     *
     * @param baseName restrict to a single config file, or {@code null}/{@code all} for every file
     * @return violations, empty when none; never {@code null}
     */
    public List<SchemaViolation> schemaViolations(String baseName) {
        return configManager == null ? List.of() : configManager.schemaViolations(baseName);
    }

    /**
     * Load plugin context and initialization basic services like {@link Storage}, {@link LoggerService}
     */
    private void loadPluginContext() {
        PluginMetaLoader loader = new PluginMetaLoader();
        try {
            PluginMeta meta = loader.load(plugin.getClass().getClassLoader());
            pluginContext = new PluginContext(
                    meta,
                    new File(
                            PathUtil.getJarPath(plugin.getClass()) + File.separator + meta.getName()
                    )
            );
        } catch (Exception e) {
            handlePluginError();
        }
        // inject basic service and infra
        this.storage = new Storage(
                new FileSystemAccessor(),
                new JarResourceAccessor(plugin.getClass().getClassLoader()),
                plugin.getDataFolder()
        );
        // Resolve lazily after platform injection: Kernel override > plugin adapter > JUL fallback.
        LoggerBackend backend = this.loggerBackend;
        if (backend == null) {
            backend = plugin.createLoggerBackend();
        }
        if (backend == null) {
            backend = new JulLoggerBackend(this.pluginContext.getMeta().getName());
        }
        loggerService = new JavaLoggerServiceImpl(backend);
        if (this.consoleOutput == null) {
            this.consoleOutput = plugin.createConsoleOutput();
        }
    }

    /**
     * Checking update for plugin, config files...
     */
    public void checkUpdate() {
        if (updateManager != null) {
            updateManager.check(commandManager.getCommandLabel());
        }
    }

    /**
     * Return current locale
     * @return {@link Locale} locale
     */
    public Locale getLocale() {
        return pluginConfigService.getLocaleConfig().getLocale();
    }

    /**
     * Return plugin info from the plugin metadata loaded from {@code plugin.yml}.
     *
     * @param key info key, support: name, version, author, description
     * @return      plugin info value, empty string if the key is missing
     */
    public String getPluginInfo(String key){
        PluginMeta meta = pluginContext == null ? null : pluginContext.getMeta();
        if (meta == null) {
            return "";
        }
        return switch (key) {
            case "name" -> meta.getName() == null ? "" : meta.getName();
            case "version" -> meta.getVersion() == null ? "" : meta.getVersion();
            case "author" -> meta.getAuthor() == null ? "" : meta.getAuthor();
            case "description" -> meta.getDescription() == null ? "" : meta.getDescription();
            default -> "";
        };
    }

    /**
     * Directory that contains the plugin jar (the server's {@code plugins} folder).
     * <p>Downloaded updates are placed here so they sit next to the running jar.</p>
     *
     * @return the plugin jar's parent directory
     */
    public File getPluginFolder() {
        return PathUtil.getJarPath(plugin.getClass());
    }

    private BannerContext getBannerContext() {
        return BannerContextProvider.builder()
                .author(getPluginInfo("author"))
                .version(getPluginInfo("version"))
                .pluginName(getPluginInfo("name"))
                .build();
    }

    private void clearCacheAnsShutDown(){
        this.pluginConfigService = null;
        this.pluginMessageService = null;
        this.messageLoggerService = null;
        this.loggerService = null;
        this.storage = null;
        this.bannerService = null;
        this.updateService = null;
        if (configManager != null) {
            configManager.clear();
        }
        this.commandManager = null;
        this.reloadHooks.clear();
    }

    /**
     * Subscribe a listener
     * @param eventType     event
     * @param listener      {@link EventListener} listener
     * @param <T>           type of {@link Event}
     * @see EventBus#subscribe(Class, EventListener)
     */
    public <T extends Event> void registerListener(Class<T> eventType, EventListener<T> listener) {
        eventBus.subscribe(eventType, listener);
    }

    /**
     * Subscribe several listeners to an event type.
     *
     * @param eventType event type
     * @param listeners listeners (ignored when {@code null})
     * @param <T>       type of {@link Event}
     */
    public <T extends Event> void registerListeners(Class<T> eventType, EventListener<T>... listeners) {
        if (listeners == null) {
            return;
        }
        Arrays.stream(listeners).forEach(listener -> eventBus.subscribe(eventType, listener));
    }

    /**
     * Register several config services at once.
     *
     * @param configServices config services (ignored when {@code null})
     */
    public void registerConfigServices(ConfigService... configServices) {
        if (configManager == null || (configServices == null)) {
            return;
        }
        configManager.registerAll(configServices);
    }

    /**
     * Unsubscribe a listener
     * @param eventType     event
     * @param listener      {@link EventListener} listener
     * @param <T>           type of {@link Event}
     * @see EventBus#unsubscribe(Class, EventListener)
     */
    public <T extends Event> void unregisterListener(Class<T> eventType, EventListener<T> listener) {
        eventBus.unsubscribe(eventType, listener);
    }

    /**
     * Publish an event
     * @param event {@link Event} event
     * @param <T>   type of {@link Event}
     */
    public <T extends Event> void publish(T event) {
        eventBus.publish(event);
    }
}

