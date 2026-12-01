package org.nitrowater.velochatx.domain.remote;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.shared.config.Config;
import org.nitrowater.waterapi.domain.shared.config.FileConfigData;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class RemoteCredentialServiceTest {

    private static RemoteCredentialService service(RemoteTestSupport.FakeStore store) throws Exception {
        Config config = new Config(new FileConfigData(new HashMap<>(
                Map.of("enable", true, "endpoint", "https://example.test/api/public/instance"))));
        return new RemoteCredentialService(config, store, new RemoteSecretCodec(new byte[32]));
    }

    @Test
    void keyRotationKeepsInstanceIdAndDisplayName() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials = service(store);

        assertFalse(credentials.hasKey());
        credentials.setKey(RemoteTestSupport.KEY_ONE);
        String originalId = credentials.instanceId().orElseThrow();
        credentials.updateDisplayName("my-instance");

        credentials.setKey(RemoteTestSupport.KEY_TWO);

        assertEquals(originalId, credentials.instanceId().orElseThrow());
        assertEquals("my-instance", credentials.displayName());
        assertEquals("nw_****BBBB", credentials.maskedKey());
        assertEquals(RemoteTestSupport.KEY_TWO, credentials.apiKey());
        // Only ciphertext is stored; the raw key is never written to the repository.
        assertNotEquals(RemoteTestSupport.KEY_TWO,
                new String(store.row.secretEnc(), java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test
    void conflictRotationChangesOnlyTheInstanceId() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials = service(store);
        credentials.setKey(RemoteTestSupport.KEY_ONE);
        credentials.updateDisplayName("keep-me");
        String originalId = credentials.instanceId().orElseThrow();

        assertTrue(credentials.rotateInstanceId());

        assertNotEquals(originalId, credentials.instanceId().orElseThrow());
        assertEquals(credentials.instanceId().orElseThrow(), store.row.instanceId());
        assertEquals("keep-me", credentials.displayName());
        assertEquals("keep-me", store.row.displayName());
        assertEquals(RemoteTestSupport.KEY_ONE, credentials.apiKey());
        assertNotNull(store.row.rotatedAt());
    }

    @Test
    void failedH2WriteKeepsTheOldInstanceId() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        RemoteCredentialService credentials = service(store);
        credentials.setKey(RemoteTestSupport.KEY_ONE);
        String originalId = credentials.instanceId().orElseThrow();
        store.failInstanceUpdate = true;

        assertFalse(credentials.rotateInstanceId());
        assertEquals(originalId, credentials.instanceId().orElseThrow());
    }

    @Test
    void keyFormatIsValidatedAndMasked() {
        assertTrue(RemoteCredentialService.isValidKey(RemoteTestSupport.KEY_ONE));
        assertFalse(RemoteCredentialService.isValidKey("nw_live_" + "A".repeat(43)));
        assertFalse(RemoteCredentialService.isValidKey("nw_short"));
        assertFalse(RemoteCredentialService.isValidKey("nw_" + "A".repeat(42) + "!"));
        assertFalse(RemoteCredentialService.isValidKey(null));
        assertEquals("nw_****1234", RemoteCredentialService.mask("nw_" + "A".repeat(39) + "1234"));
    }

    @Test
    void tlsVerificationCanOnlyBeDisabledInDebugMode() throws Exception {
        RemoteTestSupport.FakeStore store = new RemoteTestSupport.FakeStore();
        Config plain = new Config(new FileConfigData(new HashMap<>(Map.of("debug", false))));
        RemoteCredentialService normal =
                new RemoteCredentialService(plain, store, new RemoteSecretCodec(new byte[32]));
        assertTrue(normal.tlsVerify());

        String previous = System.getProperty(RemoteDefaults.TLS_VERIFY_PROPERTY);
        Config debug = new Config(new FileConfigData(new HashMap<>(Map.of("debug", true))));
        RemoteCredentialService dev =
                new RemoteCredentialService(debug, store, new RemoteSecretCodec(new byte[32]));
        try {
            System.setProperty(RemoteDefaults.TLS_VERIFY_PROPERTY, "false");
            assertFalse(dev.tlsVerify());
            assertTrue(normal.tlsVerify(), "non-debug installs must ignore the override");
        } finally {
            if (previous == null) {
                System.clearProperty(RemoteDefaults.TLS_VERIFY_PROPERTY);
            } else {
                System.setProperty(RemoteDefaults.TLS_VERIFY_PROPERTY, previous);
            }
        }
    }

    @Test
    void secretCodecRoundTripsAndRejectsTampering() throws Exception {
        RemoteSecretCodec codec = new RemoteSecretCodec(new byte[32]);
        byte[] encrypted = codec.encrypt(RemoteTestSupport.KEY_ONE);
        assertEquals(RemoteTestSupport.KEY_ONE, codec.decrypt(encrypted));
        assertFalse(new String(encrypted, java.nio.charset.StandardCharsets.UTF_8)
                .contains(RemoteTestSupport.KEY_ONE));

        byte[] tampered = encrypted.clone();
        tampered[tampered.length - 1] ^= 1;
        assertThrows(java.security.GeneralSecurityException.class, () -> codec.decrypt(tampered));
    }
}
