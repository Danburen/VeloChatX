package org.nitrowater.waterapi.domain.infra.io;

import org.nitrowater.waterapi.utils.StreamUtil;

import java.io.*;
import java.net.URL;
import java.security.CodeSource;
import java.security.ProtectionDomain;

@Deprecated
public class MemoryProcess {
    /**
     * split a parent file from jar to File system,split like [xxxx][FileName]
     * @param splitStr split str "xxx" + file name
     * @param targetFilesPath where subFile output
     * @param source where parent file getBoolean in jar package(will add"/")
     */
    public void extractResource(String splitStr, String targetFilesPath, String source){
        File parentPath = new File(targetFilesPath);
        if(! parentPath.exists()){
            parentPath.mkdir();
        }
        try(InputStream LangFIS = getClass().getResourceAsStream("/" + source)){
            BufferedReader reader = null;
            if (LangFIS != null) {
                reader = new BufferedReader(new InputStreamReader(LangFIS));
            }
            String line;
            while((line = reader.readLine())!= null){
                if(line.startsWith(splitStr)){
                    String subFilePath = targetFilesPath +"/" + line.substring(line.indexOf(":") + 1);
                    File subFile = new File(subFilePath);
                    if(subFile.exists()){
                        while((line = reader.readLine()) != null){    //locate to next ####(####FILE_END)
                            if(line.startsWith(splitStr)){break;}
                        }
                        continue;
                    }
                    try(BufferedWriter writer = new BufferedWriter(new FileWriter(subFile))){
                        String contentLine;
                        while((contentLine = reader.readLine() )!= null){
                            if (contentLine.startsWith(splitStr)){
                                break;
                            }
                            writer.write(contentLine + "\n");
                        }
                    }
                }
            }
        }catch (IOException e){
            e.printStackTrace();
        }
    }
    /**
     * extract jar package resource to file system
     * @param targetFilePath target file path
     * @param source source file of the jar package
     */
    public void extractResource(String targetFilePath, String source){
        InputStream IS = getClass().getResourceAsStream("/" + source);
        if (IS == null) {
            return;
        }
        File targetFile =new File(targetFilePath);
        if (targetFile.exists()){
            return;
        }
        File parentDir = targetFile.getParentFile();
        if (!parentDir.exists()) {
            parentDir.mkdirs();
        }
        try(OutputStream OS = new FileOutputStream(targetFile)){
            StreamUtil.copy(IS,OS);
        }catch(IOException e){
            e.printStackTrace();
        }
    }

    private String getJarDir(){
        try {
            ProtectionDomain domain = this.getClass().getProtectionDomain();
            CodeSource source = domain.getCodeSource();
            URL location = source.getLocation();
            File jarFile = new File(location.toURI());
            File jarDir = jarFile.getParentFile();
            return jarDir.getAbsolutePath();
        } catch (Exception e) {
            e.printStackTrace();
            return null;
        }
    }

    /**
     * Return jar absolute path with plugin name and file name
     * @param PluginName plugin name
     * @param FileName file name
     * @return absolute path with left sharp
     */
    @Deprecated
    public String getPluginFilePath(String  PluginName, String FileName){
        return getJarDir() + File.separator +PluginName + File.separator + FileName;
    }

    @Deprecated
    public boolean isResourceExist(String source){
        URL sourceURL = getClass().getClassLoader().getResource(source);
        return sourceURL != null;
    }
}
