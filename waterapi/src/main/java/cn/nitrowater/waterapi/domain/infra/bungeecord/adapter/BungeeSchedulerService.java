package cn.nitrowater.waterapi.domain.infra.bungeecord.adapter;

import cn.nitrowater.waterapi.domain.logger.LoggerService;
import cn.nitrowater.waterapi.domain.shared.service.SchedulerService;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.scheduler.ScheduledTask;

import java.util.concurrent.TimeUnit;

/**
 * BungeeCord implementation of {@link SchedulerService}.
 *
 * @since 2.1.0
 * @author Danburen
 */
public class BungeeSchedulerService implements SchedulerService {

    private final ProxyServer proxyServer;
    private final net.md_5.bungee.api.plugin.Plugin plugin;
    private final LoggerService loggerService;

    public BungeeSchedulerService(ProxyServer proxyServer, net.md_5.bungee.api.plugin.Plugin plugin,
                                  LoggerService loggerService) {
        this.proxyServer = proxyServer;
        this.plugin = plugin;
        this.loggerService = loggerService;
    }

    @Override
    public TaskHandle schedule(Runnable task, long delay, TimeUnit timeUnit) {
        ScheduledTask scheduledTask = proxyServer.getScheduler()
                .schedule(plugin, task, delay, timeUnit);
        return new BungeeTaskHandle(scheduledTask);
    }

    @Override
    public TaskHandle scheduleAtFixedRate(Runnable task, long delay, long period, TimeUnit timeUnit) {
        ScheduledTask scheduledTask = proxyServer.getScheduler()
                .schedule(plugin, () -> {
                    try {
                        task.run();
                    } catch (RuntimeException e) {
                        loggerService.warning(
                                "Exception occurred while executing scheduled task: " + e.getMessage(), e);
                    }
                }, delay, period, timeUnit);
        return new BungeeTaskHandle(scheduledTask);
    }

    @Override
    public void cancelAll() {
        proxyServer.getScheduler().cancel(plugin);
    }

    private static final class BungeeTaskHandle implements TaskHandle {

        private final ScheduledTask task;
        private volatile boolean cancelled;

        private BungeeTaskHandle(ScheduledTask task) {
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
    }
}
