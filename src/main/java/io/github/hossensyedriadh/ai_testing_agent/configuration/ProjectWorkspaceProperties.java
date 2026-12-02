package io.github.hossensyedriadh.ai_testing_agent.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.nio.file.Path;

@ConfigurationProperties(prefix = "app.project-workspace")
public record ProjectWorkspaceProperties(Path root) {
    public ProjectWorkspaceProperties {
        if (root == null) {
            throw new IllegalArgumentException("Project workspace root must be configured");
        }

        root = root.toAbsolutePath().normalize();
    }
}
