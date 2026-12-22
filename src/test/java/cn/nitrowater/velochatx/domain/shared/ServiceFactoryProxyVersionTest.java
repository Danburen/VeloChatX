package cn.nitrowater.velochatx.domain.shared;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ServiceFactoryProxyVersionTest {

    @Test
    void formatsNameAndVersionWithoutRecordSyntax() {
        assertEquals("Velocity 3.4.0", ServiceFactory.formatProxyVersion("Velocity", "3.4.0"));
        assertEquals("Velocity 3.4.0-SNAPSHOT",
                ServiceFactory.formatProxyVersion(" Velocity ", " 3.4.0-SNAPSHOT "));
    }

    @Test
    void handlesMissingOrAlreadyPrefixedValues() {
        assertEquals("unknown", ServiceFactory.formatProxyVersion(null, null));
        assertEquals("unknown", ServiceFactory.formatProxyVersion("  ", " "));
        assertEquals("3.4.0", ServiceFactory.formatProxyVersion("", "3.4.0"));
        assertEquals("Velocity", ServiceFactory.formatProxyVersion("Velocity", ""));
        assertEquals("Velocity 3.4.0",
                ServiceFactory.formatProxyVersion("Velocity", "Velocity 3.4.0"));
        assertEquals("Velocity", ServiceFactory.formatProxyVersion("Velocity", "Velocity"));
    }
}
