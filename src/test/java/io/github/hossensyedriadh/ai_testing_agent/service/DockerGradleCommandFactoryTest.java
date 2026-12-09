package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.configuration.DockerExecutionProperties;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.nio.file.Path;
import java.util.List;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DockerGradleCommandFactoryTest {
    @Mock
    private DockerExecutionProperties dockerExecutionProperties;

    @InjectMocks
    private DockerGradleCommandFactory commandFactory;

    @Test
    void buildDependencyPreparationCommandCreatesExpectedDockerCommand() {
        when(this.dockerExecutionProperties.image()).thenReturn("eclipse-temurin:25-jdk");
        when(this.dockerExecutionProperties.memoryLimit()).thenReturn("2g");
        when(this.dockerExecutionProperties.cpuLimit()).thenReturn(2.0);
        when(this.dockerExecutionProperties.pidsLimit()).thenReturn(256);

        Path projectWorkspace = Path.of("C:/temp/project");
        Path credentialsFile = Path.of("C:/temp/credentials.properties");

        List<String> command = this.commandFactory.buildDependencyPreparationCommand(
                projectWorkspace, "ai-testing-agent-gradle-test", credentialsFile);

        Assertions.assertEquals("docker", command.getFirst());
        Assertions.assertTrue(command.contains("--rm"));
        Assertions.assertTrue(command.contains("--user"));
        Assertions.assertTrue(command.contains("10001:10001"));
        Assertions.assertTrue(command.contains("--memory"));
        Assertions.assertTrue(command.contains("2g"));
        Assertions.assertTrue(command.contains("--cpus"));
        Assertions.assertTrue(command.contains("2.0"));
        Assertions.assertTrue(command.contains("--pids-limit"));
        Assertions.assertTrue(command.contains("256"));
        Assertions.assertTrue(command.contains("--cap-drop"));
        Assertions.assertTrue(command.contains("ALL"));
        Assertions.assertTrue(command.contains("--security-opt"));
        Assertions.assertTrue(command.contains("no-new-privileges"));
        Assertions.assertTrue(command.contains("--read-only"));
        Assertions.assertTrue(command.contains("GRADLE_USER_HOME=/gradle-home"));
        Assertions.assertTrue(command.contains(
                "type=volume,source=ai-testing-agent-gradle-test,target=/gradle-home"));
        Assertions.assertTrue(command.contains(
                "type=bind,source=" + credentialsFile.toAbsolutePath().normalize()
                        + ",target=/tmp/gradle.properties,readonly"));

        int imageIndex = command.indexOf("eclipse-temurin:25-jdk");

        Assertions.assertEquals("sh", command.get(imageIndex + 1));
        Assertions.assertEquals("-c", command.get(imageIndex + 2));
        Assertions.assertTrue(command.get(imageIndex + 3).contains("trap "));
        Assertions.assertTrue(command.get(imageIndex + 3).contains("rm -f"));
        Assertions.assertTrue(command.get(imageIndex + 3).contains("gradle.properties"));
        Assertions.assertTrue(command.get(imageIndex + 3).contains("testClasses"));
        Assertions.assertFalse(command.contains("--network"));

        String preparationScript = command.get(imageIndex + 3);

        Assertions.assertTrue(preparationScript.contains("resolveTestRuntimeDependencies"));
        Assertions.assertTrue(preparationScript.contains("testClasses"));
        Assertions.assertTrue(preparationScript.contains("testRuntimeClasspath"));
        Assertions.assertTrue(preparationScript.contains("runtimeConfiguration.getFiles()"));
        Assertions.assertTrue(preparationScript.contains("--init-script"));
        Assertions.assertFalse(preparationScript.contains("gradlew test "));
    }

    @Test
    void buildTestExecutionCommandDisablesNetworkAndUsesOfflineMode() {
        when(this.dockerExecutionProperties.image()).thenReturn("eclipse-temurin:25-jdk");
        when(this.dockerExecutionProperties.memoryLimit()).thenReturn("2g");
        when(this.dockerExecutionProperties.cpuLimit()).thenReturn(2.0);
        when(this.dockerExecutionProperties.pidsLimit()).thenReturn(256);

        Path projectWorkspace = Path.of("C:/temp/project");

        List<String> command = this.commandFactory.buildTestExecutionCommand(
                projectWorkspace, "ai-testing-agent-gradle-test",
                "io.github.example.AccountServiceImplTest");

        Assertions.assertEquals("docker", command.getFirst());
        Assertions.assertTrue(command.contains("--network"));
        Assertions.assertTrue(command.contains("none"));
        Assertions.assertTrue(command.contains("--offline"));
        Assertions.assertTrue(command.contains("--no-daemon"));
        Assertions.assertTrue(command.contains("test"));
        Assertions.assertTrue(command.contains("--tests"));
        Assertions.assertTrue(command.contains("io.github.example.AccountServiceImplTest"));
        Assertions.assertTrue(command.contains(
                "type=volume,source=ai-testing-agent-gradle-test,target=/gradle-home"));
        Assertions.assertEquals(2, command.stream().filter("--mount"::equals).count());
        Assertions.assertTrue(command.stream().anyMatch(argument -> argument.contains("type=volume,source=ai-testing-agent-gradle-test")));
        Assertions.assertFalse(command.stream().anyMatch(argument -> argument.contains("gradle.properties") || argument.contains("credentials.properties")));
    }

    @Test
    void buildDependencyPreparationCommandRejectsNullProjectWorkspace() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.commandFactory.buildDependencyPreparationCommand(
                        null, "gradle-volume", Path.of("credentials.properties")));
    }

    @Test
    void buildDependencyPreparationCommandRejectsBlankVolumeName() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.commandFactory.buildDependencyPreparationCommand(
                        Path.of("project"), " ", Path.of("credentials.properties")));
    }

    @Test
    void buildDependencyPreparationCommandRejectsNullCredentialsFile() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.commandFactory.buildDependencyPreparationCommand(
                        Path.of("project"), "gradle-volume", null));
    }

    @Test
    void buildTestExecutionCommandRejectsNullProjectWorkspace() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.commandFactory.buildTestExecutionCommand(
                        null, "gradle-volume", "ExampleTest"));
    }

    @Test
    void buildTestExecutionCommandRejectsBlankVolumeName() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.commandFactory.buildTestExecutionCommand(
                        Path.of("project"), " ", "ExampleTest"));
    }

    @Test
    void buildTestExecutionCommandRejectsBlankTestClassName() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.commandFactory.buildTestExecutionCommand(
                        Path.of("project"), "gradle-volume", " "));
    }
}
