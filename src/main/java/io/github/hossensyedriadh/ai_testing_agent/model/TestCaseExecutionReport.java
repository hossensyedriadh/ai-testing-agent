package io.github.hossensyedriadh.ai_testing_agent.model;

import java.time.Duration;
import java.util.List;

public record TestCaseExecutionReport(String testCaseId, String testMethodName, String targetClassName,
                                      String targetMethodSignature, String testType, String description,
                                      String priority, List<String> acceptanceCriteriaReferences,
                                      String generatedTestClassName, String generatedTestFilePath,
                                      String status, boolean compilationSuccessful, boolean timedOut,
                                      int exitCode, Duration duration, List<TestMethodExecutionResult> testResults,
                                      List<String> errors) {
}