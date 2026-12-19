package org.nitrowater.waterapi.domain.infra.velocity.adapter;

import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.api.scheduler.ScheduledTask;
import org.nitrowater.waterapi.domain.logger.LoggerService;
import org.nitrowater.waterapi.domain.shared.service.SchedulerService;

import java.util.concurrent.TimeUnit;

/**
 * Velocity implementation of {@link SchedulerService}.
 * <p>
 * This class wraps Velocity's native scheduler API and provides a
 * platform-agnostic interface for task scheduling.
 * </p>
 * <p>
 * Usage example:
 * <pre>{@code
 * ProxyServer proxyServer = ...;
 * Object pluginInstance = ...;
 *
 * SchedulerService scheduler = new VelocitySchedulerService(proxyServer, pluginInstance);
 *
 * // Schedule a one-shot task
 * scheduler.schedule(() -> {
 *     System.out.println("Task executed");
 * }, 5, TimeUnit.SECONDS);
 *
 * // Schedule a repeating task
 * scheduler.scheduleAtFixedRate(() -> {
 *     System.out.println("Repeating task");
 * }, 0, 1, TimeUnit.SECONDS);
 * }</pre>
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 * @see SchedulerService
 * @see ProxyServer
 */
public class VelocitySchedulerService implements SchedulerService {

    private final ProxyServer proxyServer;
    private final Object pluginInstance;
    private final LoggerService loggerService;

    /**
     * Create a new VelocitySchedulerService.
     *
     * @param proxyServer   the Velocity proxy server
     * @param pluginInstance the plugin instance (used for task ownership)
     */
    public VelocitySchedulerService(ProxyServer proxyServer, Object pluginInstance, LoggerService loggerService) {
        this.proxyServer = proxyServer;
        this.pluginInstance = pluginInstance;
        this.loggerService = loggerService;
    }

    @Override
    public TaskHandle schedule(Runnable task, long delay, TimeUnit timeUnit) {
        ScheduledTask scheduledTask = proxyServer.getScheduler()
                .buildTask(pluginInstance, task)
                .delay(delay, timeUnit)
                .schedule();
        return new VelocityTaskHandle(scheduledTask);
    }

    @Override
    public TaskHandle scheduleAtFixedRate(Runnable task, long delay, long period, TimeUnit timeUnit) {
        ScheduledTask scheduledTask = proxyServer.getScheduler()
                .buildTask(pluginInstance, () -> {
                    try {
                        task.run();
                    } catch (RuntimeException e) {
                        loggerService.warning("Exception occurred while executing scheduled task: " + e.getMessage(), e);
                    }
                })
                .delay(delay, timeUnit)
                .repeat(period, timeUnit)
                .schedule();
        return new VelocityTaskHandle(scheduledTask);
    }

    @Override
    public void cancelAll() {
        proxyServer.getScheduler().tasksByPlugin(pluginInstance).forEach(ScheduledTask::cancel);
    }

    /**
     * Get the underlying Velocity ProxyServer.
     *
     * @return the ProxyServer instance
     */
    public ProxyServer getProxyServer() {
        return proxyServer;
    }

    /**
     * Get the plugin instance associated with this scheduler.
     *
     * @return the plugin instance
     */
    public Object getPluginInstance() {
        return pluginInstance;
    }

    /**
     * Velocity implementation of {@link TaskHandle}.
     * <p>
     * Wraps Velocity's {@link ScheduledTask} and provides the unified
     * cancellation and status checking interface.
     * </p>
     */
    private static class VelocityTaskHandle implements TaskHandle {

        private final ScheduledTask task;
        private volatile boolean cancelled = false;

        /**
         * Create a new VelocityTaskHandle.
         *
         * @param task the Velocity ScheduledTask to wrap
         */
        public VelocityTaskHandle(ScheduledTask task) {
            this.task = task;
        }

        @Override
        public boolean cancel() {
            if (cancelled) {
                return false;
            }
            task.cancel();
            cancelled = true;
            return true;
        }

        @Override
        public boolean isCancelled() {
            return cancelled;
        }

        /**
         * Get the underlying Velocity ScheduledTask.
         *
         * @return the ScheduledTask instance
         */
        public ScheduledTask getTask() {
            return task;
        }
    }
}
