package cn.nitrowater.waterapi.utils;


import lombok.SneakyThrows;
import cn.nitrowater.waterapi.domain.infra.io.file.FileExtension;

import java.io.File;
import java.io.Serializable;
import java.lang.reflect.Array;
import java.net.URL;
import java.nio.file.Paths;
import java.security.CodeSource;
import java.security.ProtectionDomain;
import java.util.*;

public final class PathUtil {
    public static String getUniqueDateStampFilePath(String fileSuffix) {
        String uuid = UUID.randomUUID().toString().replace("-", "");
        return DateUtil.today().replace("-", "/") + "/" + uuid + "." + fileSuffix;
    }

    public static String getDataStampFilePath(String fileName, FileExtension ext){
        return DateUtil.today().replace("-", "/") + "/" + fileName + "." + ext.getExt();
    }

    /**
     * Build path by default separator "/". Flatten array segments into individual segments.
     * @param segments segments
     * @return result
     */
    @Deprecated
    public static String buildPath(Serializable... segments){
        return build("/", segments);
    }

    /**
     * Build resource path
     * @param segments segments
     * @return result
     */
    public static String buildResourcePath(Serializable... segments){
        if (segments == null || segments.length == 0) {
            return "";
        }
        // concat and filter
        String joined = build("/", segments);
        return toResourcePath(joined);
    }

    /**
     * Build system file path using platform separator
     * @param segments path segments (toString() will be called)
     * @return normalized system path
     */
    public static String buildSystemPath(Serializable... segments) {
        if (segments == null || segments.length == 0) {
            return "";
        }

        String[] parts = Arrays.stream(segments)
                .filter(Objects::nonNull)
                .map(Object::toString)
                .toArray(String[]::new);

        if (parts.length == 0) {
            return "";
        }

        return Paths.get(parts[0], Arrays.copyOfRange(parts, 1, parts.length))
                .normalize()
                .toString();
    }

    private static String build(String delimiter, Serializable... segments){
        if (segments == null || segments.length == 0) {
            return "";
        }

        List<String> flattened = new ArrayList<>();
        for (Serializable seg : segments) {
            if (seg == null) {
                continue; // skip null segments
            }
            if (seg.getClass().isArray()) { // flat map array segments
                int len = Array.getLength(seg);
                for (int i = 0; i < len; i++) {
                    Object item = Array.get(seg, i);
                    flattened.add(item != null ? item.toString() : "");
                }
            } else {
                flattened.add(seg.toString());
            }
        }

        return String.join(delimiter, flattened);
    }

    public static String getFilenameWithNoSuffix(String path){
        return path.substring(path.lastIndexOf("/") + 1, path.lastIndexOf("."));
    }

    public static String getSuffix(String fullKeyPath) {
        return fullKeyPath.substring(fullKeyPath.lastIndexOf(".") + 1);
    }

    /**
     * Whether a file with the given name exists directly inside the directory.
     *
     * @param directory directory to inspect
     * @param fileName  file name relative to the directory
     * @return {@code true} when the entry exists
     */
    public static boolean fileExists(File directory, String fileName) {
        if (directory == null || fileName == null || fileName.isEmpty()) {
            return false;
        }
        return new File(directory, fileName).exists();
    }

    @SneakyThrows
    public static File getJarPath(Class<?> clazz) {
        ProtectionDomain domain = clazz.getProtectionDomain();
        CodeSource source = domain.getCodeSource();
        URL location = source.getLocation();
        File jarFile = new File(location.toURI());
        File jarDir = jarFile.getParentFile();
        return new File(jarDir.getAbsolutePath());
    }

    /**
     * Replace a file name to resource path file name
     * replace like <code>\</code> to <code>/</code> and remove the first <code>/</code> if exists.
     * @param fileName  {@link String} system file name
     * @return          {@link String} resource path file name
     */
    public static String toResourcePath(String fileName) {
        if (fileName == null || fileName.isEmpty()) {
            return fileName;
        }
        String resourcePath = fileName.replace("\\", "/");
        while (resourcePath.startsWith("/")) {
            resourcePath = resourcePath.substring(1);
        }
        return resourcePath;
    }
}
