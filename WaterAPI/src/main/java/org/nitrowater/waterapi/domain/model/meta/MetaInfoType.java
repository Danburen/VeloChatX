package org.nitrowater.waterapi.domain.model.meta;

/**
 * Meta info type interface for extending model objects.
 * <p>
 * Each plugin should implement this interface as an enum to define
 * its own meta info types.
 * </p>
 */
public interface MetaInfoType {

    /**
     * Get the unique key for this meta info type.
     *
     * @return meta info key
     */
    String getKey();

    /**
     * Get the expected value type.
     *
     * @return value type class
     */
    Class<?> getValueType();
}
