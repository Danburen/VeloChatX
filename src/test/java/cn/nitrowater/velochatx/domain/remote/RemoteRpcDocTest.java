package cn.nitrowater.velochatx.domain.remote;

import cn.nitrowater.velochatx.domain.remote.doc.RemoteRpcApiDoc;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import cn.nitrowater.velochatx.domain.remote.rpc.RemoteCapability;

/** Keeps the Javadoc-only RPC documentation aligned with the explicit capability list. */
class RemoteRpcDocTest {

    @Test
    void documentationInterfaceCoversExactlyTheExplicitCapabilities() {
        Set<String> documented = Arrays.stream(RemoteRpcApiDoc.class.getDeclaredMethods())
                .map(Method::getName)
                .collect(Collectors.toSet());

        assertEquals(RemoteCapability.methods(), documented);
    }
}
