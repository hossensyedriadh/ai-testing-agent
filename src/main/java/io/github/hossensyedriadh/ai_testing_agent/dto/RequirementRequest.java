package io.github.hossensyedriadh.ai_testing_agent.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record RequirementRequest(
        @NotEmpty(message = "At least one acceptance criterion is required") @Valid List<AcceptanceCriterion> acceptanceCriteria,
        String additionalContext) {
}
