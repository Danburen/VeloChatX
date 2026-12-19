package org.nitrowater.waterapi.utils;

import org.yaml.snakeyaml.events.Event;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public final class StreamUtil {
    /**
     * use InputStream to copy stream to outputStream
     * Automatically closes the input and output streams after copying.
     * @param IS inputStream
     * @param OS outputStream
     * @throws IOException if an I/O waring occurs
     */
    public static void copy(InputStream IS, OutputStream OS) throws IOException {
        try (InputStream in = IS; OutputStream out = OS) {
            byte[] buffer = new byte[1024];
            int length;
            while ((length = in.read(buffer)) > 0) {
                out.write(buffer, 0, length);
            }
        }
    }
}
