package io.github.hossensyedriadh.ai_testing_agent.analyzer;

public record AnalyzedDependency(String name, String type, String resolvedType, String injectionType,
                                 SourceLocation sourceLocation) {
}
