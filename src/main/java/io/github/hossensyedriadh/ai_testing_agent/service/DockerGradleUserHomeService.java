
package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.configuration.DockerExecutionProperties;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Service
public class DockerGradleUserHomeService {
    private static final String CONTAINER_GRADLE_HOME = "/gradle-home";
    private static final String CONTAINER_USER = "10001:10001";
    private static final Duration DOCKER_TIMEOUT = Duration.ofSeconds(30);

    private final DockerExecutionProperties dockerExecutionProperties;
    private final DockerCommandExecutor dockerCommandExecutor;

    public DockerGradleUserHomeService(DockerExecutionProperties dockerExecutionProperties,
                                       DockerCommandExecutor dockerCommandExecutor) {
        this.dockerExecutionProperties = dockerExecutionProperties;
        this.dockerCommandExecutor = dockerCommandExecutor;
    }

    public String createGradleUserHome() throws IOException, InterruptedException {
        String volumeName = "ai-testing-agent-gradle-" + UUID.randomUUID();

        DockerCommandExecutor.DockerCommandResult createResult = this.dockerCommandExecutor.execute(
                List.of("docker", "volume", "create", volumeName), DOCKER_TIMEOUT);

        if (createResult.timedOut() || createResult.exitCode() != 0) {
            throw new IllegalStateException("Failed to create Docker Gradle volume");
        }

        try {
            this.initializeGradleUserHome(volumeName);

            return volumeName;
        } catch (IOException | InterruptedException | RuntimeException exception) {
            this.deleteGradleUserHome(volumeName);
            throw exception;
        }
    }

    public void deleteGradleUserHome(String volumeName) throws IOException, InterruptedException {
        if (volumeName == null || volumeName.isBlank()) {
            return;
        }

        DockerCommandExecutor.DockerCommandResult result = this.dockerCommandExecutor.execute(
                List.of("docker", "volume", "rm", volumeName), DOCKER_TIMEOUT);

        if (result.timedOut() || result.exitCode() != 0) {
            throw new IllegalStateException("Failed to delete Docker Gradle volume");
        }
    }

    private void initializeGradleUserHome(String volumeName) throws IOException, InterruptedException {
        List<String> command = List.of(
                "docker",
                "run",
                "--rm",
                "--user",
                "0:0",
                "--mount",
                "type=volume,source=" + volumeName + ",target=" + CONTAINER_GRADLE_HOME,
                "--entrypoint",
                "sh",
                this.dockerExecutionProperties.image(),
                "-c",
                "chown -R " + CONTAINER_USER + " " + CONTAINER_GRADLE_HOME
                        + " && chmod 700 " + CONTAINER_GRADLE_HOME
        );

        DockerCommandExecutor.DockerCommandResult result =
                this.dockerCommandExecutor.execute(command, DOCKER_TIMEOUT);

        if (result.timedOut() || result.exitCode() != 0) {
            throw new IllegalStateException("Failed to initialize Docker Gradle volume");
        }
    }
}
