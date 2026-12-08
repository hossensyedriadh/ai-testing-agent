package io.github.hossensyedriadh.ai_testing_agent.model;

import java.time.Duration;
import java.util.List;

public record GeneratedTestExecutionResult(String projectPath, boolean compilationSuccessful,
                                           boolean executionSuccessful, boolean timedOut,
                                           int exitCode, Duration duration, List<String> output,
                                           List<String> errors, List<TestMethodExecutionResult> testResults) {
}