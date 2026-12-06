package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementAnalysis;
import io.github.hossensyedriadh.ai_testing_agent.dto.TestScenario;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

class RequirementAnalysisValidatorTest {
    private final RequirementAnalysisValidator validator = new RequirementAnalysisValidator();

    @Test
    void shouldAcceptValidRequirementAnalysis() {
        TestScenario scenario = new TestScenario(
                "Retrieve customer accounts", "POSITIVE",
                "Customer retrieves their own accounts", "HIGH",
                List.of("Customer is authenticated"), List.of("Request account list"),
                "System returns the customer's accounts", List.of("AC-001"));

        RequirementAnalysis analysis = new RequirementAnalysis("Customer can retrieve their accounts", List.of(), List.of(scenario),
                List.of(), List.of());


        Assertions.assertDoesNotThrow(() -> this.validator.validate(analysis, Set.of("AC-001")));
    }

    @Test
    void shouldRejectInvalidScenarioType() {
        TestScenario scenario = new TestScenario(
                "Retrieve customer accounts",
                "INVALID_TYPE",
                "Customer retrieves their own accounts",
                "HIGH",
                List.of("Customer is authenticated"),
                List.of("Request account list"),
                "System returns the customer's accounts",
                List.of("AC-001")
        );

        RequirementAnalysis analysis = new RequirementAnalysis("Customer can retrieve their accounts", List.of(), List.of(scenario),
                List.of(), List.of());

        Assertions.assertThrows(IllegalStateException.class, () -> this.validator.validate(analysis, Set.of("AC-001")));
    }


    @Test
    void shouldRejectInvalidPriority() {
        TestScenario scenario = new TestScenario("Retrieve customer accounts", "POSITIVE",
                "Customer retrieves their own accounts", "URGENT",
                List.of("Customer is authenticated"), List.of("Request account list"),
                "System returns the customer's accounts", List.of("AC-001"));

        RequirementAnalysis analysis = new RequirementAnalysis("Customer can retrieve their accounts", List.of(), List.of(scenario),
                List.of(), List.of());

        Assertions.assertThrows(IllegalStateException.class, () -> validator.validate(analysis, Set.of("AC-001")));
    }

    @Test
    void shouldRejectUnknownAcceptanceCriterionReference() {
        TestScenario scenario = new TestScenario("Retrieve customer accounts", "POSITIVE",
                "Customer retrieves their own accounts", "HIGH",
                List.of("Customer is authenticated"), List.of("Request account list"),
                "System returns the customer's accounts", List.of("AC-999"));

        RequirementAnalysis analysis = new RequirementAnalysis("Customer can retrieve their accounts", List.of(), List.of(scenario),
                List.of(), List.of());

        Assertions.assertThrows(IllegalStateException.class, () -> validator.validate(analysis, Set.of("AC-001")));
    }


    @Test
    void shouldRejectEmptyTestScenarios() {
        RequirementAnalysis analysis = new RequirementAnalysis("Customer can retrieve their accounts", List.of(), List.of(), List.of(), List.of());

        Assertions.assertThrows(IllegalStateException.class, () -> validator.validate(analysis, Set.of("AC-001")));
    }


    @Test
    void shouldRejectUncoveredAcceptanceCriteria() {
        TestScenario scenario = new TestScenario("Retrieve customer accounts", "POSITIVE",
                "Customer retrieves their own accounts", "HIGH",
                List.of("Customer is authenticated"), List.of("Request account list"),
                "System returns the customer's accounts", List.of("AC-001"));

        RequirementAnalysis analysis = new RequirementAnalysis("Customer can retrieve their accounts", List.of(),
                List.of(scenario), List.of(), List.of());

        Assertions.assertThrows(IllegalStateException.class, () -> validator.validate(analysis, Set.of("AC-001", "AC-002")));
    }


    @Test
    void shouldRejectBlankExpectedResult() {
        TestScenario scenario = new TestScenario("Retrieve customer accounts", "POSITIVE",
                "Customer retrieves their own accounts", "HIGH",
                List.of("Customer is authenticated"), List.of("Request account list"),
                " ", List.of("AC-001"));

        RequirementAnalysis analysis = new RequirementAnalysis("Customer can retrieve their accounts", List.of(), List.of(scenario),
                List.of(), List.of());

        Assertions.assertThrows(IllegalStateException.class, () -> validator.validate(analysis, Set.of("AC-001")));
    }
}
