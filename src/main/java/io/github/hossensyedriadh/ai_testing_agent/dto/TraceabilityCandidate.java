package io.github.hossensyedriadh.ai_testing_agent.dto;

import java.util.List;

public record TraceabilityCandidate(String acceptanceCriterionId, List<MethodReference> matchingMethods, String explanation) {
}
