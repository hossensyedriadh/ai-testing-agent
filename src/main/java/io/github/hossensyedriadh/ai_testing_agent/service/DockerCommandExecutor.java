package io.github.hossensyedriadh.ai_testing_agent.service;

import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class DockerCommandExecutor {
    private static final int MAX_OUTPUT_LINES = 10_000;

    public DockerCommandResult execute(List<String> command, Duration timeout) throws IOException, InterruptedException {
        if (command == null || command.isEmpty() || timeout == null || timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("Docker command and a positive execution timeout are required");
        }

        long startTime = System.nanoTime();

        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();

        List<String> output = Collections.synchronizedList(new ArrayList<>());

        Thread outputReader = Thread.ofVirtual().start(() -> {
            try (BufferedReader reader = process.inputReader()) {
                String line;

                while ((line = reader.readLine()) != null) {
                    if (output.size() < MAX_OUTPUT_LINES) {
                        output.add(line);
                    }
                }
            } catch (IOException exception) {
                if (output.size() < MAX_OUTPUT_LINES) {
                    output.add("Failed to read Docker output: " + exception.getMessage());
                }
            }
        });

        try {
            boolean completed = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);

            if (!completed) {
                this.terminateProcessTree(process);
                process.waitFor();
            }

            outputReader.join();

            return new DockerCommandResult(completed ? process.exitValue() : -1,
                    Duration.ofNanos(System.nanoTime() - startTime), List.copyOf(output), !completed);
        } catch (InterruptedException exception) {
            this.terminateProcessTree(process);

            try {
                process.getInputStream().close();
            } catch (IOException ignored) {
            }

            try {
                outputReader.join();
            } catch (InterruptedException ignored) {
                outputReader.interrupt();
            }

            Thread.currentThread().interrupt();
            throw exception;
        }
    }

    private void terminateProcessTree(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
    }

    public record DockerCommandResult(int exitCode, Duration duration, List<String> output, boolean timedOut) {
    }
}
