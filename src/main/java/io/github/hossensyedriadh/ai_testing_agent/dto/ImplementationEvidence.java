package io.github.hossensyedriadh.ai_testing_agent.dto;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.SourceLocation;

public record ImplementationEvidence(String filePath, String className, String methodName, SourceLocation sourceLocation) {
}
