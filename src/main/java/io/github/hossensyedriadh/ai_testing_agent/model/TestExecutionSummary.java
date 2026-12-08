package io.github.hossensyedriadh.ai_testing_agent.model;

import java.time.Duration;

public record TestExecutionSummary(int totalTestClasses, int passedTestClasses, int failedTestClasses,
                                   int compilationFailures, int timedOutTestClasses, int totalTestMethods,
                                   int passedTestMethods, int failedTestMethods, int skippedTestMethods,
                                   Duration totalDuration, boolean executionSuccessful) {
}