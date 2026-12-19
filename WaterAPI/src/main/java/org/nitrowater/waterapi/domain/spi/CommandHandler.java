package org.nitrowater.waterapi.domain.spi;

import java.util.List;

/**
 * Platform-agnostic command handler interface.
 * <p>
 * Implement this interface to define command execution logic
 * that works across different server platforms (Velocity, Bukkit).
 * </p>
 *
 * @since 2.1.0
 * @author Danburen
 */
public interface CommandHandler {

    /**
     * Execute the command.
     *
     * @param source the command source (player or console)
     * @param args   the command arguments
     * @return true if the command was executed successfully
     */
    boolean execute(CommandSource source, String[] args);

    /**
     * Get tab completion suggestions for the command.
     *
     * @param source the command source
     * @param args   the current arguments
     * @return list of suggestions
     */
    default List<String> tabComplete(CommandSource source, String[] args) {
        return List.of();
    }
}
