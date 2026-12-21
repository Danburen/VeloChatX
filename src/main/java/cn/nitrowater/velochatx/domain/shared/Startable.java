package cn.nitrowater.velochatx.domain.shared;

/**
 * Capability for components that own a repeatable running state, such as
 * scheduled tasks, consumers or background loops.
 * <p>
 * {@link #start()} enters the running state; {@link #stop()} leaves it without
 * releasing long-lived resources, so the pair may be repeated around config
 * reloads. Final cleanup belongs in {@link AutoCloseable}, not here.
 * </p>
 *
 * @author Danburen
 * @since 2.1.1
 */
public interface Startable {

    /**
     * Enter the running state.
     */
    void start();

    /**
     * Leave the running state so {@link #start()} can be called again.
     */
    void stop();
}
