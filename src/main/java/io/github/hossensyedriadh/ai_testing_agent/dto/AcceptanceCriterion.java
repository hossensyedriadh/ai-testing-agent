package io.github.hossensyedriadh.ai_testing_agent.dto;

import jakarta.validation.constraints.NotBlank;

public record AcceptanceCriterion(String id,
                                  @NotBlank(message = "Criterion description is required") String description) {
}
