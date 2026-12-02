package io.github.hossensyedriadh.ai_testing_agent.dto;

import jakarta.validation.constraints.NotBlank;

public record ProjectInspectionRequest(@NotBlank String question) {
}
