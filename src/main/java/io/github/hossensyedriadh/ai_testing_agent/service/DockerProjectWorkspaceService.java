package io.github.hossensyedriadh.ai_testing_agent.service;

import org.jspecify.annotations.NonNull;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Set;

@Service
public class DockerProjectWorkspaceService {
    private static final Set<String> EXCLUDED_DIRECTORIES = Set.of(
            ".git",
            ".gradle",
            "build",
            "target",
            "logs"
    );

    public Path createWorkspace(Path projectRoot) throws IOException {
        if (projectRoot == null) {
            throw new IllegalArgumentException("Gradle project root is required");
        }

        Path sourceRoot = projectRoot.toRealPath();

        if (!Files.isDirectory(sourceRoot, LinkOption.NOFOLLOW_LINKS)) {
            throw new IllegalArgumentException("Gradle project root must be a directory");
        }

        Path temporaryWorkspace = Files.createTempDirectory("ai-testing-agent-");

        try {
            Files.walkFileTree(sourceRoot, new SimpleFileVisitor<>() {
                @Override
                @NonNull
                public FileVisitResult preVisitDirectory(@NonNull Path directory, @NonNull BasicFileAttributes attributes) throws IOException {
                    if (Files.isSymbolicLink(directory)) {
                        throw new IllegalArgumentException("Symbolic links are not allowed in the Gradle project");
                    }

                    if (!directory.equals(sourceRoot) && EXCLUDED_DIRECTORIES.contains(directory.getFileName().toString())) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }

                    Path relativePath = sourceRoot.relativize(directory);
                    Path targetDirectory = temporaryWorkspace.resolve(relativePath);

                    Files.createDirectories(targetDirectory);

                    return FileVisitResult.CONTINUE;
                }

                @Override
                @NonNull
                public FileVisitResult visitFile(@NonNull Path file, @NonNull BasicFileAttributes attributes) throws IOException {
                    if (Files.isSymbolicLink(file) || !attributes.isRegularFile()) {
                        throw new IllegalArgumentException("Only regular files are allowed in the Gradle project");
                    }

                    Path relativePath = sourceRoot.relativize(file);
                    Path targetFile = temporaryWorkspace.resolve(relativePath);

                    Files.copy(file, targetFile);

                    return FileVisitResult.CONTINUE;
                }
            });

            return temporaryWorkspace;
        } catch (IOException | RuntimeException exception) {
            this.deleteWorkspace(temporaryWorkspace);
            throw exception;
        }
    }

    public void deleteWorkspace(Path temporaryWorkspace) throws IOException {
        if (temporaryWorkspace == null || !Files.exists(temporaryWorkspace, LinkOption.NOFOLLOW_LINKS)) {
            return;
        }

        Files.walkFileTree(temporaryWorkspace, new SimpleFileVisitor<>() {
            @Override
            @NonNull
            public FileVisitResult visitFile(@NonNull Path file, @NonNull BasicFileAttributes attributes) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            @NonNull
            public FileVisitResult postVisitDirectory(@NonNull Path directory, IOException exception) throws IOException {
                if (exception != null) {
                    throw exception;
                }

                Files.delete(directory);

                return FileVisitResult.CONTINUE;
            }
        });
    }
}
