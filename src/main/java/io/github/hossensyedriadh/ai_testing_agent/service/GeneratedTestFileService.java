package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.configuration.ProjectWorkspaceProperties;
import io.github.hossensyedriadh.ai_testing_agent.model.AnalyzedProjectSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.ExecutableTestCase;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestClass;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;

@Service
public class GeneratedTestFileService {
    private static final List<String> MAIN_SOURCE_SEGMENT = List.of("src", "main", "java");
    private static final List<String> TEST_SOURCE_SEGMENT = List.of("src", "test", "java");

    private static final Pattern JAVA_IDENTIFIER = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*");

    private final ProjectWorkspaceProperties workspaceProperties;

    @Autowired
    public GeneratedTestFileService(ProjectWorkspaceProperties workspaceProperties) {
        this.workspaceProperties = workspaceProperties;
    }

    public Path write(ExecutableTestCase testCase, GeneratedTestClass generatedTestClass, List<AnalyzedProjectSourceFile> analyzedProjectSourceFiles)
            throws IOException {
        if (testCase == null || generatedTestClass == null || analyzedProjectSourceFiles == null) {
            throw new IllegalArgumentException("Test case, generated test class and analyzed source files are required");
        }

        if (generatedTestClass.sourceCode() == null || generatedTestClass.sourceCode().isBlank()) {
            throw new IllegalArgumentException("Generated test source code must not be empty");
        }

        Path workspaceRoot = this.workspaceProperties.root().toRealPath();

        List<AnalyzedProjectSourceFile> targetSourceFiles = analyzedProjectSourceFiles.stream()
                .filter(sourceFile -> sourceFile.analyzedSourceFile().types().stream()
                        .anyMatch(type -> this.getFullyQualifiedName(sourceFile, type.name())
                                .equals(testCase.targetClassName())))
                .toList();

        if (targetSourceFiles.isEmpty()) {
            throw new IllegalArgumentException("Target source file not found: " + testCase.targetClassName());
        }

        if (targetSourceFiles.size() > 1) {
            throw new IllegalArgumentException("Multiple source files found for target class: " + testCase.targetClassName());
        }

        AnalyzedProjectSourceFile targetSourceFile = targetSourceFiles.getFirst();

        this.validateGeneratedTestClass(testCase, generatedTestClass, targetSourceFile);

        List<String> productionPathSegments = this.validateProductionPath(targetSourceFile.inspectedSourceFile().filePath());

        int sourceRootIndex = this.findSourceRootIndex(productionPathSegments);

        List<String> packageSegments = this.getPackageSegments(targetSourceFile.analyzedSourceFile().packageName());

        List<String> sourcePackageSegments = productionPathSegments.subList(sourceRootIndex + MAIN_SOURCE_SEGMENT.size(), productionPathSegments.size() - 1);

        if (!sourcePackageSegments.equals(packageSegments)) {
            throw new IllegalArgumentException("Target source path does not match its declared package");
        }

        List<String> testPathSegments = new ArrayList<>(productionPathSegments.subList(0, sourceRootIndex));

        testPathSegments.addAll(TEST_SOURCE_SEGMENT);
        testPathSegments.addAll(packageSegments);
        testPathSegments.add(generatedTestClass.className() + ".java");

        Path relativeTestPath = Path.of(String.join("/", testPathSegments));
        Path destination = workspaceRoot.resolve(relativeTestPath).normalize();

        if (!destination.startsWith(workspaceRoot)) {
            throw new IllegalArgumentException("Generated test path escapes the project workspace");
        }

        Path parent = destination.getParent();

        this.createDirectoriesSafely(workspaceRoot, parent);

        Files.writeString(destination, generatedTestClass.sourceCode(), StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);

        return destination;
    }

    public void deleteGeneratedTestFile(Path generatedTestFilePath) throws IOException {
        if (generatedTestFilePath == null) {
            throw new IllegalArgumentException("Generated test file path is required");
        }

        Path workspaceRoot = this.workspaceProperties.root().toRealPath();
        Path testFile = generatedTestFilePath.toAbsolutePath().normalize();

        if (!testFile.startsWith(workspaceRoot)) {
            throw new IllegalArgumentException("Generated test file path escapes the project workspace");
        }

        if (Files.isSymbolicLink(testFile)) {
            throw new IllegalArgumentException("Generated test file must not be a symbolic link");
        }

        Path realPath = testFile.toRealPath();

        if (!realPath.startsWith(workspaceRoot) || !Files.isRegularFile(realPath)) {
            throw new IllegalArgumentException("Invalid generated test file path");
        }

        Files.delete(realPath);
    }

    private List<String> validateProductionPath(String filePath) {
        if (filePath == null || filePath.isBlank()) {
            throw new IllegalArgumentException("Target source file path is required");
        }

        String normalizedPath = filePath.replace('\\', '/');

        if (normalizedPath.startsWith("/") || normalizedPath.matches("^[A-Za-z]:.*")) {
            throw new IllegalArgumentException("Target source file path must be workspace-relative");
        }

        List<String> segments = Arrays.asList(normalizedPath.split("/", -1));

        if (segments.stream().anyMatch(segment -> segment.isBlank() || segment.equals(".") || segment.equals(".."))) {
            throw new IllegalArgumentException("Invalid target source file path");
        }

        this.findSourceRootIndex(segments);

        if (!segments.getLast().endsWith(".java")) {
            throw new IllegalArgumentException("Target source file must be a Java file");
        }

        return segments;
    }

    private int findSourceRootIndex(List<String> pathSegments) {
        for (int i = 0; i <= pathSegments.size() - MAIN_SOURCE_SEGMENT.size(); i++) {
            if (pathSegments.subList(i, i + MAIN_SOURCE_SEGMENT.size()).equals(MAIN_SOURCE_SEGMENT)) {
                return i;
            }
        }

        throw new IllegalArgumentException("Target source file must be under src/main/java");
    }

    private List<String> getPackageSegments(String packageName) {
        if (packageName == null || packageName.isBlank()) {
            throw new IllegalArgumentException("Target package name is required");
        }

        List<String> segments = Arrays.asList(packageName.split("\\.", -1));

        if (segments.stream().anyMatch(segment -> !JAVA_IDENTIFIER.matcher(segment).matches())) {
            throw new IllegalArgumentException("Invalid Java package name: " + packageName);
        }

        return segments;
    }

    private void validateGeneratedTestClass(ExecutableTestCase testCase, GeneratedTestClass generatedTestClass, AnalyzedProjectSourceFile targetSourceFile) {
        String packageName = targetSourceFile.analyzedSourceFile().packageName();

        if (!testCase.targetClassName().equals(generatedTestClass.targetClassName())) {
            throw new IllegalArgumentException("Generated test target class does not match the test case");
        }

        if (generatedTestClass.packageName() == null || !generatedTestClass.packageName().equals(packageName)
                || generatedTestClass.className() == null || !JAVA_IDENTIFIER.matcher(generatedTestClass.className()).matches()) {
            throw new IllegalArgumentException("Generated test package or class name is invalid");
        }

        String expectedClassName = this.getSimpleName(testCase.targetClassName()) + "Test";

        if (!generatedTestClass.className().equals(expectedClassName)) {
            throw new IllegalArgumentException("Generated test class name must be " + expectedClassName);
        }
    }

    private void createDirectoriesSafely(Path workspaceRoot, Path parent) throws IOException {
        Path current = workspaceRoot;

        for (Path segment : workspaceRoot.relativize(parent)) {
            current = current.resolve(segment);

            if (Files.exists(current)) {
                if (Files.isSymbolicLink(current) || !Files.isDirectory(current)) {
                    throw new IllegalArgumentException("Invalid generated test directory: " + current);
                }
            } else {
                Files.createDirectory(current);
            }

            Path realPath = current.toRealPath();

            if (!realPath.startsWith(workspaceRoot)) {
                throw new IllegalArgumentException("Generated test directory escapes the project workspace");
            }
        }
    }

    private String getFullyQualifiedName(AnalyzedProjectSourceFile sourceFile, String typeName) {
        String packageName = sourceFile.analyzedSourceFile().packageName();

        return packageName == null || packageName.isBlank() ? typeName : packageName + "." + typeName;
    }

    private String getSimpleName(String fullyQualifiedName) {
        int separator = fullyQualifiedName.lastIndexOf('.');
        return separator < 0 ? fullyQualifiedName : fullyQualifiedName.substring(separator + 1);
    }
}
