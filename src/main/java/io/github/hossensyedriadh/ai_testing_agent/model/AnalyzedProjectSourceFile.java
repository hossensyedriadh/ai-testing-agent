package io.github.hossensyedriadh.ai_testing_agent.model;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedSourceFile;

public record AnalyzedProjectSourceFile(InspectedSourceFile inspectedSourceFile, AnalyzedSourceFile analyzedSourceFile) {
}
