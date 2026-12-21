package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.velochatx.domain.remote.audit.RemoteAuditLog;
import cn.nitrowater.velochatx.domain.remote.config.RemoteConfigService;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialRepository;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialService;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialServiceImpl;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteSecretCodec;
import cn.nitrowater.velochatx.domain.remote.queue.RemoteEventQueue;
import cn.nitrowater.velochatx.domain.remote.rpc.RemoteRpcService;
import cn.nitrowater.velochatx.domain.remote.rpc.RemoteRpcServiceImpl;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcRegistry;
import cn.nitrowater.velochatx.domain.remote.transport.JdkRemoteTransport;
import cn.nitrowater.velochatx.domain.shared.Initializable;
import cn.nitrowater.velochatx.domain.shared.Startable;
import cn.nitrowater.velochatx.domain.shared.VeloChatXOperations;
import cn.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import cn.nitrowater.waterapi.domain.infra.io.database.Database;
import cn.nitrowater.waterapi.domain.kernel.ConfigLoader;
import cn.nitrowater.waterapi.domain.kernel.Kernel;
import cn.nitrowater.waterapi.domain.kernel.LocaleConfig;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.domain.shared.config.Config;
import cn.nitrowater.waterapi.domain.shared.service.SchedulerService;

import java.io.File;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.function.Function;

/**
 * Composition unit for remote monitoring.
 * <p>
 * Owns the wiring of {@code remote.yml}, the AES-GCM credential codec and repository,
 * the persistent result outbox, the audit log, the capability-based RPC surface, the
 * HTTP/SSE transport, and the {@link RemoteClient}. Keeping this here means the plugin
 * composition root only has to call {@code init()/start()/stop()/close()} on one module
 * instead of knowing every remote collaborator.
 * </p>
 * <p>
 * The constructor only captures dependencies. All component creation and resource
 * initialization happens in {@link #init()}, after every domain service has been
 * initialized.
 * </p>
 *
 * @author Danburen
 * @since 2.1.1
 */
public final class RemoteModule implements Initializable, Startable, AutoCloseable {

    private final Kernel kernel;
    private final Database database;
    private final File dataFolder;
    private final Config mainConfig;
    private final ConfigLoader configLoader;
    private final LocaleConfig localeConfig;
    private final SchedulerService scheduler;
    private final LoggerService loggerService;
    private final VeloChatXOperations operations;
    private final Function<VeloChatXSystemMessage, String> messageRenderer;
    private final String pluginVersion;
    private final String proxyVersion;

    private RemoteConfigService remoteConfigService;
    private RemoteCredentialService credentialService;
    private RemoteAuditLog auditLog;
    private RemoteClient client;

    public RemoteModule(Kernel kernel,
                        Database database,
                        File dataFolder,
                        Config mainConfig,
                        ConfigLoader configLoader,
                        LocaleConfig localeConfig,
                        SchedulerService scheduler,
                        LoggerService loggerService,
                        VeloChatXOperations operations,
                        Function<VeloChatXSystemMessage, String> messageRenderer,
                        String pluginVersion,
                        String proxyVersion) {
        this.kernel = kernel;
        this.database = database;
        this.dataFolder = dataFolder;
        this.mainConfig = mainConfig;
        this.configLoader = configLoader;
        this.localeConfig = localeConfig;
        this.scheduler = scheduler;
        this.loggerService = loggerService;
        this.operations = operations;
        this.messageRenderer = messageRenderer;
        this.pluginVersion = pluginVersion;
        this.proxyVersion = proxyVersion;
    }

    @Override
    public void init() {
        // remote.yml must be loaded before credentials read endpoint/enabled options.
        this.remoteConfigService = new RemoteConfigService(configLoader, localeConfig, loggerService);
        this.remoteConfigService.init();
        kernel.registerConfigServices(remoteConfigService);

        RemoteSecretCodec secretCodec = createSecretCodec();
        RemoteCredentialServiceImpl credentials = new RemoteCredentialServiceImpl(
                mainConfig, remoteConfigService, new RemoteCredentialRepository(database), secretCodec);
        credentials.init();
        this.credentialService = credentials;

        this.auditLog = new RemoteAuditLog(database);
        this.auditLog.init();

        RemoteRpcService rpcService = new RemoteRpcServiceImpl(
                operations, scheduler, pluginVersion, auditLog);
        RpcRegistry rpcRegistry = new RpcRegistry(rpcService);

        this.client = new RemoteClient(
                credentialService,
                new JdkRemoteTransport(credentialService.endpoint(),
                        credentialService::apiKey, credentialService.tlsVerify()),
                new RemoteEventQueue(database),
                rpcRegistry,
                loggerService,
                rpcService.statusSupplier(),
                pluginVersion,
                proxyVersion,
                messageRenderer,
                auditLog);
        this.client.init();
    }

    private RemoteSecretCodec createSecretCodec() {
        try {
            return new RemoteSecretCodec(dataFolder);
        } catch (Exception e) {
            loggerService.warning("Remote keystore unavailable; stored credentials cannot be decrypted: "
                    + e.getMessage());
            byte[] fallback = new byte[32];
            new SecureRandom().nextBytes(fallback);
            try {
                return new RemoteSecretCodec(fallback);
            } catch (GeneralSecurityException impossible) {
                throw new IllegalStateException("AES unavailable", impossible);
            }
        }
    }

    @Override
    public void start() {
        if (client != null) {
            client.start();
        }
    }

    @Override
    public void stop() {
        if (client != null) {
            client.pause();
        }
    }

    @Override
    public void close() {
        if (client != null) {
            // Flush the outbox while H2 is still open.
            client.stop();
        }
    }

    /**
     * @return the credential service, or {@code null} before {@link #init()}
     */
    public RemoteCredentialService credentialService() {
        return credentialService;
    }

    /**
     * @return the remote client, or {@code null} before {@link #init()}
     */
    public RemoteClient client() {
        return client;
    }

    /**
     * @return the remote config service, or {@code null} before {@link #init()}
     */
    public RemoteConfigService configService() {
        return remoteConfigService;
    }
}
