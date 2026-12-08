package io.github.hossensyedriadh.ai_testing_agent.model;

import java.util.List;

public record TestWorkflowExecutionResult(TestWorkflowResult workflowResult, List<GeneratedTestExecutionResult> executionResults,
                                          TestExecutionSummary executionSummary) {
}