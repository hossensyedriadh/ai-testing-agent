package io.github.hossensyedriadh.ai_testing_agent.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

class GradleCredentialsServiceTest {
    private static final String NEXUS_USERNAME = "nexusBuildUser";
    private static final String NEXUS_PASSWORD = "nexusBuildPassword";

    @TempDir
    Path workspaceRoot;

    @Test
    void createTemporaryCredentialsFileCopiesOnlyRequiredCredentials() throws IOException {
        Path userHome = this.createUserHome();
        Path sourceFile = this.createGradleProperties(userHome);

        GradleCredentialsService credentialsService = new GradleCredentialsService(userHome);

        Path result = credentialsService.createTemporaryCredentialsFile();

        try {
            Assertions.assertNotEquals(sourceFile, result);
            Assertions.assertTrue(Files.exists(result));

            Properties properties = this.readProperties(result);

            Assertions.assertEquals("test-user", properties.getProperty(NEXUS_USERNAME));
            Assertions.assertEquals("test-password", properties.getProperty(NEXUS_PASSWORD));
            Assertions.assertNull(properties.getProperty("unrelatedProperty"));
            Assertions.assertEquals(2, properties.size());
        } finally {
            credentialsService.deleteTemporaryCredentialsFile(result);
        }
    }

    @Test
    void createTemporaryCredentialsFileRejectsMissingSourceFile() {
        Path userHome = this.workspaceRoot.resolve("missing-home");

        GradleCredentialsService credentialsService = new GradleCredentialsService(userHome);

        Assertions.assertThrows(IllegalStateException.class,
                credentialsService::createTemporaryCredentialsFile);
    }

    @Test
    void createTemporaryCredentialsFileRejectsMissingUsername() throws IOException {
        Path userHome = this.createUserHome();

        this.writeGradleProperties(userHome, null, "test-password");

        GradleCredentialsService credentialsService = new GradleCredentialsService(userHome);

        Assertions.assertThrows(IllegalStateException.class,
                credentialsService::createTemporaryCredentialsFile);
    }

    @Test
    void createTemporaryCredentialsFileRejectsMissingPassword() throws IOException {
        Path userHome = this.createUserHome();

        this.writeGradleProperties(userHome, "test-user", null);

        GradleCredentialsService credentialsService = new GradleCredentialsService(userHome);

        Assertions.assertThrows(IllegalStateException.class,
                credentialsService::createTemporaryCredentialsFile);
    }

    @Test
    void createTemporaryCredentialsFileRejectsBlankCredentials() throws IOException {
        Path userHome = this.createUserHome();

        this.writeGradleProperties(userHome, " ", " ");

        GradleCredentialsService credentialsService = new GradleCredentialsService(userHome);

        Assertions.assertThrows(IllegalStateException.class,
                credentialsService::createTemporaryCredentialsFile);
    }

    @Test
    void createTemporaryCredentialsFileRejectsSymbolicLink() throws IOException {
        Path userHome = this.createUserHome();
        Path outsideFile = Files.writeString(this.workspaceRoot.resolve("outside.properties"),
                NEXUS_USERNAME + "=test-user\n" + NEXUS_PASSWORD + "=test-password\n");

        Path sourceFile = userHome.resolve(".gradle").resolve("gradle.properties");

        this.createSymbolicLinkOrSkip(sourceFile, outsideFile);

        GradleCredentialsService credentialsService = new GradleCredentialsService(userHome);

        Assertions.assertThrows(IllegalStateException.class,
                credentialsService::createTemporaryCredentialsFile);
    }

    @Test
    void deleteTemporaryCredentialsFileRemovesFile() throws IOException {
        Path userHome = this.createUserHome();
        this.createGradleProperties(userHome);

        GradleCredentialsService credentialsService = new GradleCredentialsService(userHome);

        Path credentialsFile = credentialsService.createTemporaryCredentialsFile();

        Assertions.assertTrue(Files.exists(credentialsFile));

        credentialsService.deleteTemporaryCredentialsFile(credentialsFile);

        Assertions.assertFalse(Files.exists(credentialsFile));
    }

    @Test
    void deleteTemporaryCredentialsFileAcceptsNull() {
        Path userHome = this.workspaceRoot.resolve("home");

        GradleCredentialsService credentialsService = new GradleCredentialsService(userHome);

        Assertions.assertDoesNotThrow(
                () -> credentialsService.deleteTemporaryCredentialsFile(null));
    }

    @Test
    void constructorRejectsNullUserHome() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> new GradleCredentialsService(null));
    }

    private Path createUserHome() throws IOException {
        return Files.createDirectories(this.workspaceRoot.resolve("user-home"));
    }

    private Path createGradleProperties(Path userHome) throws IOException {
        return this.writeGradleProperties(userHome, "test-user", "test-password");
    }

    private Path writeGradleProperties(Path userHome, String username, String password) throws IOException {
        Path gradleDirectory = Files.createDirectories(userHome.resolve(".gradle"));
        Path propertiesFile = gradleDirectory.resolve("gradle.properties");

        StringBuilder content = new StringBuilder();

        if (username != null) {
            content.append(NEXUS_USERNAME).append("=").append(username).append("\n");
        }

        if (password != null) {
            content.append(NEXUS_PASSWORD).append("=").append(password).append("\n");
        }

        content.append("unrelatedProperty=should-not-be-copied\n");

        return Files.writeString(propertiesFile, content);
    }

    private Properties readProperties(Path file) throws IOException {
        Properties properties = new Properties();

        try (InputStream inputStream = Files.newInputStream(file)) {
            properties.load(inputStream);
        }

        return properties;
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
