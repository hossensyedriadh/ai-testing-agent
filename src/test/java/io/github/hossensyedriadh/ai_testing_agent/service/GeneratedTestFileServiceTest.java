package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedType;
import io.github.hossensyedriadh.ai_testing_agent.configuration.ProjectWorkspaceProperties;
import io.github.hossensyedriadh.ai_testing_agent.model.AnalyzedProjectSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.ExecutableTestCase;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestClass;
import io.github.hossensyedriadh.ai_testing_agent.model.InspectedSourceFile;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

class GeneratedTestFileServiceTest {
    private static final String TARGET_CLASS_NAME = "io.github.hossensyedriadh.cbs.account.internal.impl.AccountServiceImpl";

    private static final String PACKAGE_NAME = "io.github.hossensyedriadh.cbs.account.internal.impl";

    private static final String PRODUCTION_FILE_PATH = "cbs/src/main/java/io/github/hossensyedriadh/cbs/account/internal/impl/AccountServiceImpl.java";

    private static final String EXPECTED_TEST_FILE_PATH = "cbs/src/test/java/io/github/hossensyedriadh/cbs/account/internal/impl/AccountServiceImplTest.java";

    private static final String GENERATED_SOURCE_CODE = """
            package io.github.hossensyedriadh.cbs.account.internal.impl;
            
            class AccountServiceImplTest {
            }
            """;

    @TempDir
    Path workspace;

    @TempDir
    Path externalWorkspace;

    private GeneratedTestFileService generatedTestFileService;

    private AnalyzedProjectSourceFile targetSourceFile;

    private ExecutableTestCase testCase;

    private GeneratedTestClass generatedTestClass;

    @BeforeEach
    void setUp() {
        this.generatedTestFileService = new GeneratedTestFileService(new ProjectWorkspaceProperties(this.workspace));

        this.targetSourceFile = this.createSourceFile(PRODUCTION_FILE_PATH, PACKAGE_NAME, "AccountServiceImpl");

        this.testCase = this.createTestCase(TARGET_CLASS_NAME);

        this.generatedTestClass = this.createGeneratedTestClass(TARGET_CLASS_NAME, PACKAGE_NAME, "AccountServiceImplTest", GENERATED_SOURCE_CODE);
    }

    @Test
    void writeShouldCreateGeneratedTestFileAtCorrespondingModulePath() throws IOException {
        Path generatedFile = this.generatedTestFileService.write(this.testCase, this.generatedTestClass, List.of(this.targetSourceFile));

        Path expectedPath = this.workspace.resolve(EXPECTED_TEST_FILE_PATH);

        Assertions.assertEquals(expectedPath, generatedFile);
        Assertions.assertTrue(Files.exists(generatedFile));
        Assertions.assertEquals(GENERATED_SOURCE_CODE, Files.readString(generatedFile));
    }

    @Test
    void writeShouldCreateMissingParentDirectories() throws IOException {
        Path generatedFile = this.generatedTestFileService.write(this.testCase, this.generatedTestClass, List.of(this.targetSourceFile));

        Assertions.assertTrue(Files.isDirectory(generatedFile.getParent()));
        Assertions.assertTrue(Files.isRegularFile(generatedFile));
    }

    @Test
    void writeShouldRejectMissingTargetSource() {
        IllegalArgumentException exception = Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.write(this.testCase, this.generatedTestClass, List.of()));

        Assertions.assertTrue(exception.getMessage().contains("Target source file not found"));
    }

    @Test
    void writeShouldRejectAmbiguousTargetSources() {
        AnalyzedProjectSourceFile anotherSourceFile = this.createSourceFile(
                "another-module/src/main/java/io/github/hossensyedriadh/cbs/account/internal/impl/AccountServiceImpl.java",
                PACKAGE_NAME, "AccountServiceImpl");

        IllegalArgumentException exception = Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.write(this.testCase, this.generatedTestClass, List.of(this.targetSourceFile, anotherSourceFile)));

        Assertions.assertTrue(exception.getMessage().contains("Multiple source files"));
    }

    @Test
    void writeShouldRejectSourceFileOutsideMainJavaDirectory() {
        AnalyzedProjectSourceFile invalidSourceFile = this.createSourceFile(
                "cbs/src/test/java/io/github/hossensyedriadh/cbs/account/internal/impl/AccountServiceImpl.java",
                PACKAGE_NAME, "AccountServiceImpl");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.write(this.testCase, this.generatedTestClass, List.of(invalidSourceFile)));
    }

    @Test
    void writeShouldRejectPathTraversalInProductionFilePath() {
        AnalyzedProjectSourceFile invalidSourceFile = this.createSourceFile("../outside/src/main/java/io/github/hossensyedriadh/cbs/account/internal/impl/AccountServiceImpl.java",
                PACKAGE_NAME, "AccountServiceImpl");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.write(this.testCase, this.generatedTestClass, List.of(invalidSourceFile)));
    }

    @Test
    void writeShouldRejectGeneratedPackageDifferentFromTargetPackage() {
        GeneratedTestClass invalidGeneratedTestClass = this.createGeneratedTestClass(TARGET_CLASS_NAME, "io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest", GENERATED_SOURCE_CODE);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.write(this.testCase, invalidGeneratedTestClass, List.of(this.targetSourceFile)));
    }

    @Test
    void writeShouldRejectInvalidGeneratedClassName() {
        GeneratedTestClass invalidGeneratedTestClass = this.createGeneratedTestClass(TARGET_CLASS_NAME, PACKAGE_NAME, "AccountServiceImplTest;evil", GENERATED_SOURCE_CODE);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.write(this.testCase, invalidGeneratedTestClass, List.of(this.targetSourceFile)));
    }

    @Test
    void writeShouldRejectGeneratedClassNameDifferentFromExpectedName() {
        GeneratedTestClass invalidGeneratedTestClass = this.createGeneratedTestClass(TARGET_CLASS_NAME, PACKAGE_NAME, "AccountServiceTest", GENERATED_SOURCE_CODE);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.write(this.testCase, invalidGeneratedTestClass, List.of(this.targetSourceFile)));
    }

    @Test
    void writeShouldRejectGeneratedClassTargetDifferentFromTestCaseTarget() {
        GeneratedTestClass invalidGeneratedTestClass = this.createGeneratedTestClass("io.github.hossensyedriadh.cbs.account.Account", PACKAGE_NAME, "AccountServiceImplTest", GENERATED_SOURCE_CODE);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.write(this.testCase, invalidGeneratedTestClass, List.of(this.targetSourceFile)));
    }

    @Test
    void writeShouldRejectEmptyGeneratedSourceCode() {
        GeneratedTestClass invalidGeneratedTestClass = this.createGeneratedTestClass(TARGET_CLASS_NAME, PACKAGE_NAME, "AccountServiceImplTest", " ");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.write(this.testCase, invalidGeneratedTestClass, List.of(this.targetSourceFile)));
    }

    @Test
    void writeShouldNotOverwriteExistingFile() throws IOException {
        Path existingFile = this.workspace.resolve(EXPECTED_TEST_FILE_PATH);

        Files.createDirectories(existingFile.getParent());
        Files.writeString(existingFile, "existing test content");

        Assertions.assertThrows(FileAlreadyExistsException.class, () -> this.generatedTestFileService.write(this.testCase, this.generatedTestClass, List.of(this.targetSourceFile)));

        Assertions.assertEquals("existing test content", Files.readString(existingFile));
    }

    @Test
    void writeShouldRejectSymbolicLinkInDestinationPath() throws IOException {
        Path testDirectory = this.workspace.resolve("cbs/src/test");

        Files.createDirectories(testDirectory.getParent());

        try {
            Files.createSymbolicLink(testDirectory, this.externalWorkspace);
        } catch (UnsupportedOperationException | SecurityException | IOException exception) {
            Assumptions.assumeTrue(false, "Symbolic links are not supported in this environment");
        }

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.write(this.testCase, this.generatedTestClass, List.of(this.targetSourceFile)));

        Assertions.assertFalse(Files.exists(this.externalWorkspace.resolve("java")));
    }

    @Test
    void writeShouldRejectNullTestCase() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.write(null, this.generatedTestClass, List.of(this.targetSourceFile)));
    }

    @Test
    void writeShouldRejectNullGeneratedTestClass() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.write(this.testCase, null, List.of(this.targetSourceFile)));
    }

    @Test
    void writeShouldRejectNullAnalyzedProjectSourceFiles() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.write(this.testCase, this.generatedTestClass, null));
    }

    @Test
    void deleteGeneratedTestFileShouldDeleteFileInsideWorkspace() throws IOException {
        Path generatedTestFile = this.workspace.resolve("cbs/src/test/java/AccountServiceImplTest.java");
        Files.createDirectories(generatedTestFile.getParent());
        Files.writeString(generatedTestFile, "class AccountServiceImplTest {}");

        this.generatedTestFileService.deleteGeneratedTestFile(generatedTestFile);

        Assertions.assertFalse(Files.exists(generatedTestFile));
    }

    @Test
    void deleteGeneratedTestFileShouldRejectPathOutsideWorkspace() {
        Path generatedTestFile = this.workspace.getParent().resolve("AccountServiceImplTest.java");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.deleteGeneratedTestFile(generatedTestFile));
    }

    @Test
    void deleteGeneratedTestFileShouldRejectSymbolicLink() throws IOException {
        Path targetFile = this.workspace.resolve("AccountServiceImplTest.java");
        Path symbolicLink = this.workspace.resolve("LinkedTest.java");

        Files.writeString(targetFile, "class AccountServiceImplTest {}");

        try {
            Files.createSymbolicLink(symbolicLink, targetFile);
        } catch (UnsupportedOperationException | IOException | SecurityException exception) {
            return;
        }

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.generatedTestFileService.deleteGeneratedTestFile(symbolicLink));

        Assertions.assertTrue(Files.exists(targetFile));
    }

    private AnalyzedProjectSourceFile createSourceFile(String filePath, String packageName, String typeName) {
        AnalyzedType analyzedType = new AnalyzedType(typeName, null, null, null, null,
                null, null, null, null, null, null,
                null, null, null, null);

        AnalyzedSourceFile analyzedSourceFile = new AnalyzedSourceFile(filePath, packageName, List.of(analyzedType));

        return new AnalyzedProjectSourceFile(new InspectedSourceFile(filePath, ""), analyzedSourceFile, List.of());
    }

    private ExecutableTestCase createTestCase(String targetClassName) {
        return new ExecutableTestCase("TC-001", "shouldActivateAccount", targetClassName, "activateAccount(Long)",
                "UNIT", "Test account activation", "HIGH", List.of(),
                List.of(), List.of(), "Account should be activated", List.of());
    }

    private GeneratedTestClass createGeneratedTestClass(String targetClassName, String packageName, String className, String sourceCode) {
        return new GeneratedTestClass("TC-001", targetClassName, packageName,
                className, sourceCode, List.of(), List.of());
    }
}
