package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementAnalysis;
import org.springframework.stereotype.Service;

import java.util.HashSet;
import java.util.Set;

@Service
public class RequirementAnalysisValidator {
    private static final Set<String> VALID_SCENARIO_TYPES = Set.of(
            "POSITIVE",
            "NEGATIVE",
            "BOUNDARY",
            "VALIDATION",
            "EDGE_CASE"
    );

    private static final Set<String> VALID_PRIORITIES = Set.of(
            "HIGH",
            "MEDIUM",
            "LOW"
    );

    public void validate(RequirementAnalysis analysis, Set<String> validCriterionIds) {
        if (analysis == null) {
            throw new IllegalStateException("Model returned an empty requirement analysis");
        }

        if (analysis.requirementSummary() == null || analysis.requirementSummary().isBlank()) {
            throw new IllegalStateException("No test scenarios were generated");
        }

        Set<String> coveredCriterionIds = new HashSet<>();

        analysis.testScenarios().forEach(scenario -> {
            if (scenario.name() == null || scenario.name().isBlank()) {
                throw new IllegalStateException("A test scenario has no name");
            }

            if (!VALID_SCENARIO_TYPES.contains(scenario.scenarioType())) {
                throw new IllegalStateException("Invalid scenario type: " + scenario.scenarioType());
            }

            if (!VALID_PRIORITIES.contains(scenario.priority())) {
                throw new IllegalStateException("Invalid priority: " + scenario.priority());
            }

            if (scenario.acceptanceCriteriaReferences() == null || scenario.acceptanceCriteriaReferences().isEmpty()) {
                throw new IllegalStateException("Scenario has no acceptance criterion references: " + scenario.name());
            }

            scenario.acceptanceCriteriaReferences().forEach(reference -> {
                if (!validCriterionIds.contains(reference)) {
                    throw new IllegalStateException("Unknown acceptance criterion reference: " + reference);
                }

                coveredCriterionIds.add(reference);
            });
        });

        Set<String> uncoveredCriterionIds = new HashSet<>(validCriterionIds);
        uncoveredCriterionIds.removeAll(coveredCriterionIds);

        if (!uncoveredCriterionIds.isEmpty()) {
            throw new IllegalStateException("Acceptance criteria without test coverage: " + uncoveredCriterionIds);
        }
    }
}
