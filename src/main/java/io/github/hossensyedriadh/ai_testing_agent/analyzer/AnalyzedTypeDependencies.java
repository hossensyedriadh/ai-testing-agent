package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import java.util.List;

public record AnalyzedTypeDependencies(String className, List<AnalyzedDependency> dependencies) {
}
