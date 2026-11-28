package org.nitrowater.velochatx.domain.remote;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RemotePathsTest {

    @Test
    void siteRootGetsTheVersionedApiPrefix() {
        assertEquals("https://n.example.com" + RemotePaths.INSTANCE_API,
                RemotePaths.apiBase("https://n.example.com"));
        assertEquals("http://127.0.0.1:8080" + RemotePaths.INSTANCE_API,
                RemotePaths.apiBase("http://127.0.0.1:8080/"));
        assertEquals("http://127.0.0.1:8080" + RemotePaths.INSTANCE_API,
                RemotePaths.apiBase("  http://127.0.0.1:8080///  "));
    }

    @Test
    void legacyFullPathIsNotDuplicated() {
        String legacy = "https://n.example.com/api/public/instance";
        assertEquals(legacy, RemotePaths.apiBase(legacy));
        assertEquals(legacy, RemotePaths.apiBase(legacy + "/"));
        assertEquals("http://127.0.0.1:8080" + RemotePaths.INSTANCE_API,
                RemotePaths.apiBase("http://127.0.0.1:8080/api/public/instance/"));
    }

    @Test
    void blankEndpointStaysBlank() {
        assertEquals("", RemotePaths.apiBase(null));
        assertEquals("", RemotePaths.apiBase(""));
        assertEquals("", RemotePaths.apiBase("   "));
    }
}
