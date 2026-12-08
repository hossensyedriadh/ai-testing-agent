package io.github.hossensyedriadh.ai_testing_agent.model;

public record TestMethodExecutionResult(String className, String methodName, String status,
                                        String failureMessage, String exceptionType, String stackTrace) {
}