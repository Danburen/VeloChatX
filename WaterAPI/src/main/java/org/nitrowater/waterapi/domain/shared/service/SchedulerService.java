package org.nitrowater.waterapi.domain.shared.service;

import java.util.concurrent.TimeUnit;

/**
 * Platform-agnostic scheduler service interface.
 * <p>
 * Provides task scheduling capabilities for plugins across different platforms
 * (Velocity, Bukkit, BungeeCord). Implementations should handle platform-specific
 * scheduler APIs while providing a unified interface.
 * </p>
 * <p>
 * Usage example:
 * <pre>{@code
 * SchedulerService scheduler = ...; // Platform-specific implementation
 *
 * // Schedule a one-shot task with delay
 * TaskHandle handle = scheduler.schedule(() -> {
 *     System.out.println("Task executed after 5 seconds");
 * }, 5, TimeUnit.SECONDS);
 *
 * // Schedule a repeating task
 * TaskHandle repeatingHandle = scheduler.scheduleAtFixedRate(() -> {
 *     System.out.println("Repeating task executed");
 * }, 0, 1, TimeUnit.SECONDS);
 *
 * // Cancel a task
 * handle.cancel();
 *
 * // Cancel all tasks
 * scheduler.cancelAll();
 * }</pre>
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 * @see TaskHandle
 */
public interface SchedulerService {

    /**
     * Schedule a task to run once after a specified delay.
     *
     * @param task     the task to execute
     * @param delay    the delay before running the task
     * @param timeUnit the time unit for the delay
     * @return a task handle for cancellation and status checking
     */
    TaskHandle schedule(Runnable task, long delay, TimeUnit timeUnit);

    /**
     * Schedule a task to run repeatedly at a fixed rate.
     * <p>
     * The task is scheduled with an initial delay, then repeats at a fixed rate.
     * The period is measured from the start of each execution, so executions may
     * overlap if the task takes longer than the period.
     * </p>
     * <b>Will catch exception and logger task exception warning</b>
     *
     * @param task     the task to execute
     * @param delay    the initial delay before first execution
     * @param period   the period between successive executions
     * @param timeUnit the time unit for delay and period
     * @return a task handle for cancellation and status checking
     */
    TaskHandle scheduleAtFixedRate(Runnable task, long delay, long period, TimeUnit timeUnit);

    /**
     * Cancel all scheduled tasks.
     * <p>
     * This method should cancel all tasks that were scheduled through this
     * scheduler instance, regardless of whether they were scheduled with
     * {@link #schedule(Runnable, long, TimeUnit)} or
     * {@link #scheduleAtFixedRate(Runnable, long, long, TimeUnit)}.
     * </p>
     */
    void cancelAll();

    /**
     * Handle for a scheduled task.
     * <p>
     * Provides methods to cancel the task and check its status.
     * </p>
     *
     * @since 2.1.0
     * @author Danburen
     */
    interface TaskHandle {

        /**
         * Cancel this task.
         * <p>
         * If the task is currently running, it will be allowed to complete
         * but will not be rescheduled. If the task has not yet started,
         * it will be removed from the schedule.
         * </p>
         *
         * @return true if the task was successfully cancelled, false if the
         *         task was already cancelled or had completed
         */
        boolean cancel();

        /**
         * Check if this task has been cancelled.
         *
         * @return true if the task has been cancelled, false otherwise
         */
        boolean isCancelled();
    }
}
