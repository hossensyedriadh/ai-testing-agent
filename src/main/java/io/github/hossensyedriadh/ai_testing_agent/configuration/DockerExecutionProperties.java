package io.github.hossensyedriadh.ai_testing_agent.configuration;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app.test-execution.docker")
public record DockerExecutionProperties(String image, String memoryLimit, double cpuLimit, int pidsLimit) {
    public DockerExecutionProperties {
        if (image == null || image.isBlank()) {
            throw new IllegalArgumentException("Docker execution image must be configured");
        }

        if (memoryLimit == null || memoryLimit.isBlank()) {
            throw new IllegalArgumentException("Docker memory limit must be configured");
        }

        if (cpuLimit <= 0 || pidsLimit <= 0) {
            throw new IllegalArgumentException("Docker resource limits must be positive");
        }
    }
}