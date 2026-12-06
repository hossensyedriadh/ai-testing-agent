package io.github.hossensyedriadh.ai_testing_agent.model;

import java.util.List;

public record TestCaseDesign(List<ExecutableTestCase> testCases, List<String> uncoveredAreas) {
}