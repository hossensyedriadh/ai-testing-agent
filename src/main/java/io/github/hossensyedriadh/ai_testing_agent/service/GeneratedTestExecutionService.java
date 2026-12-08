package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.configuration.ProjectWorkspaceProperties;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestClass;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestExecutionResult;
import io.github.hossensyedriadh.ai_testing_agent.model.TestMethodExecutionResult;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class GeneratedTestExecutionService {
    private static final int MAX_OUTPUT_LINES = 10_000;

    private final ProjectWorkspaceProperties workspaceProperties;
    private final Duration executionTimeout;
    private final GradleTestReportParser testReportParser;

    @Autowired
    public GeneratedTestExecutionService(ProjectWorkspaceProperties workspaceProperties, GradleTestReportParser testReportParser) {
        this(workspaceProperties, Duration.ofMinutes(10), testReportParser);
    }

    GeneratedTestExecutionService(ProjectWorkspaceProperties workspaceProperties, Duration executionTimeout) {
        this(workspaceProperties, executionTimeout, new GradleTestReportParser());
    }

    GeneratedTestExecutionService(ProjectWorkspaceProperties workspaceProperties, Duration executionTimeout, GradleTestReportParser testReportParser) {
        this.workspaceProperties = workspaceProperties;
        this.executionTimeout = executionTimeout;
        this.testReportParser = testReportParser;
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

        boolean hasGradleWrapper = Files.isRegularFile(projectRoot.resolve("gradlew")) || Files.isRegularFile(projectRoot.resolve("gradlew.bat"));

        boolean hasSettingsFile = Files.isRegularFile(projectRoot.resolve("settings.gradle")) || Files.isRegularFile(projectRoot.resolve("settings.gradle.kts"));

        boolean hasBuildFile = Files.isRegularFile(projectRoot.resolve("build.gradle")) || Files.isRegularFile(projectRoot.resolve("build.gradle.kts"));

        if (!hasGradleWrapper || !hasSettingsFile || !hasBuildFile) {
            throw new IllegalArgumentException("Directory is not an independent Gradle project");
        }

        return projectRoot;
    }

    private Path resolveGradleWrapper(Path projectRoot) {
        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");

        Path gradleWrapper = projectRoot.resolve(windows ? "gradlew.bat" : "gradlew");

        if (!Files.isRegularFile(gradleWrapper)) {
            throw new IllegalArgumentException("Gradle wrapper does not exist: " + gradleWrapper);
        }

        if (!windows && !Files.isExecutable(gradleWrapper)) {
            throw new IllegalArgumentException("Gradle wrapper is not executable: " + gradleWrapper);
        }

        return gradleWrapper;
    }

    private Path resolveGradleWrapperJar(Path projectRoot) {
        Path wrapperJar = projectRoot.resolve("gradle/wrapper/gradle-wrapper.jar");

        if (!Files.isRegularFile(wrapperJar)) {
            throw new IllegalArgumentException("Gradle wrapper JAR does not exist: " + wrapperJar);
        }

        return wrapperJar;
    }

    String resolveTestClassName(GeneratedTestClass generatedTestClass) {
        if (generatedTestClass == null || generatedTestClass.packageName() == null || generatedTestClass.className() == null) {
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

    private List<String> buildGradleCommand(Path projectRoot, String task, String testClassName) {
        List<String> command = new ArrayList<>();

        boolean windows = System.getProperty("os.name").toLowerCase().contains("win");

        command.add(Path.of(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java").toString());
        command.add("-classpath");
        command.add(this.resolveGradleWrapperJar(projectRoot).toString());
        command.add("org.gradle.wrapper.GradleWrapperMain");
        command.add(task);

        if (testClassName != null) {
            command.add("--tests");
            command.add(testClassName);
        }

        command.add("--no-daemon");
        command.add("--console=plain");

        return command;
    }

    public GeneratedTestExecutionResult execute(GeneratedTestClass generatedTestClass, String generatedTestFilePath) throws IOException, InterruptedException {
        Path projectRoot = this.resolveProjectRoot(generatedTestFilePath);
        String testClassName = this.resolveTestClassName(generatedTestClass);

        this.validateGeneratedTestFile(projectRoot, generatedTestFilePath, generatedTestClass);

        GradleProcessResult compilationResult = this.executeGradleCommand(projectRoot, this.buildGradleCommand(projectRoot, "testClasses", null));

        if (compilationResult.exitCode() != 0) {
            return new GeneratedTestExecutionResult(projectRoot.toString(), false, false, compilationResult.timedOut(),
                    compilationResult.exitCode(), compilationResult.duration(), compilationResult.output(),
                    this.extractErrors(compilationResult.output()), List.of());
        }

        Path reportsDirectory = projectRoot.resolve("build/test-results/test");
        this.clearTestReports(reportsDirectory);

        GradleProcessResult executionResult = this.executeGradleCommand(projectRoot, this.buildGradleCommand(projectRoot, "test", testClassName));

        List<String> output = new ArrayList<>(compilationResult.output());
        output.addAll(executionResult.output());

        List<TestMethodExecutionResult> testResults = executionResult.timedOut() ? List.of() : this.testReportParser.parse(reportsDirectory);

        return new GeneratedTestExecutionResult(projectRoot.toString(), true, executionResult.exitCode() == 0,
                executionResult.timedOut(), executionResult.exitCode(),
                compilationResult.duration().plus(executionResult.duration()), output,
                executionResult.exitCode() == 0 ? List.of() : this.extractErrors(executionResult.output()), testResults);
    }

    GradleProcessResult executeGradleCommand(Path projectRoot, List<String> command) throws IOException, InterruptedException {
        long startTime = System.nanoTime();

        Process process = new ProcessBuilder(command).directory(projectRoot.toFile()).redirectErrorStream(true).start();

        List<String> output = Collections.synchronizedList(new ArrayList<>());

        Thread outputReader = Thread.ofVirtual().start(() -> {
            try (BufferedReader reader = process.inputReader()) {
                String line;

                while ((line = reader.readLine()) != null) {
                    if (output.size() < MAX_OUTPUT_LINES) {
                        output.add(line);
                    }
                }
            } catch (IOException exception) {
                if (output.size() < MAX_OUTPUT_LINES) {
                    output.add("Failed to read Gradle output: " + exception.getMessage());
                }
            }
        });

        try {
            boolean completed = process.waitFor(this.executionTimeout.toMillis(), TimeUnit.MILLISECONDS);

            if (!completed) {
                this.terminateProcessTree(process);
                process.waitFor();
            }

            outputReader.join();

            Duration duration = Duration.ofNanos(System.nanoTime() - startTime);

            return new GradleProcessResult(completed ? process.exitValue() : -1, duration, List.copyOf(output), !completed);
        } catch (InterruptedException exception) {
            this.terminateProcessTree(process);

            try {
                process.getInputStream().close();
            } catch (IOException ignored) {
            }

            try {
                outputReader.join();
            } catch (InterruptedException ignored) {
                outputReader.interrupt();
            }

            Thread.currentThread().interrupt();
            throw exception;
        }
    }

    void validateGeneratedTestFile(Path projectRoot, String generatedTestFilePath, GeneratedTestClass generatedTestClass) throws IOException {
        Path workspaceRoot = this.workspaceProperties.root().toRealPath();

        Path testFile = Path.of(generatedTestFilePath);

        if (!testFile.isAbsolute()) {
            testFile = workspaceRoot.resolve(testFile);
        }

        testFile = testFile.toRealPath();

        if (!testFile.startsWith(workspaceRoot) || !Files.isRegularFile(testFile)) {
            throw new IllegalArgumentException("Invalid generated test file path");
        }

        Path expectedTestFile = projectRoot.resolve("src/test/java").resolve(generatedTestClass.packageName().replace('.', '/'))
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

    private void terminateProcessTree(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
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

    record GradleProcessResult(int exitCode, Duration duration, List<String> output, boolean timedOut) {
    }
}
