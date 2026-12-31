package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.velochatx.domain.broadcast.BroadcastService;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialRepository;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialService;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialServiceImpl;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteSecretCodec;
import cn.nitrowater.velochatx.domain.remote.queue.JdbcRemoteResultOutbox;
import cn.nitrowater.velochatx.domain.remote.rpc.handler.RemoteAnnounceService;
import cn.nitrowater.velochatx.domain.remote.rpc.handler.RemoteStatusService;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcRegistry;
import cn.nitrowater.velochatx.domain.remote.transport.HttpRemoteTransport;
import cn.nitrowater.velochatx.domain.shared.Initializable;
import cn.nitrowater.velochatx.domain.shared.Startable;
import cn.nitrowater.velochatx.domain.shared.VeloChatXSystemMessage;
import cn.nitrowater.waterapi.domain.infra.io.database.Database;
import cn.nitrowater.waterapi.domain.kernel.application.KernelConfigUpdateEvent;
import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.domain.shared.config.Config;
import cn.nitrowater.waterapi.domain.shared.service.EventListener;

import java.io.File;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.function.Function;
import java.util.function.IntSupplier;

/**
 * Composition unit for the remote platform entry.
 * <p>
 * Owns the wiring of {@code config.yml}'s {@code remote} section, the AES-GCM credential codec
 * and repository, the persistent result outbox, the HTTP/SSE command channel, and the
 * {@link RemoteClient}. Remote registers the instance with NitroWater (identity and heartbeat)
 * and exposes explicit capabilities: a minimal read-only {@code status} snapshot (online player
 * count and versions) and an {@code announce} action that delivers through the shared
 * broadcast service. Keeping this here means the plugin composition root only has to call
 * {@code init()/start()/stop()/close()} on one module instead of knowing every remote
 * collaborator.
 * </p>
 * <p>
 * The constructor only captures dependencies. All component creation and resource
 * initialization happens in {@link #init()}, after every domain service has been
 * initialized.
 * </p>
 *
 * @author Danburen
 * @since 3.0.0
 */
public final class RemoteModule implements Initializable, Startable, AutoCloseable,
        EventListener<KernelConfigUpdateEvent> {

    private final Database database;
    private final File dataFolder;
    private final Config mainConfig;
    private final LoggerService loggerService;
    private final IntSupplier onlinePlayerCount;
    private final BroadcastService broadcastService;
    private final Function<VeloChatXSystemMessage, String> messageRenderer;
    private final String pluginVersion;
    private final String proxyVersion;

    private RemoteCredentialServiceImpl credentialService;
    private RemoteClient client;

    public RemoteModule(Database database,
                        File dataFolder,
                        Config mainConfig,
                        LoggerService loggerService,
                        IntSupplier onlinePlayerCount,
                        BroadcastService broadcastService,
                        Function<VeloChatXSystemMessage, String> messageRenderer,
                        String pluginVersion,
                        String proxyVersion) {
        this.database = database;
        this.dataFolder = dataFolder;
        this.mainConfig = mainConfig;
        this.loggerService = loggerService;
        this.onlinePlayerCount = onlinePlayerCount;
        this.broadcastService = broadcastService;
        this.messageRenderer = messageRenderer;
        this.pluginVersion = pluginVersion;
        this.proxyVersion = proxyVersion;
    }

    /**
     * Test seam with already-initialized collaborators; production wiring goes through
     * {@link #RemoteModule(Database, File, Config, LoggerService, IntSupplier, BroadcastService, Function, String, String)}
     * and {@link #init()}.
     */
    RemoteModule(Database database,
                 File dataFolder,
                 Config mainConfig,
                 LoggerService loggerService,
                 IntSupplier onlinePlayerCount,
                 BroadcastService broadcastService,
                 Function<VeloChatXSystemMessage, String> messageRenderer,
                 String pluginVersion,
                 String proxyVersion,
                 RemoteCredentialServiceImpl credentialService,
                 RemoteClient client) {
        this(database, dataFolder, mainConfig, loggerService, onlinePlayerCount,
                broadcastService, messageRenderer, pluginVersion, proxyVersion);
        this.credentialService = credentialService;
        this.client = client;
    }

    @Override
    public void init() {
        RemoteSecretCodec secretCodec = createSecretCodec();
        RemoteCredentialServiceImpl credentials = new RemoteCredentialServiceImpl(
                mainConfig, new RemoteCredentialRepository(database), secretCodec);
        credentials.init();
        this.credentialService = credentials;

        RpcRegistry rpcRegistry = new RpcRegistry(
                new RemoteStatusService(onlinePlayerCount, pluginVersion, proxyVersion),
                new RemoteAnnounceService(broadcastService));

        this.client = new RemoteClient(
                credentialService,
                new HttpRemoteTransport(credentialService::endpoint,
                        credentialService::apiKey, credentialService.tlsVerify()),
                new JdbcRemoteResultOutbox(database),
                rpcRegistry,
                loggerService,
                pluginVersion,
                proxyVersion,
                messageRenderer);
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
    public void onEvent(KernelConfigUpdateEvent event) {
        if (credentialService == null || event == null) {
            return;
        }
        boolean wasEnabled = credentialService.enabled();
        String previousEndpoint = credentialService.endpoint();
        credentialService.updateConfig(event.getConfig());
        if (client == null) {
            return;
        }
        boolean enabled = credentialService.enabled();
        if (!enabled) {
            if (client.isRunning()) {
                client.pause();
            }
            return;
        }
        if (!wasEnabled) {
            client.start();
            return;
        }
        // Endpoint changes only reconnect when the client was running; a manual disconnect
        // must not be undone by an unrelated config reload.
        if (!previousEndpoint.equals(credentialService.endpoint()) && client.isRunning()) {
            client.pause();
            client.start();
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
}
