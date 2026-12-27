package cn.nitrowater.velochatx.gradle

import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

abstract class ValidatePluginVersionTask extends DefaultTask {

    @Input
    abstract Property<String> getExpectedVersion()

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    abstract RegularFileProperty getVelocityDescriptor()

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    abstract RegularFileProperty getPluginYml()

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    abstract RegularFileProperty getBungeeYml()

    @TaskAction
    void validatePluginVersion() {
        String expected = expectedVersion.get()
        File descriptor = velocityDescriptor.get().asFile
        def parsed = new JsonSlurper().parse(descriptor, 'UTF-8')
        if (parsed.version != expected) {
            throw new GradleException(
                    "velocity-plugin.json version '${parsed.version}' does not match Gradle project version '${expected}'")
        }
        checkYmlVersion('plugin.yml', pluginYml.get().asFile, expected)
        checkYmlVersion('bungee.yml', bungeeYml.get().asFile, expected)
    }

    private void checkYmlVersion(String name, File yml, String expected) {
        def matcher = yml.getText('UTF-8') =~ /(?m)^version:\s*['"]?([^'"\r\n]+)['"]?\s*$/
        String actual = matcher.find() ? matcher.group(1).trim() : null
        if (actual != expected) {
            throw new GradleException(
                    "${name} version '${actual}' does not match Gradle project version '${expected}'")
        }
    }
}
