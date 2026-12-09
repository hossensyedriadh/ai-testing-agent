package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.configuration.DockerExecutionProperties;
import io.github.hossensyedriadh.ai_testing_agent.configuration.ProjectWorkspaceProperties;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestClass;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestExecutionResult;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

class GeneratedTestExecutionIntegrationTest {
    @TempDir
    Path workspaceRoot;

    @Test
    @EnabledIfEnvironmentVariable(named = "RUN_DOCKER_INTEGRATION_TESTS", matches = "true")
    void executeRunsGeneratedTestsInsideDockerContainer() throws IOException, InterruptedException {
        Path projectRoot = this.createSampleGradleProject();
        Path testFile = this.createGeneratedTestFile(projectRoot);

        Path gradleUserHome = Files.createDirectories(this.workspaceRoot.resolve("gradle-user-home"));
        Path gradleConfiguration = Files.createDirectories(gradleUserHome.resolve(".gradle"));

        Files.writeString(gradleConfiguration.resolve("gradle.properties"), """
                nexusBuildUser=integration-test
                nexusBuildPassword=integration-test
                """);

        DockerExecutionProperties dockerProperties = new DockerExecutionProperties(
                "eclipse-temurin:25-jdk",
                "2g",
                2.0,
                256
        );

        DockerProjectWorkspaceService dockerProjectWorkspaceService = new DockerProjectWorkspaceService();
        DockerGradleUserHomeService dockerGradleUserHomeService = new DockerGradleUserHomeService(
                dockerProperties, new DockerCommandExecutor());
        DockerGradleCommandFactory dockerGradleCommandFactory = new DockerGradleCommandFactory(dockerProperties);
        DockerCommandExecutor dockerCommandExecutor = new DockerCommandExecutor();
        GradleCredentialsService gradleCredentialsService = new GradleCredentialsService(gradleUserHome);

        GeneratedTestExecutionService executionService = new GeneratedTestExecutionService(
                new ProjectWorkspaceProperties(this.workspaceRoot),
                Duration.ofMinutes(5),
                new GradleTestReportParser(),
                dockerProjectWorkspaceService,
                dockerGradleUserHomeService,
                dockerGradleCommandFactory,
                dockerCommandExecutor,
                gradleCredentialsService
        );

        GeneratedTestClass generatedTestClass = new GeneratedTestClass(
                "TC-001",
                "example.SampleService",
                "example",
                "SampleServiceTest",
                Files.readString(testFile),
                List.of(),
                List.of()
        );

        GeneratedTestExecutionResult result = executionService.execute(
                generatedTestClass,
                testFile.toString()
        );

        Assertions.assertTrue(result.compilationSuccessful(),
                () -> "Test compilation failed: " + result.output());

        Assertions.assertTrue(result.executionSuccessful(),
                () -> "Test execution failed: " + result.errors());

        Assertions.assertFalse(result.timedOut());
        Assertions.assertEquals(0, result.exitCode());
        Assertions.assertEquals(1, result.testResults().size());

        Assertions.assertEquals("shouldReturnGreeting()", result.testResults().getFirst().methodName());
        Assertions.assertEquals("PASSED", result.testResults().getFirst().status());

        Assertions.assertEquals(projectRoot.toString(), result.projectPath());
    }

    private Path createSampleGradleProject() throws IOException {
        Path projectRoot = Files.createDirectories(this.workspaceRoot.resolve("sample-project"));

        Path wrapperDirectory = Files.createDirectories(projectRoot.resolve("gradle/wrapper"));

        Path currentProjectRoot = Path.of("").toAbsolutePath().normalize();

        Files.copy(currentProjectRoot.resolve("gradlew"), projectRoot.resolve("gradlew"));
        Files.copy(currentProjectRoot.resolve("gradle/wrapper/gradle-wrapper.jar"),
                wrapperDirectory.resolve("gradle-wrapper.jar"));

        Files.writeString(wrapperDirectory.resolve("gradle-wrapper.properties"), """
                distributionBase=GRADLE_USER_HOME
                distributionPath=wrapper/dists
                distributionUrl=https\\://services.gradle.org/distributions/gradle-9.9.3-bin.zip
                networkTimeout=10000
                retries=0
                validateDistributionUrl=true
                zipStoreBase=GRADLE_USER_HOME
                zipStorePath=wrapper/dists
                """);

        Files.writeString(projectRoot.resolve("settings.gradle.kts"), """
                rootProject.name = "sample-project"
                """);

        Files.writeString(projectRoot.resolve("build.gradle.kts"), """
                plugins {
                    java
                }

                group = "example"
                version = "1.0.0"

                java {
                    toolchain {
                        languageVersion = JavaLanguageVersion.of(25)
                    }
                }

                repositories {
                    mavenCentral()
                }

                dependencies {
                    testImplementation("org.junit.jupiter:junit-jupiter:5.12.2")
                    testRuntimeOnly("org.junit.platform:junit-platform-launcher:1.12.2")
                }

                tasks.withType<Test> {
                    useJUnitPlatform()
                }
                """);

        Path mainSourceDirectory = Files.createDirectories(
                projectRoot.resolve("src/main/java/example"));

        Files.writeString(mainSourceDirectory.resolve("SampleService.java"), """
                package example;

                public class SampleService {
                    public String greet() {
                        return "Hello, world!";
                    }
                }
                """);

        return projectRoot;
    }

    private Path createGeneratedTestFile(Path projectRoot) throws IOException {
        Path testDirectory = Files.createDirectories(
                projectRoot.resolve("src/test/java/example"));

        Path testFile = testDirectory.resolve("SampleServiceTest.java");

        Files.writeString(testFile, """
                package example;

                import org.junit.jupiter.api.Test;

                import static org.junit.jupiter.api.Assertions.assertEquals;

                class SampleServiceTest {
                    @Test
                    void shouldReturnGreeting() {
                        SampleService service = new SampleService();

                        assertEquals("Hello, world!", service.greet());
                    }
                }
                """);

        return testFile;
    }
}
