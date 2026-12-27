package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.velochatx.domain.remote.credential.RemoteCredentialServiceImpl;
import cn.nitrowater.velochatx.domain.remote.credential.RemoteSecretCodec;
import cn.nitrowater.velochatx.domain.remote.rpc.RpcRegistry;
import cn.nitrowater.waterapi.domain.kernel.application.KernelConfigUpdateEvent;
import cn.nitrowater.waterapi.domain.shared.config.Config;
import cn.nitrowater.waterapi.domain.shared.config.FileConfigData;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Guards how {@code config.yml} reload applies {@code remote.enable} / {@code remote.endpoint}. */
class RemoteModuleReloadTest {

    private static RemoteCredentialServiceImpl credentials(boolean enabled, String endpoint) throws Exception {
        Map<String, Object> values = new HashMap<>();
        values.put("remote.enable", enabled);
        values.put("remote.endpoint", endpoint);
        RemoteCredentialServiceImpl credentials = new RemoteCredentialServiceImpl(
                new Config(new FileConfigData(values)),
                new RemoteTestSupport.FakeStore(),
                new RemoteSecretCodec(new byte[32]));
        credentials.init();
        return credentials;
    }

    private static Config config(boolean enabled, String endpoint) {
        Map<String, Object> values = new HashMap<>();
        values.put("remote.enable", enabled);
        values.put("remote.endpoint", endpoint);
        return new Config(new FileConfigData(values));
    }

    private static RemoteModule module(RemoteCredentialServiceImpl credentials,
                                       RemoteClient client,
                                       RemoteTestSupport.FakeLogger logger) {
        return new RemoteModule(
                null, null, null, logger, () -> 0, template -> template.getKey(),
                "2.1.1", "3.4.0", credentials, client);
    }

    private static RemoteClient client(RemoteCredentialServiceImpl credentials,
                                       RemoteTestSupport.FakeLogger logger) {
        return new RemoteClient(
                credentials,
                new RemoteTestSupport.FakeTransport(),
                new RemoteTestSupport.FakeOutbox(),
                new RpcRegistry((method, params) -> RemoteJson.object()),
                logger,
                "2.1.1", "3.4.0",
                template -> template.getKey() + " (%s)",
                new RemoteTestSupport.DirectExecutor(),
                new RemoteTestSupport.DirectExecutor());
    }

    @Test
    void disablingRemotePausesTheRunningClientWithoutResettingIdentityOrKey() throws Exception {
        RemoteCredentialServiceImpl credentials = credentials(true, "https://old.test");
        credentials.setKey(RemoteTestSupport.KEY_ONE);
        credentials.updateDisplayName("lobby-proxy");
        String instanceId = credentials.instanceId().orElseThrow();
        RemoteTestSupport.FakeLogger logger = new RemoteTestSupport.FakeLogger();
        RemoteClient client = client(credentials, logger);
        client.forceRunning(true);
        RemoteModule module = module(credentials, client, logger);

        module.onEvent(new KernelConfigUpdateEvent(config(false, "https://old.test")));

        assertFalse(credentials.enabled());
        assertFalse(client.isRunning(), "disabling remote must stop outbound traffic");
        assertEquals(instanceId, credentials.instanceId().orElseThrow());
        assertEquals("lobby-proxy", credentials.displayName());
        assertEquals(RemoteTestSupport.KEY_ONE, credentials.apiKey());
    }

    @Test
    void enablingRemoteAttemptsToStartTheClient() throws Exception {
        RemoteCredentialServiceImpl credentials = credentials(false, "https://old.test");
        RemoteTestSupport.FakeLogger logger = new RemoteTestSupport.FakeLogger();
        RemoteClient client = client(credentials, logger);
        RemoteModule module = module(credentials, client, logger);

        module.onEvent(new KernelConfigUpdateEvent(config(true, "https://old.test")));

        assertTrue(credentials.enabled());
        assertFalse(client.isRunning(), "a missing key still blocks the connection");
        assertTrue(logger.infos.stream().anyMatch(info -> info.startsWith("remote-key-hint")),
                "the config reload start path must run RemoteClient.start()");
    }

    @Test
    void changingEndpointReconnectsARunningClient() throws Exception {
        RemoteCredentialServiceImpl credentials = credentials(true, "https://old.test");
        RemoteTestSupport.FakeLogger logger = new RemoteTestSupport.FakeLogger();
        RemoteClient client = client(credentials, logger);
        client.forceRunning(true);
        RemoteModule module = module(credentials, client, logger);

        module.onEvent(new KernelConfigUpdateEvent(config(true, "https://new.test")));

        assertEquals("https://new.test", credentials.endpoint());
        assertFalse(client.isRunning());
        assertTrue(logger.infos.stream().anyMatch(info -> info.startsWith("remote-key-hint")),
                "endpoint change must pause and restart through RemoteClient.start()");
    }

    @Test
    void endpointChangeDoesNotUndoAManualDisconnect() throws Exception {
        RemoteCredentialServiceImpl credentials = credentials(true, "https://old.test");
        RemoteTestSupport.FakeLogger logger = new RemoteTestSupport.FakeLogger();
        RemoteClient client = client(credentials, logger);
        RemoteModule module = module(credentials, client, logger);

        module.onEvent(new KernelConfigUpdateEvent(config(true, "https://new.test")));

        assertEquals("https://new.test", credentials.endpoint());
        assertFalse(client.isRunning(), "a manual disconnect must not be undone by reload");
        assertTrue(logger.infos.isEmpty(), "reload must not attempt to start a disconnected client");
    }
}
