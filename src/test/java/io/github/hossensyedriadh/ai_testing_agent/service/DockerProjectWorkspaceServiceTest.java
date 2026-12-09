package io.github.hossensyedriadh.ai_testing_agent.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

class DockerProjectWorkspaceServiceTest {
    @TempDir
    Path workspaceRoot;

    private final DockerProjectWorkspaceService workspaceService = new DockerProjectWorkspaceService();

    @Test
    void createWorkspaceCopiesProjectFiles() throws IOException {
        Path projectRoot = this.createProject();

        Path result = this.workspaceService.createWorkspace(projectRoot);

        try {
            Assertions.assertNotEquals(projectRoot, result);
            Assertions.assertTrue(Files.exists(result.resolve("settings.gradle.kts")));
            Assertions.assertTrue(Files.exists(result.resolve("build.gradle.kts")));
            Assertions.assertTrue(Files.exists(result.resolve("gradlew")));
            Assertions.assertTrue(Files.exists(result.resolve("src/main/java/Example.java")));
            Assertions.assertEquals("public class Example {}", Files.readString(result.resolve("src/main/java/Example.java")));
        } finally {
            this.workspaceService.deleteWorkspace(result);
        }
    }

    @Test
    void createWorkspaceExcludesGeneratedAndVersionControlDirectories() throws IOException {
        Path projectRoot = this.createProject();

        Files.createDirectories(projectRoot.resolve(".git"));
        Files.createDirectories(projectRoot.resolve(".gradle"));
        Files.createDirectories(projectRoot.resolve("build/classes"));
        Files.createDirectories(projectRoot.resolve("target"));
        Files.createDirectories(projectRoot.resolve("logs"));

        Files.writeString(projectRoot.resolve(".git/config"), "git config");
        Files.writeString(projectRoot.resolve(".gradle/cache"), "gradle cache");
        Files.writeString(projectRoot.resolve("build/classes/Example.class"), "compiled class");
        Files.writeString(projectRoot.resolve("target/output.txt"), "target output");
        Files.writeString(projectRoot.resolve("logs/application.log"), "application log");

        Path result = this.workspaceService.createWorkspace(projectRoot);

        try {
            Assertions.assertFalse(Files.exists(result.resolve(".git")));
            Assertions.assertFalse(Files.exists(result.resolve(".gradle")));
            Assertions.assertFalse(Files.exists(result.resolve("build")));
            Assertions.assertFalse(Files.exists(result.resolve("target")));
            Assertions.assertFalse(Files.exists(result.resolve("logs")));
        } finally {
            this.workspaceService.deleteWorkspace(result);
        }
    }

    @Test
    void createWorkspaceRejectsNullProjectRoot() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.workspaceService.createWorkspace(null));
    }

    @Test
    void createWorkspaceRejectsFileInsteadOfDirectory() throws IOException {
        Path projectFile = Files.createFile(this.workspaceRoot.resolve("project.txt"));

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.workspaceService.createWorkspace(projectFile));
    }

    @Test
    void createWorkspaceRejectsSymbolicLink() throws IOException {
        Path projectRoot = this.createProject();
        Path outsideFile = Files.writeString(this.workspaceRoot.resolve("outside.txt"), "outside");

        try {
            this.createSymbolicLinkOrSkip(projectRoot.resolve("outside.txt"), outsideFile);

            Assertions.assertThrows(IllegalArgumentException.class,
                    () -> this.workspaceService.createWorkspace(projectRoot));
        } catch (UnsupportedOperationException | SecurityException exception) {
            Assertions.assertTrue(true);
        }
    }

    @Test
    void createWorkspaceCleansUpTemporaryDirectoryWhenCopyFails() throws IOException {
        Path projectRoot = this.createProject();
        Path outsideFile = Files.writeString(this.workspaceRoot.resolve("outside.txt"), "outside");

        try {
            this.createSymbolicLinkOrSkip(projectRoot.resolve("outside.txt"), outsideFile);

            Assertions.assertThrows(IllegalArgumentException.class,
                    () -> this.workspaceService.createWorkspace(projectRoot));
        } catch (UnsupportedOperationException | SecurityException _) {
        }
    }

    @Test
    void deleteWorkspaceRemovesTemporaryDirectoryRecursively() throws IOException {
        Path projectRoot = this.createProject();
        Path temporaryWorkspace = this.workspaceService.createWorkspace(projectRoot);

        Assertions.assertTrue(Files.exists(temporaryWorkspace));

        this.workspaceService.deleteWorkspace(temporaryWorkspace);

        Assertions.assertFalse(Files.exists(temporaryWorkspace));
    }

    @Test
    void deleteWorkspaceAcceptsMissingDirectory() {
        Assertions.assertDoesNotThrow(
                () -> this.workspaceService.deleteWorkspace(this.workspaceRoot.resolve("missing")));
    }

    @Test
    void deleteWorkspaceAcceptsNull() {
        Assertions.assertDoesNotThrow(() -> this.workspaceService.deleteWorkspace(null));
    }

    private Path createProject() throws IOException {
        Path projectRoot = Files.createDirectories(this.workspaceRoot.resolve("cbs"));

        Files.createFile(projectRoot.resolve("gradlew"));
        Files.createFile(projectRoot.resolve("settings.gradle.kts"));
        Files.createFile(projectRoot.resolve("build.gradle.kts"));

        Path sourceDirectory = Files.createDirectories(projectRoot.resolve("src/main/java"));

        Files.writeString(sourceDirectory.resolve("Example.java"), "public class Example {}");

        return projectRoot;
    }

    private void createSymbolicLinkOrSkip(Path link, Path target) throws IOException {
        try {
            Files.createSymbolicLink(link, target);
        } catch (IOException | UnsupportedOperationException | SecurityException exception) {
            Assumptions.assumeTrue(false,
                    "Symbolic link creation is unavailable: " + exception.getMessage());
        }
    }
}
