package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.configuration.ProjectWorkspaceProperties;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestClass;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestExecutionResult;
import io.github.hossensyedriadh.ai_testing_agent.model.TestMethodExecutionResult;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

class GeneratedTestExecutionServiceTest {
    @TempDir
    Path workspaceRoot;

    private GeneratedTestExecutionService executionService;

    @BeforeEach
    void setUp() {
        this.executionService = new GeneratedTestExecutionService(new ProjectWorkspaceProperties(this.workspaceRoot), new GradleTestReportParser());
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

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.executionService.resolveProjectRoot(outsideFile.toString()));
    }

    @Test
    void resolveProjectRootRejectsDirectoryWithoutGradleWrapper() throws IOException {
        Path projectRoot = Files.createDirectories(this.workspaceRoot.resolve("cbs"));
        Files.createDirectories(projectRoot.resolve("src/test/java"));

        Files.createFile(projectRoot.resolve("settings.gradle.kts"));
        Files.createFile(projectRoot.resolve("build.gradle.kts"));

        Path testFile = this.createTestFile(projectRoot);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.executionService.resolveProjectRoot(testFile.toString()));
    }

    @Test
    void resolveProjectRootRejectsDirectoryWithoutSettingsFile() throws IOException {
        Path projectRoot = Files.createDirectories(this.workspaceRoot.resolve("cbs"));

        Files.createFile(projectRoot.resolve("gradlew"));
        Files.createFile(projectRoot.resolve("build.gradle.kts"));

        Path testFile = this.createTestFile(projectRoot);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.executionService.resolveProjectRoot(testFile.toString()));
    }

    @Test
    void resolveProjectRootRejectsDirectoryWithoutBuildFile() throws IOException {
        Path projectRoot = Files.createDirectories(this.workspaceRoot.resolve("cbs"));

        Files.createFile(projectRoot.resolve("gradlew"));
        Files.createFile(projectRoot.resolve("settings.gradle.kts"));

        Path testFile = this.createTestFile(projectRoot);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.executionService.resolveProjectRoot(testFile.toString()));
    }

    @Test
    void resolveProjectRootRejectsWorkspaceRootAsProject() throws IOException {
        Files.createFile(this.workspaceRoot.resolve("gradlew"));
        Files.createFile(this.workspaceRoot.resolve("settings.gradle.kts"));
        Files.createFile(this.workspaceRoot.resolve("build.gradle.kts"));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.executionService.resolveProjectRoot(this.workspaceRoot.toString()));
    }

    @Test
    void resolveTestClassNameReturnsFullyQualifiedClassName() {
        GeneratedTestClass generatedTestClass = this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest");

        Assertions.assertEquals("io.github.hossensyedriadh.cbs.account.AccountServiceImplTest", this.executionService.resolveTestClassName(generatedTestClass));
    }

    @Test
    void resolveTestClassNameRejectsInvalidPackageName() {
        GeneratedTestClass generatedTestClass = this.generatedTestClass("io.github..cbs", "AccountServiceImplTest");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.executionService.resolveTestClassName(generatedTestClass));
    }

    @Test
    void resolveTestClassNameRejectsInvalidClassName() {
        GeneratedTestClass generatedTestClass = this.generatedTestClass("io.github.cbs", "AccountServiceImplTest.java");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.executionService.resolveTestClassName(generatedTestClass));
    }

    @Test
    void validateGeneratedTestFileAcceptsMatchingTestFile() throws IOException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        GeneratedTestClass generatedTestClass = this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest");

        Assertions.assertDoesNotThrow(() -> this.executionService.validateGeneratedTestFile(projectRoot, testFile.toString(), generatedTestClass));
    }

    @Test
    void validateGeneratedTestFileRejectsMissingExpectedFile() throws IOException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        GeneratedTestClass generatedTestClass = this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AnotherTest");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.executionService.validateGeneratedTestFile(projectRoot, testFile.toString(), generatedTestClass));
    }

    @Test
    void validateGeneratedTestFileRejectsFileOutsideWorkspace() throws IOException {
        Path projectRoot = this.createGradleProject("cbs");
        Path outsideFile = Files.createTempFile("GeneratedTest", ".java");

        GeneratedTestClass generatedTestClass = this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.executionService.validateGeneratedTestFile(projectRoot, outsideFile.toString(), generatedTestClass));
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
    void executeGradleCommandCapturesStandardOutputAndError() throws IOException, InterruptedException {
        Path javaFile = this.createJavaProgram("SuccessfulProcess", """
                public class SuccessfulProcess {
                    public static void main(String[] args) {
                        System.out.println("standard output");
                        System.err.println("standard error");
                    }
                }
                """);

        GeneratedTestExecutionService.GradleProcessResult result = this.executionService.executeGradleCommand(this.workspaceRoot, List.of(this.javaExecutable(), javaFile.toString()));

        Assertions.assertEquals(0, result.exitCode());
        Assertions.assertFalse(result.timedOut());
        Assertions.assertTrue(result.output().stream().anyMatch(line -> line.contains("standard output")));
        Assertions.assertTrue(result.output().stream().anyMatch(line -> line.contains("standard error")));
        Assertions.assertFalse(result.duration().isNegative());
    }

    @Test
    void executeGradleCommandReturnsNonZeroExitCode() throws IOException, InterruptedException {
        Path javaFile = this.createJavaProgram("FailedProcess", """
                public class FailedProcess {
                    public static void main(String[] args) {
                        System.err.println("process failed");
                        System.exit(7);
                    }
                }
                """);

        GeneratedTestExecutionService.GradleProcessResult result = this.executionService.executeGradleCommand(this.workspaceRoot, List.of(this.javaExecutable(), javaFile.toString()));

        Assertions.assertEquals(7, result.exitCode());
        Assertions.assertFalse(result.timedOut());
        Assertions.assertTrue(result.output().stream().anyMatch(line -> line.contains("process failed")));
    }

    @Test
    void executeGradleCommandTerminatesProcessAfterTimeout() throws IOException, InterruptedException {
        GeneratedTestExecutionService shortTimeoutService = new GeneratedTestExecutionService(new ProjectWorkspaceProperties(this.workspaceRoot), Duration.ofSeconds(5));

        Path javaFile = this.createJavaProgram("LongRunningProcess", """
                public class LongRunningProcess {
                    public static void main(String[] args) throws InterruptedException {
                        System.out.println("process started");
                        Thread.sleep(30000);
                    }
                }
                """);

        long startTime = System.nanoTime();

        GeneratedTestExecutionService.GradleProcessResult result = shortTimeoutService.executeGradleCommand(this.workspaceRoot,
                List.of(this.javaExecutable(), javaFile.toString()));

        Duration elapsed = Duration.ofNanos(System.nanoTime() - startTime);

        Assertions.assertTrue(result.timedOut());
        Assertions.assertEquals(-1, result.exitCode());
        Assertions.assertTrue(result.output().stream().anyMatch(line -> line.contains("process started")));
        Assertions.assertTrue(elapsed.compareTo(Duration.ofSeconds(10)) < 0);
    }

    @Test
    void executeGradleCommandCleansUpProcessWhenInterrupted() throws IOException, InterruptedException {
        Path javaFile = this.createJavaProgram("InterruptedProcess", """
                public class InterruptedProcess {
                    public static void main(String[] args) throws InterruptedException {
                        System.out.println("process started");
                        Thread.sleep(30000);
                    }
                }
                """);

        AtomicBoolean interruptionPropagated = new AtomicBoolean(false);

        Thread executionThread = Thread.ofVirtual().start(() -> {
            try {
                this.executionService.executeGradleCommand(
                        this.workspaceRoot,
                        List.of(this.javaExecutable(), javaFile.toString())
                );
            } catch (InterruptedException exception) {
                interruptionPropagated.set(true);
            } catch (IOException exception) {
                throw new RuntimeException(exception);
            }
        });

        Thread.sleep(1000);
        executionThread.interrupt();
        executionThread.join(5000);

        Assertions.assertFalse(executionThread.isAlive(), "Execution thread should terminate after interruption");
        Assertions.assertTrue(interruptionPropagated.get(), "InterruptedException should propagate to the caller");
    }

    @Test
    void executeReturnsParsedPassedTestResults() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        GeneratedTestExecutionService service = this.createExecutionService(false, false, false, """
                <testsuite tests="1" failures="0" errors="0" skipped="0">
                    <testcase classname="io.github.hossensyedriadh.cbs.account.AccountServiceImplTest" name="shouldActivateAccount"/>
                </testsuite>
                """);

        GeneratedTestExecutionResult result = service.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString()
        );

        Assertions.assertTrue(result.compilationSuccessful());
        Assertions.assertTrue(result.executionSuccessful());
        Assertions.assertEquals(1, result.testResults().size());
        Assertions.assertEquals("shouldActivateAccount", result.testResults().getFirst().methodName());
        Assertions.assertEquals("PASSED", result.testResults().getFirst().status());
    }

    @Test
    void executeReturnsParsedFailedTestResults() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        GeneratedTestExecutionService service = this.createExecutionService(false, true, false, """
                <testsuite tests="1" failures="1" errors="0" skipped="0">
                    <testcase classname="io.github.hossensyedriadh.cbs.account.AccountServiceImplTest" name="shouldActivateAccount">
                        <failure message="Expected ACTIVE but was INACTIVE" type="org.opentest4j.AssertionFailedError">
                            Assertion failed
                        </failure>
                    </testcase>
                </testsuite>
                """);

        GeneratedTestExecutionResult result = service.execute(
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
    void executeReturnsEmptyTestResultsWhenExecutionTimesOut() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        GeneratedTestExecutionService service = this.createExecutionService(false, true, true, """
                <testsuite tests="1" failures="0" errors="0" skipped="0">
                    <testcase classname="ExampleTest" name="shouldActivateAccount"/>
                </testsuite>
                """);

        GeneratedTestExecutionResult result = service.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString()
        );

        Assertions.assertTrue(result.compilationSuccessful());
        Assertions.assertTrue(result.timedOut());
        Assertions.assertFalse(result.executionSuccessful());
        Assertions.assertTrue(result.testResults().isEmpty());
    }

    @Test
    void executeReturnsEmptyTestResultsWhenCompilationFails() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        GeneratedTestExecutionService service = this.createExecutionService(true, false, false, null);

        GeneratedTestExecutionResult result = service.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString()
        );

        Assertions.assertFalse(result.compilationSuccessful());
        Assertions.assertFalse(result.executionSuccessful());
        Assertions.assertTrue(result.testResults().isEmpty());
    }

    @Test
    void executeClearsPreviousTestReportsBeforeExecution() throws IOException, InterruptedException {
        Path projectRoot = this.createGradleProject("cbs");
        Path testFile = this.createTestFile(projectRoot);

        Path reportsDirectory = projectRoot.resolve("build/test-results/test");
        Files.createDirectories(reportsDirectory);

        Files.writeString(reportsDirectory.resolve("TEST-OldTest.xml"), """
                <testsuite tests="1">
                    <testcase classname="OldTest" name="shouldNotAppear"/>
                </testsuite>
                """);

        GeneratedTestExecutionService service = this.createExecutionService(false, false, false, """
                <testsuite tests="1" failures="0" errors="0" skipped="0">
                    <testcase classname="io.github.hossensyedriadh.cbs.account.AccountServiceImplTest" name="shouldActivateAccount"/>
                </testsuite>
                """);

        GeneratedTestExecutionResult result = service.execute(
                this.generatedTestClass("io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest"),
                testFile.toString()
        );

        Assertions.assertEquals(1, result.testResults().size());
        Assertions.assertEquals("shouldActivateAccount", result.testResults().getFirst().methodName());
        Assertions.assertFalse(Files.exists(reportsDirectory.resolve("TEST-OldTest.xml")));
    }

    private GeneratedTestExecutionService createExecutionService(boolean compilationFailure, boolean executionFailure, boolean executionTimeout, String report) {
        return new GeneratedTestExecutionService(new ProjectWorkspaceProperties(this.workspaceRoot), new GradleTestReportParser()) {
            private int invocationCount;

            @Override
            GradleProcessResult executeGradleCommand(Path projectRoot, List<String> command) throws IOException {
                this.invocationCount++;

                if (this.invocationCount == 1) {
                    return new GradleProcessResult(compilationFailure ? 1 : 0, Duration.ofSeconds(1),
                            List.of("Compilation output"), false);
                }

                if (this.invocationCount == 2) {
                    Path reportsDirectory = projectRoot.resolve("build/test-results/test");
                    Files.createDirectories(reportsDirectory);

                    if (report != null) {
                        Files.writeString(reportsDirectory.resolve("TEST-AccountServiceImplTest.xml"), report);
                    }

                    return new GradleProcessResult(executionTimeout ? -1 : executionFailure ? 1 : 0, Duration.ofSeconds(2),
                            List.of("Test execution output"), executionTimeout);
                }

                throw new IllegalStateException("Unexpected Gradle command invocation");
            }
        };
    }

    private Path createJavaProgram(String className, String sourceCode) throws IOException {
        Path javaFile = this.workspaceRoot.resolve(className + ".java");
        Files.writeString(javaFile, sourceCode);
        return javaFile;
    }

    private String javaExecutable() {
        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");

        return Path.of(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java").toString();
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
}
