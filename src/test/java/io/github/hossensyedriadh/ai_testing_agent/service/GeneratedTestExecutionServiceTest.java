package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.configuration.ProjectWorkspaceProperties;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestClass;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestExecutionResult;
import io.github.hossensyedriadh.ai_testing_agent.model.TestMethodExecutionResult;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class GeneratedTestExecutionServiceTest {
    @TempDir
    Path workspaceRoot;

    @Mock
    private DockerProjectWorkspaceService dockerProjectWorkspaceService;

    @Mock
    private DockerGradleUserHomeService dockerGradleUserHomeService;

    @Mock
    private DockerGradleCommandFactory dockerGradleCommandFactory;

    @Mock
    private DockerCommandExecutor dockerCommandExecutor;

    @Mock
    private GradleCredentialsService gradleCredentialsService;

    private GeneratedTestExecutionService executionService;

    private Path temporaryWorkspace;
    private Path credentialsFile;

    private final String gradleVolumeName = "ai-testing-agent-gradle-test";
    private final List<String> preparationCommand = List.of("docker", "prepare");
    private final List<String> executionCommand = List.of("docker", "test");

    @BeforeEach
    void setUp() throws IOException, InterruptedException {
        this.temporaryWorkspace = Files.createTempDirectory(this.workspaceRoot, "docker-copy-");
        this.credentialsFile = this.workspaceRoot.resolve("credentials.properties");
        Files.createFile(this.credentialsFile);

        this.executionService = new GeneratedTestExecutionService(
                new ProjectWorkspaceProperties(this.workspaceRoot),
                Duration.ofSeconds(30),
                new GradleTestReportParser(),
                this.dockerProjectWorkspaceService,
                this.dockerGradleUserHomeService,
                this.dockerGradleCommandFactory,
                this.dockerCommandExecutor,
                this.gradleCredentialsService
        );
    }

    @Test
    void resolveProjectRootReturnsIndependentGradleProjectRoot() throws IOException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        Path result = this.executionService.resolveProjectRoot(testFile.toString());

        Assertions.assertEquals(projectRoot.toRealPath(), result);
    }

    @Test
    void resolveProjectRootRejectsFileOutsideWorkspace() throws IOException {
        Path outsideFile = Files.createTempFile("GeneratedTest", ".java");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.executionService.resolveProjectRoot(outsideFile.toString()));
    }

    @Test
    void resolveProjectRootRejectsDirectoryWithoutGradleWrapper() throws IOException {
        Path projectRoot = Files.createDirectories(this.workspaceRoot.resolve("cbs"));

        Files.createFile(projectRoot.resolve("settings.gradle.kts"));
        Files.createFile(projectRoot.resolve("build.gradle.kts"));

        Path testFile = this.createTestFile(projectRoot);

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.executionService.resolveProjectRoot(testFile.toString()));
    }

    @Test
    void resolveProjectRootRejectsDirectoryWithoutSettingsFile() throws IOException {
        Path projectRoot = Files.createDirectories(this.workspaceRoot.resolve("cbs"));

        Files.createFile(projectRoot.resolve("gradlew"));
        Files.createFile(projectRoot.resolve("build.gradle.kts"));

        Path testFile = this.createTestFile(projectRoot);

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.executionService.resolveProjectRoot(testFile.toString()));
    }

    @Test
    void resolveProjectRootRejectsDirectoryWithoutBuildFile() throws IOException {
        Path projectRoot = Files.createDirectories(this.workspaceRoot.resolve("cbs"));

        Files.createFile(projectRoot.resolve("gradlew"));
        Files.createFile(projectRoot.resolve("settings.gradle.kts"));

        Path testFile = this.createTestFile(projectRoot);

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.executionService.resolveProjectRoot(testFile.toString()));
    }

    @Test
    void resolveProjectRootRejectsWorkspaceRootAsProject() throws IOException {
        Files.createFile(this.workspaceRoot.resolve("gradlew"));
        Files.createFile(this.workspaceRoot.resolve("settings.gradle.kts"));
        Files.createFile(this.workspaceRoot.resolve("build.gradle.kts"));

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.executionService.resolveProjectRoot(this.workspaceRoot.toString()));
    }

    @Test
    void resolveTestClassNameReturnsFullyQualifiedClassName() {
        GeneratedTestClass generatedTestClass = this.generatedTestClass(
                "io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest");

        Assertions.assertEquals("io.github.hossensyedriadh.cbs.account.AccountServiceImplTest",
                this.executionService.resolveTestClassName(generatedTestClass));
    }

    @Test
    void resolveTestClassNameRejectsInvalidPackageName() {
        GeneratedTestClass generatedTestClass = this.generatedTestClass("io.github..cbs", "AccountServiceImplTest");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.executionService.resolveTestClassName(generatedTestClass));
    }

    @Test
    void resolveTestClassNameRejectsInvalidClassName() {
        GeneratedTestClass generatedTestClass = this.generatedTestClass("io.github.cbs", "AccountServiceImplTest.java");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.executionService.resolveTestClassName(generatedTestClass));
    }

    @Test
    void validateGeneratedTestFileAcceptsMatchingTestFile() throws IOException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        GeneratedTestClass generatedTestClass = this.generatedTestClass(
                "io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest");

        Assertions.assertDoesNotThrow(() -> this.executionService.validateGeneratedTestFile(
                projectRoot, testFile.toString(), generatedTestClass));
    }

    @Test
    void validateGeneratedTestFileRejectsMissingExpectedFile() throws IOException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        GeneratedTestClass generatedTestClass = this.generatedTestClass(
                "io.github.hossensyedriadh.cbs.account", "AnotherTest");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.executionService.validateGeneratedTestFile(
                        projectRoot, testFile.toString(), generatedTestClass));
    }

    @Test
    void validateGeneratedTestFileRejectsFileOutsideWorkspace() throws IOException {
        Path projectRoot = this.createGradleProject("cbs");
        Path outsideFile = Files.createTempFile("GeneratedTest", ".java");

        GeneratedTestClass generatedTestClass = this.generatedTestClass(
                "io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.executionService.validateGeneratedTestFile(
                        projectRoot, outsideFile.toString(), generatedTestClass));
    }

    @Test
    void extractErrorsReturnsDiagnosticLines() {
        List<String> output = List.of(
                "> Task :compileJava",
                "Some normal output",
                "AccountServiceImplTest.java:15: error: cannot find symbol",
                "Execution failed for task ':compileTestJava'.",
                "What went wrong:",
                "Could not resolve dependency",
                "AccountServiceImplTest > shouldActivateAccount FAILED",
                "java.lang.IllegalStateException: unexpected state"
        );

        List<String> errors = this.executionService.extractErrors(output);

        Assertions.assertEquals(List.of(
                "AccountServiceImplTest.java:15: error: cannot find symbol",
                "Execution failed for task ':compileTestJava'.",
                "What went wrong:",
                "Could not resolve dependency",
                "AccountServiceImplTest > shouldActivateAccount FAILED",
                "java.lang.IllegalStateException: unexpected state"
        ), errors);
    }

    @Test
    void extractErrorsReturnsEmptyListWhenNoErrorsExist() {
        List<String> output = List.of(
                "> Task :compileJava",
                "> Task :compileTestJava",
                "BUILD SUCCESSFUL"
        );

        Assertions.assertTrue(this.executionService.extractErrors(output).isEmpty());
    }

    @Test
    void executeReturnsParsedPassedTestResults() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        this.configureExecution("""
                <testsuite tests="1" failures="0" errors="0" skipped="0">
                    <testcase classname="io.github.hossensyedriadh.cbs.account.AccountServiceImplTest" name="shouldActivateAccount"/>
                </testsuite>
                """, 0);

        GeneratedTestExecutionResult result = this.executionService.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString()
        );

        Assertions.assertTrue(result.compilationSuccessful());
        Assertions.assertTrue(result.executionSuccessful());
        Assertions.assertFalse(result.timedOut());
        Assertions.assertEquals(1, result.testResults().size());
        Assertions.assertEquals("shouldActivateAccount", result.testResults().getFirst().methodName());
        Assertions.assertEquals("PASSED", result.testResults().getFirst().status());
        Assertions.assertEquals(projectRoot.toString(), result.projectPath());

        Assertions.assertEquals(Duration.ofSeconds(3), result.duration());
        Assertions.assertTrue(result.output().contains("Preparation output"));
        Assertions.assertTrue(result.output().contains("Test execution output"));

        Mockito.verify(this.gradleCredentialsService).deleteTemporaryCredentialsFile(this.credentialsFile);
        Mockito.verify(this.dockerGradleUserHomeService).deleteGradleUserHome(this.gradleVolumeName);
        Mockito.verify(this.dockerProjectWorkspaceService).deleteWorkspace(this.temporaryWorkspace);
    }

    @Test
    void executeReturnsParsedFailedTestResults() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        this.configureExecution("""
                <testsuite tests="1" failures="1" errors="0" skipped="0">
                    <testcase classname="io.github.hossensyedriadh.cbs.account.AccountServiceImplTest" name="shouldActivateAccount">
                        <failure message="Expected ACTIVE but was INACTIVE" type="org.opentest4j.AssertionFailedError">
                            Assertion failed
                        </failure>
                    </testcase>
                </testsuite>
                """, 1);

        GeneratedTestExecutionResult result = this.executionService.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString()
        );

        Assertions.assertTrue(result.compilationSuccessful());
        Assertions.assertFalse(result.executionSuccessful());
        Assertions.assertEquals(1, result.testResults().size());

        TestMethodExecutionResult testResult = result.testResults().getFirst();

        Assertions.assertEquals("FAILED", testResult.status());
        Assertions.assertEquals("Expected ACTIVE but was INACTIVE", testResult.failureMessage());
        Assertions.assertEquals("org.opentest4j.AssertionFailedError", testResult.exceptionType());
        Assertions.assertTrue(testResult.stackTrace().contains("Assertion failed"));
    }

    @Test
    void executeReturnsPreparationFailureWithoutRunningTests() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        this.configureDockerResources();

        Mockito.when(this.dockerCommandExecutor.execute(
                        ArgumentMatchers.eq(this.preparationCommand), ArgumentMatchers.any(Duration.class)))
                .thenReturn(new DockerCommandExecutor.DockerCommandResult(
                        1, Duration.ofSeconds(2),
                        List.of("Execution failed for task ':compileTestJava'."), false));

        GeneratedTestExecutionResult result = this.executionService.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString());

        Assertions.assertFalse(result.compilationSuccessful());
        Assertions.assertFalse(result.executionSuccessful());
        Assertions.assertFalse(result.timedOut());
        Assertions.assertEquals(1, result.exitCode());
        Assertions.assertTrue(result.testResults().isEmpty());
        Assertions.assertEquals(List.of("Execution failed for task ':compileTestJava'."), result.errors());

        Mockito.verify(this.dockerCommandExecutor, Mockito.times(1))
                .execute(ArgumentMatchers.anyList(), ArgumentMatchers.any(Duration.class));
        Mockito.verify(this.dockerGradleCommandFactory, Mockito.never())
                .buildTestExecutionCommand(ArgumentMatchers.any(Path.class), Mockito.anyString(), Mockito.anyString());
    }

    @Test
    void executeReturnsPreparationTimeoutWithoutRunningTests() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        this.configureDockerResources();

        Mockito.when(this.dockerCommandExecutor.execute(
                        ArgumentMatchers.eq(this.preparationCommand), ArgumentMatchers.any(Duration.class)))
                .thenReturn(new DockerCommandExecutor.DockerCommandResult(
                        -1, Duration.ofSeconds(30), List.of("Preparation started"), true));

        GeneratedTestExecutionResult result = this.executionService.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString()
        );

        Assertions.assertFalse(result.compilationSuccessful());
        Assertions.assertFalse(result.executionSuccessful());
        Assertions.assertTrue(result.timedOut());
        Assertions.assertEquals(-1, result.exitCode());
        Assertions.assertTrue(result.testResults().isEmpty());

        Mockito.verify(this.dockerCommandExecutor, Mockito.times(1))
                .execute(ArgumentMatchers.anyList(), ArgumentMatchers.any(Duration.class));
    }

    @Test
    void executeReturnsEmptyTestResultsWhenExecutionTimesOut() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        this.configureDockerResources();
        this.configureTestExecutionCommand();

        Mockito.when(this.dockerCommandExecutor.execute(
                        ArgumentMatchers.eq(this.preparationCommand), ArgumentMatchers.any(Duration.class)))
                .thenReturn(this.commandResult(0, Duration.ofSeconds(1), List.of("Preparation output"), false));

        Mockito.when(this.dockerCommandExecutor.execute(
                        ArgumentMatchers.eq(this.executionCommand), ArgumentMatchers.any(Duration.class)))
                .thenReturn(this.commandResult(-1, Duration.ofSeconds(30), List.of("Test execution output"), true));

        GeneratedTestExecutionResult result = this.executionService.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString()
        );

        Assertions.assertTrue(result.compilationSuccessful());
        Assertions.assertTrue(result.timedOut());
        Assertions.assertFalse(result.executionSuccessful());
        Assertions.assertTrue(result.testResults().isEmpty());
    }

    @Test
    void executeClearsPreviousTestReportsBeforeExecution() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        Path reportsDirectory = this.temporaryWorkspace.resolve("build/test-results/test");
        Files.createDirectories(reportsDirectory);

        Path oldReport = reportsDirectory.resolve("TEST-OldTest.xml");
        Files.writeString(oldReport, """
                <testsuite tests="1">
                    <testcase classname="OldTest" name="shouldNotAppear"/>
                </testsuite>
                """);

        this.configureExecution("""
                <testsuite tests="1" failures="0" errors="0" skipped="0">
                    <testcase classname="io.github.hossensyedriadh.cbs.account.AccountServiceImplTest" name="shouldActivateAccount"/>
                </testsuite>
                """, 0);

        GeneratedTestExecutionResult result = this.executionService.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString()
        );

        Assertions.assertEquals(1, result.testResults().size());
        Assertions.assertEquals("shouldActivateAccount", result.testResults().getFirst().methodName());
        Assertions.assertFalse(Files.exists(oldReport));
    }

    @Test
    void executeUsesIsolatedWorkspaceForBothDockerCommands() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        this.configureExecution("""
                <testsuite tests="1" failures="0" errors="0" skipped="0">
                    <testcase classname="io.github.hossensyedriadh.cbs.account.AccountServiceImplTest" name="shouldActivateAccount"/>
                </testsuite>
                """, 0);

        this.executionService.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString()
        );

        Mockito.verify(this.dockerGradleCommandFactory).buildDependencyPreparationCommand(
                this.temporaryWorkspace, this.gradleVolumeName, this.credentialsFile);

        Mockito.verify(this.dockerGradleCommandFactory).buildTestExecutionCommand(
                this.temporaryWorkspace, this.gradleVolumeName,
                "io.github.hossensyedriadh.cbs.account.AccountServiceImplTest");
    }

    @Test
    void executeDeletesCredentialsBeforeRunningTests() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        this.configureDockerResources();
        this.configureTestExecutionCommand();

        Mockito.when(this.dockerCommandExecutor.execute(
                        ArgumentMatchers.eq(this.preparationCommand), ArgumentMatchers.any(Duration.class)))
                .thenReturn(this.commandResult(0, Duration.ofSeconds(1), List.of("Preparation output"), false));

        Mockito.when(this.dockerCommandExecutor.execute(
                        ArgumentMatchers.eq(this.executionCommand), ArgumentMatchers.any(Duration.class)))
                .thenAnswer(invocation -> {
                    Mockito.verify(this.gradleCredentialsService).deleteTemporaryCredentialsFile(this.credentialsFile);

                    return this.commandResult(0, Duration.ofSeconds(2), List.of("Test execution output"), false);
                });

        this.executionService.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString()
        );

        Mockito.verify(this.gradleCredentialsService, Mockito.times(1))
                .deleteTemporaryCredentialsFile(this.credentialsFile);
    }

    @Test
    void executeCleansUpResourcesWhenPreparationThrowsException() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        this.configureDockerResources();

        Mockito.when(this.dockerCommandExecutor.execute(
                        ArgumentMatchers.eq(this.preparationCommand), ArgumentMatchers.any(Duration.class)))
                .thenThrow(new IOException("Docker execution failed"));

        Assertions.assertThrows(IOException.class, () -> this.executionService.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString()
        ));

        Mockito.verify(this.gradleCredentialsService).deleteTemporaryCredentialsFile(this.credentialsFile);
        Mockito.verify(this.dockerGradleUserHomeService).deleteGradleUserHome(this.gradleVolumeName);
        Mockito.verify(this.dockerProjectWorkspaceService).deleteWorkspace(this.temporaryWorkspace);
    }

    @Test
    void executeCleansUpResourcesWhenTestExecutionThrowsException() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        this.configureDockerResources();
        this.configureTestExecutionCommand();

        Mockito.when(this.dockerCommandExecutor.execute(
                        ArgumentMatchers.eq(this.preparationCommand), ArgumentMatchers.any(Duration.class)))
                .thenReturn(this.commandResult(0, Duration.ofSeconds(1), List.of(), false));

        Mockito.when(this.dockerCommandExecutor.execute(
                        ArgumentMatchers.eq(this.executionCommand), ArgumentMatchers.any(Duration.class)))
                .thenThrow(new IOException("Docker test execution failed"));

        Assertions.assertThrows(IOException.class, () -> this.executionService.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString()
        ));

        Mockito.verify(this.gradleCredentialsService).deleteTemporaryCredentialsFile(this.credentialsFile);
        Mockito.verify(this.dockerGradleUserHomeService).deleteGradleUserHome(this.gradleVolumeName);
        Mockito.verify(this.dockerProjectWorkspaceService).deleteWorkspace(this.temporaryWorkspace);
    }

    @Test
    void executeRejectsInvalidGeneratedTestFileBeforeCreatingDockerResources() throws IOException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        GeneratedTestClass generatedTestClass = this.generatedTestClass(
                "io.github.hossensyedriadh.cbs.account", "AnotherTest");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.executionService.execute(generatedTestClass, testFile.toString()));

        Mockito.verifyNoInteractions(this.dockerProjectWorkspaceService, this.dockerGradleUserHomeService,
                this.dockerGradleCommandFactory, this.dockerCommandExecutor, this.gradleCredentialsService);
    }

    private void configureExecution(String report, int executionExitCode) throws IOException, InterruptedException {
        this.configureDockerResources();
        this.configureTestExecutionCommand();

        Mockito.when(this.dockerCommandExecutor.execute(
                        Mockito.eq(this.preparationCommand), Mockito.any(Duration.class)))
                .thenReturn(this.commandResult(0, Duration.ofSeconds(1), List.of("Preparation output"), false));

        Mockito.when(this.dockerCommandExecutor.execute(
                        Mockito.eq(this.executionCommand), Mockito.any(Duration.class)))
                .thenAnswer(invocation -> {
                    Path reportsDirectory = this.temporaryWorkspace.resolve("build/test-results/test");
                    Files.createDirectories(reportsDirectory);

                    Files.writeString(reportsDirectory.resolve("TEST-AccountServiceImplTest.xml"), report);

                    return this.commandResult(executionExitCode, Duration.ofSeconds(2),
                            List.of("Test execution output"), false);
                });
    }

    private DockerCommandExecutor.DockerCommandResult commandResult(int exitCode, Duration duration,
                                                                    List<String> output, boolean timedOut) {
        return new DockerCommandExecutor.DockerCommandResult(exitCode, duration, output, timedOut);
    }

    private Path createGradleProject(String projectName) throws IOException {
        Path projectRoot = Files.createDirectories(this.workspaceRoot.resolve(projectName));

        Files.createFile(projectRoot.resolve("gradlew"));
        Files.createFile(projectRoot.resolve("settings.gradle.kts"));
        Files.createFile(projectRoot.resolve("build.gradle.kts"));

        Path wrapperDirectory = Files.createDirectories(projectRoot.resolve("gradle/wrapper"));
        Files.createFile(wrapperDirectory.resolve("gradle-wrapper.jar"));

        return projectRoot;
    }

    private Path createTestFile(Path projectRoot) throws IOException {
        Path testDirectory = projectRoot.resolve("src/test/java/io/github/hossensyedriadh/cbs/account");
        Files.createDirectories(testDirectory);

        Path testFile = testDirectory.resolve("AccountServiceImplTest.java");
        Files.writeString(testFile, "class AccountServiceImplTest {}");

        return testFile;
    }

    private GeneratedTestClass generatedTestClass(String packageName, String className) {
        return new GeneratedTestClass("TC-001", "io.github.hossensyedriadh.cbs.account.AccountServiceImpl",
                packageName, className, "class " + className + " {}", List.of(), List.of());
    }

    private void configureDockerResources() throws IOException, InterruptedException {
        Mockito.when(this.dockerProjectWorkspaceService.createWorkspace(Mockito.any(Path.class)))
                .thenReturn(this.temporaryWorkspace);

        Mockito.when(this.dockerGradleUserHomeService.createGradleUserHome())
                .thenReturn(this.gradleVolumeName);

        Mockito.when(this.gradleCredentialsService.createTemporaryCredentialsFile())
                .thenReturn(this.credentialsFile);

        Mockito.when(this.dockerGradleCommandFactory.buildDependencyPreparationCommand(
                        Mockito.any(Path.class), Mockito.anyString(), Mockito.any(Path.class)))
                .thenReturn(this.preparationCommand);
    }

    private void configureTestExecutionCommand() {
        Mockito.when(this.dockerGradleCommandFactory.buildTestExecutionCommand(
                        Mockito.any(Path.class), Mockito.anyString(), Mockito.anyString()))
                .thenReturn(this.executionCommand);
    }
}
