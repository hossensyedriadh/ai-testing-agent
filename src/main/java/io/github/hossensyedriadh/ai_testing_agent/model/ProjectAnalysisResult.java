package io.github.hossensyedriadh.ai_testing_agent.model;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.SourceIndex;

import java.util.List;
import java.util.Map;

public record ProjectAnalysisResult(Map<String, List<AnalyzedProjectSourceFile>> analyzedModules, SourceIndex sourceIndex) {
}