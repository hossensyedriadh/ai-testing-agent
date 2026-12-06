package io.github.hossensyedriadh.ai_testing_agent.model;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedTypeDependencies;

import java.util.List;

public record AnalyzedProjectSourceFile(InspectedSourceFile inspectedSourceFile, AnalyzedSourceFile analyzedSourceFile,
                                        List<AnalyzedTypeDependencies> typeDependencies) {
}
