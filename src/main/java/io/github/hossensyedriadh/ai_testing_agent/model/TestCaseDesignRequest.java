package io.github.hossensyedriadh.ai_testing_agent.model;

import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementAnalysis;
import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementRequest;

import java.util.List;

public record TestCaseDesignRequest(RequirementRequest requirementRequest, RequirementAnalysis requirementAnalysis,
                                    List<AnalyzedProjectSourceFile> analyzedProjectSourceFiles) {
}