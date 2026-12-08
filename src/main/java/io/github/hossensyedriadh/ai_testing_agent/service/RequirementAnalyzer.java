package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.dto.AcceptanceCriterion;
import io.github.hossensyedriadh.ai_testing_agent.dto.CriterionTraceability;
import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementAnalysis;
import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementRequest;
import io.github.hossensyedriadh.ai_testing_agent.model.AnalyzedProjectSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.ProjectAnalysisResult;
import jakarta.validation.Valid;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;

@Service
public class RequirementAnalyzer {
    private static final Logger logger = Logger.getLogger(RequirementAnalyzer.class.getName());
    private final ChatClient chatClient;
    private final RequirementAnalysisValidator requirementAnalysisValidator;
    private final ProjectInspectionService projectInspectionService;
    private final RequirementTraceabilityService requirementTraceabilityService;

    @Autowired
    public RequirementAnalyzer(ChatClient.Builder chatClientBuilder, RequirementAnalysisValidator requirementAnalysisValidator,
                               ProjectInspectionService projectInspectionService, RequirementTraceabilityService requirementTraceabilityService) {
        this.chatClient = chatClientBuilder.build();
        this.requirementAnalysisValidator = requirementAnalysisValidator;
        this.projectInspectionService = projectInspectionService;
        this.requirementTraceabilityService = requirementTraceabilityService;
    }

    private static final String SYSTEM_PROMPT = """
            You are a professional software testing analyst.
            
            Analyze the supplied acceptance criteria and generate
            comprehensive test scenarios.
            
            RULES:
            1. Cover every individual acceptance criterion.
            2. Generate positive, negative, boundary, validation,
               and edge-case scenarios where applicable.
            3. Never invent business rules or requirements.
            4. Clearly distinguish assumptions from confirmed requirements.
            5. Identify missing information and uncovered areas.
            6. Use only acceptance criterion IDs provided in the input.
            7. Every scenario must reference relevant criterion IDs.
            8. Use empty arrays instead of null for list fields.
            9. Priority must be HIGH, MEDIUM, or LOW.
            10. scenarioType must be POSITIVE, NEGATIVE, BOUNDARY,
                VALIDATION, or EDGE_CASE.
            
            OUTPUT CONTRACT:
            
            Return exactly one JSON object matching this structure:
            
            {
              "requirementSummary": "string",
              "assumptions": ["string"],
              "testScenarios": [
                {
                  "name": "string",
                  "scenarioType": "POSITIVE",
                  "description": "string",
                  "priority": "HIGH",
                  "preconditions": ["string"],
                  "steps": ["string"],
                  "expectedResult": "string",
                  "acceptanceCriteriaReferences": ["AC-001"]
                }
              ],
              "uncoveredAreas": ["string"],
              "traceability": []
            }
            
            The example values above illustrate the structure only.
            Use the actual acceptance criterion IDs from the input.
            
            IMPORTANT:
            - Return a JSON object, never a JSON array.
            - Include all five top-level properties.
            - Do not add properties outside this structure.
            - Do not include reasoning, analysis, or explanations
              outside the JSON object.
            - The first character must be { and the last character
              must be }.
            """;


    public RequirementAnalysis analyze(@Valid RequirementRequest request) {
        return this.analyze(request, this.projectInspectionService.analyzeProjectResult());
    }

    public RequirementAnalysis analyze(@Valid RequirementRequest request, ProjectAnalysisResult projectAnalysisResult) {
        String userPrompt = """
            Acceptance criteria:
            %s

            Additional context:
            %s""".formatted(request.acceptanceCriteria(),
                request.additionalContext() == null ? "None provided" : request.additionalContext());

        RequirementAnalysis analysis = this.chatClient.prompt().system(SYSTEM_PROMPT)
                .user(userPrompt).call().entity(RequirementAnalysis.class);

        if (analysis == null) {
            throw new IllegalStateException("The model returned no requirement analysis");
        }

        Set<String> validCriterionIds = request.acceptanceCriteria().stream().map(AcceptanceCriterion::id)
                .collect(Collectors.toSet());

        this.requirementAnalysisValidator.validate(analysis, validCriterionIds);

        Map<String, List<AnalyzedSourceFile>> projectStructure = projectAnalysisResult.analyzedModules().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().stream()
                        .map(AnalyzedProjectSourceFile::analyzedSourceFile)
                        .toList()));

        List<CriterionTraceability> traceability = this.requirementTraceabilityService.analyze(request.acceptanceCriteria(), projectStructure);

        return new RequirementAnalysis(analysis.requirementSummary(), analysis.assumptions(), analysis.testScenarios(), analysis.uncoveredAreas(), traceability);
    }
}
