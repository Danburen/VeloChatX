package cn.nitrowater.waterapi.domain.infra.io.file;

import cn.nitrowater.waterapi.utils.JsonUtil;
import com.google.gson.JsonObject;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;

public class FileMapperBase {
    protected static String filePath;
    public FileMapperBase(String filePath) {
        FileMapperBase.filePath = filePath;
    }
    // Helper method to read JSON from a file
    protected JsonObject readJsonFile(String filePath) {
        try {
            String content = Files.readString(Paths.get(filePath), StandardCharsets.UTF_8);
            return JsonUtil.parseObjectOrNull(content);
        } catch (IOException e) {
            System.out.println("Error reading file " + filePath + ": " + e.getMessage());
            return null;
        }
    }

    // Helper method to write JSON to a file
    protected void writeJsonFile(String filePath, JsonObject jsonObject) {
        try {
            Files.write(Paths.get(filePath), JsonUtil.write(jsonObject).getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            System.out.println("Error writing file " + filePath + ": " + e.getMessage());
        }
    }
}
