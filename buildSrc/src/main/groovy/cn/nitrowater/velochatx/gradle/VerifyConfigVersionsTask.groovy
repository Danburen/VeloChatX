package cn.nitrowater.velochatx.gradle

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.TaskAction
import org.yaml.snakeyaml.LoaderOptions
import org.yaml.snakeyaml.Yaml
import org.yaml.snakeyaml.constructor.SafeConstructor

import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

abstract class VerifyConfigVersionsTask extends DefaultTask {

    @Internal
    abstract DirectoryProperty getProjectRoot()

    @InputDirectory
    abstract DirectoryProperty getResourcesDirectory()

    @Input
    @Optional
    abstract Property<String> getBaselineRef()

    @Input
    abstract ListProperty<String> getConfigDirectories()

    @TaskAction
    void verifyConfigVersions() {
        File projectRootDir = projectRoot.get().asFile
        File resourcesRoot = resourcesDirectory.get().asFile
        String baseline = resolveBaselineRef(projectRootDir)
        logger.lifecycle("Checking config versions against ${baseline}")

        List<File> configFiles = collectConfigFiles(resourcesRoot)
        if (configFiles.isEmpty()) {
            throw new GradleException("No shipped config files found under ${resourcesRoot}")
        }

        List<String> failures = []
        configFiles.each { File currentFile ->
            String relative = projectRootDir.toPath()
                    .relativize(currentFile.toPath())
                    .toString()
                    .replace('\\', '/')
            Map currentData = loadConfig(currentFile.getText('UTF-8'), relative)
            String currentVersion = readVersion(currentData, relative)

            def oldResult = runGit(projectRootDir, ['show', "${baseline}:${relative}"], true)
            if (oldResult.exit != 0) {
                logger.lifecycle("New config file (not in ${baseline}): ${relative} (${currentVersion})")
            } else {
                String oldPath = "${baseline}:${relative}"
                Map oldData = loadConfig(oldResult.out as String, oldPath)
                String oldVersion = readVersion(oldData, oldPath)
                currentData.remove('config-version')
                oldData.remove('config-version')
                if (currentData != oldData && compareVersions(currentVersion, oldVersion) <= 0) {
                    failures << "${relative}: content changed since ${baseline}, " +
                            "but config-version ${currentVersion} is not greater than ${oldVersion}"
                }
            }
        }

        if (!failures.isEmpty()) {
            throw new GradleException("Config version check failed:\n" +
                    failures.collect { "  - ${it}" }.join('\n'))
        }
        logger.lifecycle("Config versions OK (${configFiles.size()} files checked against ${baseline})")
    }

    protected String resolveBaselineRef(File projectRootDir) {
        String baseline = baselineRef.orNull?.trim()
        if (baseline) {
            return baseline
        }
        fetchTagsIfPossible(projectRootDir)
        def tag = runGit(projectRootDir, ['describe', '--tags', '--abbrev=0', '--match', '[0-9]*'], true)
        if (tag.exit != 0 || (tag.out as String).trim().isEmpty()) {
            throw new GradleException(
                    "Cannot resolve the previous release tag. Fetch full git history/tags " +
                    "(for example actions/checkout with fetch-depth: 0) or pass -PconfigBaselineRef=<ref>.")
        }
        return (tag.out as String).trim()
    }

    /**
     * Fetch remote tags so a stale local clone does not silently compare against an older release.
     * Network failures or missing remotes fall back to the local tags.
     */
    protected void fetchTagsIfPossible(File projectRootDir) {
        def remotes = runGit(projectRootDir, ['remote'], true)
        if (remotes.exit != 0) {
            return
        }
        List<String> names = (remotes.out as String).readLines().collect { it.trim() }.findAll { !it.isEmpty() }
        String remote
        if (names.contains('origin')) {
            remote = 'origin'
        } else if (names.size() == 1) {
            remote = names[0]
        } else {
            return
        }
        List<String> sources = [remote]
        def urlResult = runGit(projectRootDir, ['remote', 'get-url', remote], true)
        if (urlResult.exit == 0) {
            String fallback = httpsFallbackUrl((urlResult.out as String).trim())
            if (fallback) {
                sources << fallback
            }
        }
        for (String source : sources) {
            if (tryFetchTags(projectRootDir, source)) {
                return
            }
        }
        logger.info("Failed to fetch tags from ${remote}; comparing against local tags.")
    }

    protected boolean tryFetchTags(File projectRootDir, String source) {
        try {
            ProcessBuilder builder = new ProcessBuilder(['git', 'fetch', source, '--tags', '--quiet'])
                    .directory(projectRootDir)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
            builder.environment().put('GIT_TERMINAL_PROMPT', '0')
            Process process = builder.start()
            if (!process.waitFor(15, TimeUnit.SECONDS)) {
                process.destroyForcibly()
                return false
            }
            return process.exitValue() == 0
        } catch (IOException e) {
            return false
        }
    }

    /**
     * SSH remotes often lack credentials in local builds; retry tag fetching over HTTPS.
     */
    protected String httpsFallbackUrl(String url) {
        if (!url) {
            return null
        }
        def scp = url =~ /^git@([^:]+):(.+)$/
        if (scp.matches()) {
            return "https://${scp.group(1)}/${scp.group(2)}"
        }
        def ssh = url =~ /^ssh:\/\/git@([^\/]+)\/(.+)$/
        if (ssh.matches()) {
            return "https://${ssh.group(1)}/${ssh.group(2)}"
        }
        return null
    }

    protected List<File> collectConfigFiles(File resourcesRoot) {
        List<File> files = []
        configDirectories.get().each { String dir ->
            File folder = new File(resourcesRoot, dir)
            if (folder.exists()) {
                folder.eachFileRecurse { File f ->
                    if (f.isFile() && (f.name.endsWith('.yml') || f.name.endsWith('.yaml'))) {
                        files << f
                    }
                }
            }
        }
        files.sort { it.absolutePath }
        return files
    }

    protected Map<String, Object> runGit(File projectRootDir, List<String> args, boolean allowFailure) {
        Process process
        try {
            List<String> command = new ArrayList<>()
            command.add('git')
            args.each { command.add(it.toString()) }
            process = new ProcessBuilder(command)
                    .directory(projectRootDir)
                    .start()
        } catch (IOException e) {
            throw new GradleException("Failed to run git: ${e.message}", e)
        }
        String stdout = new String(process.inputStream.bytes, StandardCharsets.UTF_8)
        String stderr = new String(process.errorStream.bytes, StandardCharsets.UTF_8)
        int exit = process.waitFor()
        if (exit != 0 && !allowFailure) {
            throw new GradleException("git ${args.join(' ')} failed (${exit}): ${stderr.trim()}")
        }
        return [exit: exit, out: stdout, err: stderr]
    }

    protected Map loadConfig(String text, String path) {
        Yaml yaml = new Yaml(new SafeConstructor(new LoaderOptions()))
        Object data
        try {
            data = yaml.load(text)
        } catch (Exception e) {
            throw new GradleException("Failed to parse YAML ${path}: ${e.message}", e)
        }
        if (!(data instanceof Map)) {
            throw new GradleException("Config root must be a YAML map: ${path}")
        }
        return new LinkedHashMap((Map) data)
    }

    protected String readVersion(Map data, String path) {
        def value = data.get('config-version')
        if (value == null || !(value.toString() ==~ /^\d+\.\d+\.\d+$/)) {
            throw new GradleException("${path}: config-version must be a SemVer string (x.y.z), got: ${value}")
        }
        return value.toString()
    }

    protected int compareVersions(String left, String right) {
        List<Integer> a = left.split('\\.').collect { it.toInteger() }
        List<Integer> b = right.split('\\.').collect { it.toInteger() }
        for (int i = 0; i < 3; i++) {
            int cmp = a[i] <=> b[i]
            if (cmp != 0) {
                return cmp
            }
        }
        return 0
    }
}
