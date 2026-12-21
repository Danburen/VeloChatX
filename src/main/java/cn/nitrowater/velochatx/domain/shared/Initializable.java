package cn.nitrowater.velochatx.domain.shared;

/**
 * Capability for components that need one-shot preparation before use.
 * <p>
 * Dependencies are injected through constructors; {@link #init()} performs the
 * preparation work such as loading configuration/data or building in-memory
 * state. Only implementations that actually need this phase declare it.
 * </p>
 *
 * @since 2.1.1
 * @author Danburen
 */
public interface Initializable {

    /**
     * Load configuration/data and build in-memory state. Called once by the
     * composition root in dependency order.
     */
    void init();
}
