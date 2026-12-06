package io.github.hossensyedriadh.ai_testing_agent.model;

import java.util.List;

public record TestGenerationRequest(ExecutableTestCase testCase, List<AnalyzedProjectSourceFile> analyzedProjectSourceFiles) {
}
