package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.dto.AcceptanceCriterion;
import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementAnalysis;
import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementRequest;
import jakarta.validation.Valid;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.stream.Collectors;

@Service
public class RequirementAnalyzer {
    private final ChatClient chatClient;
    private final RequirementAnalysisValidator requirementAnalysisValidator;

    @Autowired
    public RequirementAnalyzer(ChatClient.Builder chatClientBuilder, RequirementAnalysisValidator requirementAnalysisValidator) {
        this.chatClient = chatClientBuilder.build();
        this.requirementAnalysisValidator = requirementAnalysisValidator;
    }

    private static final String SYSTEM_PROMPT = """
            You are a professional software testing analyst.
            
            Your task is to analyze software acceptance criteria
            and generate comprehensive test scenarios.
            
            RULES:
            
            1. Cover every individual acceptance criterion.
            2. Generate positive, negative, boundary, validation,
               and edge-case scenarios where applicable.
            3. Do not invent business rules or requirements.
            4. Clearly distinguish assumptions from confirmed requirements.
            5. Use illustrative test data only when necessary.
            6. Include relevant state changes and data integrity checks.
            7. Identify missing information and uncovered areas.
            8. Use ONLY the acceptance criterion IDs provided in the input.
            9. Every scenario must reference one or more relevant criterion IDs.
            10. Never fabricate acceptance criterion identifiers.
            11. Use empty arrays instead of null for list fields.
            12. Use HIGH, MEDIUM, or LOW for priority.
            13. Use POSITIVE, NEGATIVE, BOUNDARY, VALIDATION,
                or EDGE_CASE for scenarioType.
            14. Do not treat assumptions as confirmed requirements.
            
            Return only valid JSON matching the requested
            response structure. Do not include Markdown or
            explanatory text outside the JSON.
            """;

    public RequirementAnalysis analyze(@Valid RequirementRequest request) {
        String userPrompt = """
                Acceptance criteria:
                %s
                
                Additional context:
                %s""".formatted(request.acceptanceCriteria(),
                request.additionalContext() == null ? "None provided" : request.additionalContext());

        RequirementAnalysis analysis = this.chatClient.prompt().system(SYSTEM_PROMPT)
                .user(userPrompt).call().entity(RequirementAnalysis.class);

        Set<String> validCriterionIds = request.acceptanceCriteria().stream().map(AcceptanceCriterion::id)
                .collect(Collectors.toSet());

        this.requirementAnalysisValidator.validate(analysis, validCriterionIds);

        return analysis;
    }
}
