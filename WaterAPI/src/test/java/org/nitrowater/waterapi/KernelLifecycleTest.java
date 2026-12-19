package org.nitrowater.waterapi;

import org.junit.jupiter.api.Test;
import org.nitrowater.waterapi.domain.kernel.Kernel;
import org.nitrowater.waterapi.plugin.Plugin;

import java.io.File;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Lifecycle tests for {@link Kernel}.
 * <p>
 * Verifies the disable() recursion guard: both {@code WaterPlugin} and
 * {@code BukkitPlugin} delegate {@code disable()} back to {@code kernel.disable()},
 * so the kernel must break the cycle itself.
 * </p>
 */
class KernelLifecycleTest {

    /**
     * Stub plugin whose {@code disable()} delegates back to the kernel,
     * mirroring the real platform plugins.
     */
    private static final class DelegatingPlugin implements Plugin {
        private Kernel kernel;
        private int disableCalls = 0;

        void bind(Kernel kernel) {
            this.kernel = kernel;
        }

        @Override
        public Kernel getKernel() {
            return kernel;
        }

        @Override
        public File getDataFolder() {
            return new File(".");
        }

        @Override
        public void disable() {
            disableCalls++;
            kernel.disable();
        }
    }

    @Test
    void disableDoesNotRecurseInfinitely() {
        DelegatingPlugin plugin = new DelegatingPlugin();
        Kernel kernel = new Kernel(plugin);
        plugin.bind(kernel);

        assertDoesNotThrow(kernel::disable, "disable() must not overflow the stack");
        assertEquals(1, plugin.disableCalls, "plugin.disable() should run exactly once");
    }

    @Test
    void disableIsIdempotent() {
        DelegatingPlugin plugin = new DelegatingPlugin();
        Kernel kernel = new Kernel(plugin);
        plugin.bind(kernel);

        kernel.disable();
        kernel.disable();

        assertEquals(1, plugin.disableCalls, "the second disable() must be a no-op");
    }
}
