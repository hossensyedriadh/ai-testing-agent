package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedMethod;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedType;
import io.github.hossensyedriadh.ai_testing_agent.dto.*;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class RequirementTraceabilityService {
    private final ChatClient chatClient;

    @Autowired
    public RequirementTraceabilityService(ChatClient.Builder chatClientBuilder) {
        this.chatClient = chatClientBuilder.build();
    }

    private static final String SYSTEM_PROMPT = """
            You are a software implementation traceability analyst.
            
            Your task is to map acceptance criteria to existing source code methods.
            
            RULES:
            1. Analyze every acceptance criterion independently.
            2. Identify methods that directly or indirectly implement the criterion.
            3. Use only methods present in the supplied source catalogue.
            4. Never invent file paths, class names, or method names.
            5. Do not assume that a method implements a requirement merely because its name is similar.
            6. Consider method bodies, method calls, annotations, and documentation.
            7. Return an empty matchingMethods list when no relevant implementation is found.
            8. Every candidate must reference an acceptance criterion ID supplied in the input.
            9. Explain briefly why each method is relevant.
            10. Use empty arrays instead of null for list fields.
            
            Return only valid JSON matching this structure:
            {
              "candidates": [
                {
                  "acceptanceCriterionId": "AC-1",
                  "matchingMethods": [
                    {
                      "filePath": "path/to/File.java",
                      "className": "com.example.File",
                      "methodName": "methodName"
                    }
                  ],
                  "explanation": "Reason for the mapping"
                }
              ]
            }
            """;

    public List<CriterionTraceability> analyze(List<AcceptanceCriterion> acceptanceCriteria, Map<String, List<AnalyzedSourceFile>> projectStructure) {
        StringBuilder sourceCatalogue = new StringBuilder();
        Map<String, ImplementationEvidence> methodIndex = new HashMap<>();

        for (List<AnalyzedSourceFile> sourceFiles : projectStructure.values()) {
            for (AnalyzedSourceFile analyzedSourceFile : sourceFiles) {
                for (AnalyzedType analyzedType : analyzedSourceFile.types()) {
                    String className = analyzedSourceFile.packageName().isBlank() ? analyzedType.name() : analyzedSourceFile.packageName() + "." + analyzedType.name();

                    for (AnalyzedMethod analyzedMethod : analyzedType.methods()) {
                        String searchableContent = String.join(" ", analyzedType.name(),
                                analyzedMethod.name(), analyzedMethod.body() == null ? "" : analyzedMethod.body(),
                                analyzedMethod.documentation() == null ? "" : analyzedMethod.documentation().toString());

                        String methodKey = this.buildMethodKey(analyzedSourceFile.filePath(), className, analyzedMethod.name());

                        methodIndex.put(methodKey, new ImplementationEvidence(analyzedSourceFile.filePath(), className, analyzedMethod.name(), analyzedMethod.sourceLocation()));

                        sourceCatalogue.append("""
                                File: %s
                                Class: %s
                                Method: %s
                                Implementation:
                                %s
                                
                                ---
                                """.formatted(
                                analyzedSourceFile.filePath(),
                                className,
                                analyzedMethod.name(),
                                searchableContent
                        ));
                    }
                }
            }
        }

        String userPrompt = """
                Acceptance criteria:
                %s
                
                Analyzed source catalogue:
                %s
                """.formatted(acceptanceCriteria, sourceCatalogue);

        TraceabilityAnalysis traceabilityAnalysis = this.chatClient.prompt()
                .system(SYSTEM_PROMPT).user(userPrompt).call()
                .entity(TraceabilityAnalysis.class);

        Map<String, TraceabilityCandidate> candidateIndex = traceabilityAnalysis == null || traceabilityAnalysis.candidates() == null
                ? Map.of() : traceabilityAnalysis.candidates().stream().filter(Objects::nonNull).collect(Collectors.toMap(
                TraceabilityCandidate::acceptanceCriterionId,
                candidate -> candidate,
                (first, _) -> first
        ));

        return acceptanceCriteria.stream().map(criterion -> {
            TraceabilityCandidate candidate = candidateIndex.get(criterion.id());

            List<ImplementationEvidence> evidence = candidate == null || candidate.matchingMethods() == null
                    ? List.of() : candidate.matchingMethods().stream()
                    .filter(Objects::nonNull)
                    .map(reference -> methodIndex.get(this.buildMethodKey(reference.filePath(), reference.className(), reference.methodName())))
                    .filter(Objects::nonNull).distinct().toList();

            String implementationStatus = evidence.isEmpty() ? "NOT_FOUND" : "REQUIRES_REVIEW";

            String explanation = candidate == null || candidate.explanation() == null ? "No matching implementation method was identified." : candidate.explanation();

            return new CriterionTraceability(criterion.id(), implementationStatus, evidence, explanation);
        }).toList();
    }

    private String buildMethodKey(String filePath, String className, String methodName) {
        return filePath + "|" + className + "|" + methodName;
    }
}