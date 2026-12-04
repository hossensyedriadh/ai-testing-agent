package io.github.hossensyedriadh.ai_testing_agent.dto;

import java.util.List;

public record CriterionTraceability(String acceptanceCriterionId, String implementationStatus,
                                    List<ImplementationEvidence> evidence, String explanation) {
}