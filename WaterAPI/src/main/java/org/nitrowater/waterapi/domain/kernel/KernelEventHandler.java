package org.nitrowater.waterapi.domain.kernel;

public interface KernelEventHandler {
    void handlePluginError();

    /**
     * Skip message load
     */
    void skipPlayerMessageLoad();

    /**
     * Plugin kernel config update or reload
     */
    void handleKernelConfigUpdate();
}
