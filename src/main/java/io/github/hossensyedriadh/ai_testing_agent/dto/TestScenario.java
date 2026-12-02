package io.github.hossensyedriadh.ai_testing_agent.dto;

import java.util.List;

public record TestScenario(String name, String scenarioType, String description, String priority, List<String> preconditions,
                           List<String> steps, String expectedResult, List<String> acceptanceCriteriaReferences) {
}
