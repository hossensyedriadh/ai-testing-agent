package io.github.hossensyedriadh.ai_testing_agent.service;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

class DockerCommandExecutorTest {
    private final DockerCommandExecutor dockerCommandExecutor = new DockerCommandExecutor();

    @Test
    void executeShouldCaptureOutputAndReturnExitCode() throws IOException, InterruptedException {
        DockerCommandExecutor.DockerCommandResult result = this.dockerCommandExecutor.execute(List.of("docker", "--version"), Duration.ofSeconds(10));

        Assertions.assertEquals(0, result.exitCode());
        Assertions.assertFalse(result.timedOut());
        Assertions.assertFalse(result.output().isEmpty());
        Assertions.assertTrue(result.output().getFirst().contains("Docker version"));
        Assertions.assertTrue(result.duration().compareTo(Duration.ZERO) >= 0);
    }

    @Test
    void executeShouldReturnNonZeroExitCode() throws IOException, InterruptedException {
        DockerCommandExecutor.DockerCommandResult result = this.dockerCommandExecutor.execute(List.of("docker", "invalid-command-for-testing"), Duration.ofSeconds(10));

        Assertions.assertNotEquals(0, result.exitCode());
        Assertions.assertFalse(result.timedOut());
        Assertions.assertFalse(result.output().isEmpty());
    }

    @Test
    void executeShouldTerminateProcessWhenTimedOut() throws IOException, InterruptedException {
        DockerCommandExecutor.DockerCommandResult result = this.dockerCommandExecutor.execute(List.of("docker", "run", "--rm", "eclipse-temurin:25-jdk", "java", "-version"),
                Duration.ofMillis(1));

        Assertions.assertTrue(result.timedOut());
        Assertions.assertEquals(-1, result.exitCode());
        Assertions.assertTrue(result.duration().compareTo(Duration.ZERO) > 0);
    }

    @Test
    void executeShouldRejectInvalidArguments() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.dockerCommandExecutor.execute(null, Duration.ofSeconds(1)));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.dockerCommandExecutor.execute(List.of(), Duration.ofSeconds(1)));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.dockerCommandExecutor.execute(List.of("docker"), null));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.dockerCommandExecutor.execute(List.of("docker"), Duration.ZERO));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.dockerCommandExecutor.execute(List.of("docker"), Duration.ofSeconds(-1)));
    }
}
