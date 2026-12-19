package org.nitrowater.waterapi.domain.infra.io.database;

import java.util.Optional;

/**
 * Generic mapper interface for CRUD database operations.
 * <p>
 * Provides basic data access methods for entities. Implementations should
 * handle connection management, SQL execution, and result mapping.
 * </p>
 *
 * @param <T>  the entity type managed by this mapper
 * @param <ID> the identifier type for entity lookup
 * @since 2.1.0
 * @author Danburen
 * @see BaseMapper
 * @see Database
 */
public interface Mapper<T, ID> {

    /**
     * Find an entity by its identifier.
     *
     * @param id the entity identifier
     * @return an {@link Optional} containing the entity if found, empty otherwise
     */
    Optional<T> findById(ID id);

    /**
     * Insert a new entity into the database.
     *
     * @param entity the entity to insert
     * @return the number of rows affected (typically 1 for single insert)
     */
    int insert(T entity);

    /**
     * Update an existing entity in the database.
     * <p>
     * The entity must have a valid identifier for the update to match.
     * </p>
     *
     * @param entity the entity with updated fields
     * @return the number of rows affected (0 if no matching entity found)
     */
    int update(T entity);

    /**
     * Delete an entity by its identifier.
     *
     * @param id the identifier of the entity to delete
     * @return the number of rows affected (0 if no matching entity found)
     */
    int delete(ID id);
}
