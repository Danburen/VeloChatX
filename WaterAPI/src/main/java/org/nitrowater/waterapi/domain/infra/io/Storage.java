package org.nitrowater.waterapi.domain.infra.io;

import lombok.Getter;
import org.nitrowater.waterapi.domain.infra.io.file.FileAccessor;
import org.nitrowater.waterapi.domain.infra.io.resource.ResourceAccessor;
import org.nitrowater.waterapi.utils.PathUtil;
import org.nitrowater.waterapi.utils.StreamUtil;

import java.io.*;
import java.net.URL;
import java.nio.charset.StandardCharsets;

public class Storage {
    private final FileAccessor fileAccessor;
    private final ResourceAccessor resourceAccessor;

    @Getter
    private final File defaultFolder;


    public Storage(FileAccessor fileAccessor, ResourceAccessor resourceAccessor, File defaultFolder) {
        this.fileAccessor = fileAccessor;
        this.resourceAccessor = resourceAccessor;
        this.defaultFolder = defaultFolder;
    }

    /**
     * extract jar package resource to file system
     *
     * @param resource         source file of the jar package
     * @param targetSystemFile target system file path
     */
    public void extractResource(URL resource, File targetSystemFile) throws IOException {
        if(targetSystemFile == null || resource == null) return;
        if (targetSystemFile.exists()){
            return;
        }
        File parentDir = targetSystemFile.getParentFile();
        if (!parentDir.exists()) {
            parentDir.mkdirs();
        }
        try (InputStream is = resource.openStream(); OutputStream os = new FileOutputStream(targetSystemFile)) {
            StreamUtil.copy(is, os);
        }
    }

    /**
     * create file by default folder, simply copy resource from Jar resources
     *
     * @param source            filename created
     * @param targetFileName    filename created in default folder
     * @throws FileNotFoundException file not found exception
     */
    public void createFileByDefault(String source, String targetFileName) throws IOException {
        File targetSystemFile = new File(getDefaultFolder(), targetFileName);
        URL resource = getResource(source);
        if(resource != null) {
            extractResource(
                    resource, targetSystemFile
            );
        }else{
            throw new FileNotFoundException(source);
        }
    }

    /**
     * Get a resource url
     * @param relativePath  file path or name
     * @return              {@link URL} resource url
     */
    public URL getResource(String relativePath) {
        return resourceAccessor.getResourceAsUrl(
                PathUtil.toResourcePath(relativePath)
        );
    }

    public FileInputStream readFile(File file) throws FileNotFoundException {
        return new FileInputStream(file);
    }

    /**
     * Read a file as UTF-8 text.
     *
     * @param file target file
     * @return file content
     * @throws IOException when the file cannot be read
     */
    public String readText(File file) throws IOException {
        try (InputStream is = new FileInputStream(file)) {
            return new String(is.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /**
     * Write UTF-8 text to a file, creating parent directories when needed.
     *
     * @param file    target file
     * @param content text content
     * @throws IOException when the file cannot be written
     */
    public void writeText(File file, String content) throws IOException {
        File parent = file.getParentFile();
        if (parent != null && !parent.exists()) {
            parent.mkdirs();
        }
        try (Writer writer = new OutputStreamWriter(new FileOutputStream(file), StandardCharsets.UTF_8)) {
            writer.write(content);
        }
    }

    public ResourceAccessor gerResourceAccessor() {
        return this.resourceAccessor;
    }
}
