package io.github.hossensyedriadh.ai_testing_agent.service;

import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.EnumSet;
import java.util.Properties;

@Service
public class GradleCredentialsService {
    private static final String NEXUS_USERNAME = "nexusBuildUser";
    private static final String NEXUS_PASSWORD = "nexusBuildPassword";
    private final Path userHome;

    public GradleCredentialsService() {
        this(Path.of(System.getProperty("user.home")));
    }

    GradleCredentialsService(Path userHome) {
        if (userHome == null) {
            throw new IllegalArgumentException("User home directory is required");
        }

        this.userHome = userHome.toAbsolutePath().normalize();
    }

    public Path createTemporaryCredentialsFile() throws IOException {
        Path sourceFile = this.userHome.resolve(".gradle").resolve("gradle.properties");

        if (Files.isSymbolicLink(sourceFile)
                || !Files.isRegularFile(sourceFile, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalStateException("Gradle user credentials file is missing or invalid");
        }

        Properties sourceProperties = new Properties();

        try (InputStream inputStream = Files.newInputStream(sourceFile)) {
            sourceProperties.load(inputStream);
        }

        String username = sourceProperties.getProperty(NEXUS_USERNAME);
        String password = sourceProperties.getProperty(NEXUS_PASSWORD);

        if (username == null || username.isBlank() || password == null || password.isBlank()) {
            throw new IllegalStateException("Required Nexus credentials are missing from Gradle user configuration");
        }

        Properties credentials = new Properties();
        credentials.setProperty(NEXUS_USERNAME, username);
        credentials.setProperty(NEXUS_PASSWORD, password);

        Path temporaryFile = Files.createTempFile("ai-testing-agent-gradle-", ".properties");

        try {
            this.restrictFilePermissions(temporaryFile);

            try (OutputStream outputStream = Files.newOutputStream(temporaryFile)) {
                credentials.store(outputStream, "Temporary Gradle credentials");
            }

            return temporaryFile;
        } catch (IOException | RuntimeException exception) {
            Files.deleteIfExists(temporaryFile);
            throw exception;
        }
    }

    public void deleteTemporaryCredentialsFile(Path credentialsFile) throws IOException {
        if (credentialsFile == null) {
            return;
        }

        Path temporaryDirectory = Path.of(System.getProperty("java.io.tmpdir")).toAbsolutePath().normalize();
        Path file = credentialsFile.toAbsolutePath().normalize();

        if (!temporaryDirectory.equals(file.getParent())
                || !file.getFileName().toString().startsWith("ai-testing-agent-gradle-")
                || Files.isSymbolicLink(file)) {
            throw new IllegalArgumentException("Invalid temporary Gradle credentials file");
        }

        Files.deleteIfExists(file);
    }

    private void restrictFilePermissions(Path file) throws IOException {
        try {
            Files.setPosixFilePermissions(file, EnumSet.of(
                    PosixFilePermission.OWNER_READ,
                    PosixFilePermission.OWNER_WRITE
            ));
        } catch (UnsupportedOperationException ignored) {
            // Windows uses filesystem ACLs instead of POSIX permissions.
        }
    }
}
