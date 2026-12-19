package org.nitrowater.waterapi.domain.model;

public interface Native {
    /**
     * Wrap current native obj reference to target native obj
     * @return  native object
     */
    <T> T toNative();

    @SuppressWarnings("unchecked")
    default <T> T toNative(Object nativeObject){
        return (T) nativeObject;
    }
}
