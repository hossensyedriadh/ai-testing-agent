package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.configuration.ProjectWorkspaceProperties;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestClass;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestExecutionResult;
import io.github.hossensyedriadh.ai_testing_agent.model.TestMethodExecutionResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@Service
public class GeneratedTestExecutionService {
    private final ProjectWorkspaceProperties workspaceProperties;
    private final Duration executionTimeout;
    private final GradleTestReportParser testReportParser;
    private final DockerProjectWorkspaceService dockerProjectWorkspaceService;
    private final DockerGradleUserHomeService dockerGradleUserHomeService;
    private final DockerGradleCommandFactory dockerGradleCommandFactory;
    private final DockerCommandExecutor dockerCommandExecutor;
    private final GradleCredentialsService gradleCredentialsService;

    @Autowired
    public GeneratedTestExecutionService(ProjectWorkspaceProperties workspaceProperties, GradleTestReportParser testReportParser,
                                         DockerProjectWorkspaceService dockerProjectWorkspaceService, DockerGradleUserHomeService dockerGradleUserHomeService,
                                         DockerGradleCommandFactory dockerGradleCommandFactory, DockerCommandExecutor dockerCommandExecutor,
                                         GradleCredentialsService gradleCredentialsService) {
        this(workspaceProperties, Duration.ofMinutes(10), testReportParser, dockerProjectWorkspaceService, dockerGradleUserHomeService, dockerGradleCommandFactory,
                dockerCommandExecutor, gradleCredentialsService);
    }

    GeneratedTestExecutionService(ProjectWorkspaceProperties workspaceProperties, Duration executionTimeout, GradleTestReportParser testReportParser,
                                  DockerProjectWorkspaceService dockerProjectWorkspaceService, DockerGradleUserHomeService dockerGradleUserHomeService,
                                  DockerGradleCommandFactory dockerGradleCommandFactory, DockerCommandExecutor dockerCommandExecutor,
                                  GradleCredentialsService gradleCredentialsService) {
        this.workspaceProperties = workspaceProperties;
        this.executionTimeout = executionTimeout;
        this.testReportParser = testReportParser;
        this.dockerProjectWorkspaceService = dockerProjectWorkspaceService;
        this.dockerGradleUserHomeService = dockerGradleUserHomeService;
        this.dockerGradleCommandFactory = dockerGradleCommandFactory;
        this.dockerCommandExecutor = dockerCommandExecutor;
        this.gradleCredentialsService = gradleCredentialsService;
    }

    Path resolveProjectRoot(String generatedTestFilePath) throws IOException {
        Path workspaceRoot = this.workspaceProperties.root().toRealPath();

        Path testFile = Path.of(generatedTestFilePath);

        if (!testFile.isAbsolute()) {
            testFile = workspaceRoot.resolve(testFile);
        }

        testFile = testFile.normalize();

        if (!testFile.startsWith(workspaceRoot)) {
            throw new IllegalArgumentException("Generated test file is outside the project workspace");
        }

        testFile = testFile.toRealPath();

        if (!testFile.startsWith(workspaceRoot) || !Files.isRegularFile(testFile)) {
            throw new IllegalArgumentException("Invalid generated test file path");
        }

        Path relativePath = workspaceRoot.relativize(testFile);

        if (relativePath.getNameCount() < 2) {
            throw new IllegalArgumentException("Generated test file must belong to an independent Gradle project");
        }

        Path projectRoot = workspaceRoot.resolve(relativePath.getName(0)).toRealPath();

        if (!projectRoot.getParent().equals(workspaceRoot)) {
            throw new IllegalArgumentException("Invalid Gradle project directory");
        }

        boolean hasGradleWrapper = Files.isRegularFile(projectRoot.resolve("gradlew"))
                || Files.isRegularFile(projectRoot.resolve("gradlew.bat"));

        boolean hasSettingsFile = Files.isRegularFile(projectRoot.resolve("settings.gradle"))
                || Files.isRegularFile(projectRoot.resolve("settings.gradle.kts"));

        boolean hasBuildFile = Files.isRegularFile(projectRoot.resolve("build.gradle"))
                || Files.isRegularFile(projectRoot.resolve("build.gradle.kts"));

        if (!hasGradleWrapper || !hasSettingsFile || !hasBuildFile) {
            throw new IllegalArgumentException("Directory is not an independent Gradle project");
        }

        return projectRoot;
    }

    String resolveTestClassName(GeneratedTestClass generatedTestClass) {
        if (generatedTestClass == null || generatedTestClass.packageName() == null
                || generatedTestClass.className() == null) {
            throw new IllegalArgumentException("Generated test class and its package and class names are required");
        }

        String packageName = generatedTestClass.packageName();
        String className = generatedTestClass.className();

        if (!packageName.matches("[a-zA-Z_$][a-zA-Z0-9_$]*(\\.[a-zA-Z_$][a-zA-Z0-9_$]*)*")) {
            throw new IllegalArgumentException("Invalid generated test package name: " + packageName);
        }

        if (!className.matches("[a-zA-Z_$][a-zA-Z0-9_$]*")) {
            throw new IllegalArgumentException("Invalid generated test class name: " + className);
        }

        return packageName + "." + className;
    }

    public GeneratedTestExecutionResult execute(GeneratedTestClass generatedTestClass,
                                                String generatedTestFilePath) throws IOException, InterruptedException {
        Path projectRoot = this.resolveProjectRoot(generatedTestFilePath);
        String testClassName = this.resolveTestClassName(generatedTestClass);

        this.validateGeneratedTestFile(projectRoot, generatedTestFilePath, generatedTestClass);

        Path temporaryWorkspace = null;
        Path credentialsFile = null;
        String gradleVolumeName = null;
        Throwable failure = null;

        try {
            temporaryWorkspace = this.dockerProjectWorkspaceService.createWorkspace(projectRoot);
            credentialsFile = this.gradleCredentialsService.createTemporaryCredentialsFile();
            gradleVolumeName = this.dockerGradleUserHomeService.createGradleUserHome();

            DockerCommandExecutor.DockerCommandResult preparationResult;

            try {
                List<String> preparationCommand = this.dockerGradleCommandFactory.buildDependencyPreparationCommand(
                        temporaryWorkspace, gradleVolumeName, credentialsFile);

                preparationResult = this.dockerCommandExecutor.execute(preparationCommand, this.executionTimeout);
            } finally {
                this.gradleCredentialsService.deleteTemporaryCredentialsFile(credentialsFile);
                credentialsFile = null;
            }

            if (preparationResult.timedOut() || preparationResult.exitCode() != 0) {
                return new GeneratedTestExecutionResult(projectRoot.toString(), false, false,
                        preparationResult.timedOut(), preparationResult.exitCode(), preparationResult.duration(),
                        preparationResult.output(), this.extractErrors(preparationResult.output()), List.of());
            }

            Path reportsDirectory = temporaryWorkspace.resolve("build/test-results/test");
            this.clearTestReports(reportsDirectory);

            List<String> executionCommand = this.dockerGradleCommandFactory.buildTestExecutionCommand(
                    temporaryWorkspace, gradleVolumeName, testClassName);

            DockerCommandExecutor.DockerCommandResult executionResult = this.dockerCommandExecutor.execute(
                    executionCommand, this.executionTimeout);

            List<String> output = new ArrayList<>(preparationResult.output());
            output.addAll(executionResult.output());

            List<TestMethodExecutionResult> testResults = executionResult.timedOut()
                    ? List.of()
                    : this.testReportParser.parse(reportsDirectory);

            return new GeneratedTestExecutionResult(projectRoot.toString(), true,
                    executionResult.exitCode() == 0, executionResult.timedOut(), executionResult.exitCode(),
                    preparationResult.duration().plus(executionResult.duration()), output,
                    executionResult.exitCode() == 0 ? List.of() : this.extractErrors(executionResult.output()),
                    testResults);
        } catch (IOException | InterruptedException | RuntimeException | Error exception) {
            failure = exception;
            throw exception;
        } finally {
            this.cleanup(temporaryWorkspace, credentialsFile, gradleVolumeName, failure);
        }
    }

    void validateGeneratedTestFile(Path projectRoot, String generatedTestFilePath,
                                   GeneratedTestClass generatedTestClass) throws IOException {
        Path workspaceRoot = this.workspaceProperties.root().toRealPath();

        Path testFile = Path.of(generatedTestFilePath);

        if (!testFile.isAbsolute()) {
            testFile = workspaceRoot.resolve(testFile);
        }

        testFile = testFile.toRealPath();

        if (!testFile.startsWith(workspaceRoot) || !Files.isRegularFile(testFile)) {
            throw new IllegalArgumentException("Invalid generated test file path");
        }

        Path expectedTestFile = projectRoot.resolve("src/test/java")
                .resolve(generatedTestClass.packageName().replace('.', '/'))
                .resolve(generatedTestClass.className() + ".java").normalize();

        if (!expectedTestFile.startsWith(projectRoot) || !Files.isRegularFile(expectedTestFile)) {
            throw new IllegalArgumentException("Expected generated test file does not exist");
        }

        expectedTestFile = expectedTestFile.toRealPath();

        if (!expectedTestFile.startsWith(projectRoot)) {
            throw new IllegalArgumentException("Generated test file resolves outside the Gradle project");
        }

        if (!testFile.equals(expectedTestFile)) {
            throw new IllegalArgumentException("Generated test file does not match the requested test class");
        }
    }

    private void cleanup(Path temporaryWorkspace, Path credentialsFile, String gradleVolumeName,
                         Throwable failure) throws IOException, InterruptedException {
        Exception cleanupFailure = null;

        try {
            this.gradleCredentialsService.deleteTemporaryCredentialsFile(credentialsFile);
        } catch (Exception exception) {
            cleanupFailure = exception;
        }

        try {
            this.dockerGradleUserHomeService.deleteGradleUserHome(gradleVolumeName);
        } catch (Exception exception) {
            if (cleanupFailure == null) {
                cleanupFailure = exception;
            } else {
                cleanupFailure.addSuppressed(exception);
            }
        }

        try {
            this.dockerProjectWorkspaceService.deleteWorkspace(temporaryWorkspace);
        } catch (Exception exception) {
            if (cleanupFailure == null) {
                cleanupFailure = exception;
            } else {
                cleanupFailure.addSuppressed(exception);
            }
        }

        if (cleanupFailure != null) {
            if (failure != null) {
                failure.addSuppressed(cleanupFailure);
            } else if (cleanupFailure instanceof IOException ioException) {
                throw ioException;
            } else if (cleanupFailure instanceof InterruptedException interruptedException) {
                throw interruptedException;
            } else {
                throw (RuntimeException) cleanupFailure;
            }
        }
    }

    private void clearTestReports(Path reportsDirectory) throws IOException {
        if (!Files.isDirectory(reportsDirectory, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }

        try (var files = Files.list(reportsDirectory)) {
            for (Path reportFile : files
                    .filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                    .filter(path -> path.getFileName().toString().startsWith("TEST-")
                            && path.getFileName().toString().endsWith(".xml"))
                    .toList()) {
                Files.delete(reportFile);
            }
        }
    }

    List<String> extractErrors(List<String> output) {
        return output.stream()
                .filter(line -> line.contains(" error:")
                        || line.contains(" FAILED")
                        || line.contains("Exception")
                        || line.contains("What went wrong:")
                        || line.contains("Could not ")
                        || line.contains("Execution failed for"))
                .toList();
    }
}
