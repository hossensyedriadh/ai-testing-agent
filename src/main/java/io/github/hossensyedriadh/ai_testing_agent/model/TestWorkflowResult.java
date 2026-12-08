package io.github.hossensyedriadh.ai_testing_agent.model;

import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementAnalysis;

import java.util.List;

public record TestWorkflowResult(RequirementAnalysis requirementAnalysis, TestCaseDesign testCaseDesign,
                                 List<GeneratedTestClass> generatedTestClasses, List<String> generatedTestFilePaths) {
}
