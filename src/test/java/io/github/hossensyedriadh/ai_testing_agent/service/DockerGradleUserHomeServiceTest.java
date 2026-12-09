package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.configuration.DockerExecutionProperties;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DockerGradleUserHomeServiceTest {
    @Mock
    private DockerExecutionProperties dockerExecutionProperties;

    @Mock
    private DockerCommandExecutor dockerCommandExecutor;

    @InjectMocks
    private DockerGradleUserHomeService userHomeService;

    @Test
    void createGradleUserHomeCreatesAndInitializesDockerVolume() throws IOException, InterruptedException {
        when(this.dockerExecutionProperties.image()).thenReturn("eclipse-temurin:25-jdk");
        when(this.dockerCommandExecutor.execute(anyList(), any(Duration.class)))
                .thenReturn(
                        new DockerCommandExecutor.DockerCommandResult(0, Duration.ofSeconds(1), List.of(), false),
                        new DockerCommandExecutor.DockerCommandResult(0, Duration.ofSeconds(1), List.of(), false)
                );

        String result = this.userHomeService.createGradleUserHome();

        Assertions.assertNotNull(result);
        Assertions.assertTrue(result.startsWith("ai-testing-agent-gradle-"));

        ArgumentCaptor<List<String>> commandCaptor = ArgumentCaptor.forClass(List.class);

        verify(this.dockerCommandExecutor, times(2))
                .execute(commandCaptor.capture(), any(Duration.class));

        List<List<String>> commands = commandCaptor.getAllValues();

        Assertions.assertEquals(List.of("docker", "volume", "create", result), commands.get(0));
        Assertions.assertTrue(commands.get(1).contains("type=volume,source=" + result + ",target=/gradle-home"));
        Assertions.assertTrue(commands.get(1).contains("chown -R 10001:10001 /gradle-home && chmod 700 /gradle-home"));
    }

    @Test
    void createGradleUserHomeRejectsFailedVolumeCreation() throws IOException, InterruptedException {
        when(this.dockerCommandExecutor.execute(anyList(), any(Duration.class)))
                .thenReturn(new DockerCommandExecutor.DockerCommandResult(1, Duration.ofSeconds(1), List.of(), false));

        Assertions.assertThrows(IllegalStateException.class,
                this.userHomeService::createGradleUserHome);

        verify(this.dockerCommandExecutor, times(1))
                .execute(anyList(), any(Duration.class));
    }

    @Test
    void createGradleUserHomeDeletesVolumeWhenInitializationFails() throws IOException, InterruptedException {
        when(this.dockerExecutionProperties.image()).thenReturn("eclipse-temurin:25-jdk");
        when(this.dockerCommandExecutor.execute(anyList(), any(Duration.class)))
                .thenReturn(
                        new DockerCommandExecutor.DockerCommandResult(0, Duration.ofSeconds(1), List.of(), false),
                        new DockerCommandExecutor.DockerCommandResult(1, Duration.ofSeconds(1), List.of(), false),
                        new DockerCommandExecutor.DockerCommandResult(0, Duration.ofSeconds(1), List.of(), false)
                );

        Assertions.assertThrows(IllegalStateException.class,
                this.userHomeService::createGradleUserHome);

        verify(this.dockerCommandExecutor, times(3))
                .execute(anyList(), any(Duration.class));
    }

    @Test
    void deleteGradleUserHomeRemovesDockerVolume() throws IOException, InterruptedException {
        when(this.dockerCommandExecutor.execute(anyList(), any(Duration.class)))
                .thenReturn(new DockerCommandExecutor.DockerCommandResult(0, Duration.ofSeconds(1), List.of(), false));

        this.userHomeService.deleteGradleUserHome("ai-testing-agent-gradle-test");

        verify(this.dockerCommandExecutor).execute(
                List.of("docker", "volume", "rm", "ai-testing-agent-gradle-test"),
                Duration.ofSeconds(30)
        );
    }

    @Test
    void deleteGradleUserHomeAcceptsNull() throws IOException, InterruptedException {
        this.userHomeService.deleteGradleUserHome(null);

        verify(this.dockerCommandExecutor, times(0))
                .execute(anyList(), any(Duration.class));
    }

    @Test
    void deleteGradleUserHomeAcceptsBlankVolumeName() throws IOException, InterruptedException {
        this.userHomeService.deleteGradleUserHome(" ");

        verify(this.dockerCommandExecutor, times(0))
                .execute(anyList(), any(Duration.class));
    }

    @Test
    void deleteGradleUserHomeRejectsFailedDockerVolumeRemoval() throws IOException, InterruptedException {
        when(this.dockerCommandExecutor.execute(anyList(), any(Duration.class)))
                .thenReturn(new DockerCommandExecutor.DockerCommandResult(1, Duration.ofSeconds(1), List.of(), false));

        Assertions.assertThrows(IllegalStateException.class,
                () -> this.userHomeService.deleteGradleUserHome("ai-testing-agent-gradle-test"));
    }
}
