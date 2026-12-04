package io.github.hossensyedriadh.ai_testing_agent.dto;

import java.util.List;

public record RequirementAnalysis(String requirementSummary, List<String> assumptions, List<TestScenario> testScenarios,
                                  List<String> uncoveredAreas, List<CriterionTraceability> traceability) {
}
