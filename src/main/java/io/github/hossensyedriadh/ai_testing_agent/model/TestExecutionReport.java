package io.github.hossensyedriadh.ai_testing_agent.model;

import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementAnalysis;

import java.util.List;

public record TestExecutionReport(RequirementAnalysis requirementAnalysis, TestExecutionSummary summary,
                                  List<TestCaseExecutionReport> testCases, List<String> uncoveredAreas) {
}