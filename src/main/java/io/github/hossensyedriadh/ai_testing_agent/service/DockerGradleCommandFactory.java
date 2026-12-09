package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.configuration.DockerExecutionProperties;
import org.springframework.stereotype.Service;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

@Service
public class DockerGradleCommandFactory {
    private static final String CONTAINER_WORKSPACE = "/workspace";
    private static final String CONTAINER_GRADLE_HOME = "/gradle-home";
    private static final String CONTAINER_CREDENTIALS = "/tmp/gradle.properties";
    private static final String CONTAINER_USER = "10001:10001";

    private final DockerExecutionProperties dockerExecutionProperties;

    public DockerGradleCommandFactory(DockerExecutionProperties dockerExecutionProperties) {
        this.dockerExecutionProperties = dockerExecutionProperties;
    }

    public List<String> buildDependencyPreparationCommand(Path projectWorkspace, String gradleVolumeName, Path gradlePropertiesFile) {
        if (projectWorkspace == null || gradleVolumeName == null || gradleVolumeName.isBlank() || gradlePropertiesFile == null) {
            throw new IllegalArgumentException("Project workspace, Gradle volume and credentials file are required");
        }

        List<String> command = this.buildBaseCommand(projectWorkspace, gradleVolumeName);

        command.add("--mount");
        command.add(this.buildReadOnlyMount(gradlePropertiesFile, CONTAINER_CREDENTIALS));

        command.add(this.dockerExecutionProperties.image());
        command.add("sh");
        command.add("-c");
        command.add("trap 'rm -f \"$GRADLE_USER_HOME/gradle.properties\"' EXIT && "
                + "cp " + CONTAINER_CREDENTIALS + " \"$GRADLE_USER_HOME/gradle.properties\" && "
                + "cat > /tmp/resolve-test-runtime.gradle <<'EOF'\n"
                + "gradle.projectsEvaluated { g ->\n"
                + "    g.getRootProject().getTasks().register('resolveTestRuntimeDependencies') { task ->\n"
                + "        task.doLast {\n"
                + "            g.getRootProject().getAllprojects().each { p ->\n"
                + "                def runtimeConfiguration = p.getConfigurations().findByName('testRuntimeClasspath')\n"
                + "                if (runtimeConfiguration != null) {\n"
                + "                    runtimeConfiguration.getFiles()\n"
                + "                }\n"
                + "            }\n"
                + "        }\n"
                + "    }\n"
                + "}\n"
                + "EOF\n"
                + "sh ./gradlew resolveTestRuntimeDependencies testClasses "
                + "--init-script /tmp/resolve-test-runtime.gradle --no-daemon --console=plain");

        return List.copyOf(command);
    }

    public List<String> buildTestExecutionCommand(Path projectWorkspace, String gradleVolumeName,
                                                  String testClassName) {
        if (projectWorkspace == null || gradleVolumeName == null || gradleVolumeName.isBlank()
                || testClassName == null || testClassName.isBlank()) {
            throw new IllegalArgumentException("Project workspace, Gradle volume and test class are required");
        }

        List<String> command = this.buildBaseCommand(projectWorkspace, gradleVolumeName);

        command.add("--network");
        command.add("none");

        command.add(this.dockerExecutionProperties.image());
        command.add("sh");
        command.add("./gradlew");
        command.add("test");
        command.add("--tests");
        command.add(testClassName);
        command.add("--no-daemon");
        command.add("--offline");
        command.add("--console=plain");

        return List.copyOf(command);
    }

    private List<String> buildBaseCommand(Path projectWorkspace, String gradleVolumeName) {
        List<String> command = new ArrayList<>();

        command.add("docker");
        command.add("run");
        command.add("--rm");
        command.add("--user");
        command.add(CONTAINER_USER);
        command.add("--memory");
        command.add(this.dockerExecutionProperties.memoryLimit());
        command.add("--cpus");
        command.add(String.valueOf(this.dockerExecutionProperties.cpuLimit()));
        command.add("--pids-limit");
        command.add(String.valueOf(this.dockerExecutionProperties.pidsLimit()));
        command.add("--cap-drop");
        command.add("ALL");
        command.add("--security-opt");
        command.add("no-new-privileges");
        command.add("--read-only");
        command.add("--tmpfs");
        command.add("/tmp:rw,noexec,nosuid,size=64m");
        command.add("--env");
        command.add("GRADLE_USER_HOME=" + CONTAINER_GRADLE_HOME);
        command.add("--mount");
        command.add(this.buildReadWriteMount(projectWorkspace, CONTAINER_WORKSPACE));
        command.add("--mount");
        command.add("type=volume,source=" + gradleVolumeName + ",target=" + CONTAINER_GRADLE_HOME);
        command.add("--workdir");
        command.add(CONTAINER_WORKSPACE);

        return command;
    }

    private String buildReadWriteMount(Path source, String target) {
        return "type=bind,source=" + source.toAbsolutePath().normalize() + ",target=" + target;
    }

    private String buildReadOnlyMount(Path source, String target) {
        return this.buildReadWriteMount(source, target) + ",readonly";
    }
}
