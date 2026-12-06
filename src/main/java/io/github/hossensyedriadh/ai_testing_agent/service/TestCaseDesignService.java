
package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.dto.AcceptanceCriterion;
import io.github.hossensyedriadh.ai_testing_agent.model.TestCaseDesign;
import io.github.hossensyedriadh.ai_testing_agent.model.TestCaseDesignRequest;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.Set;
import java.util.stream.Collectors;

@Service
public class TestCaseDesignService {
    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;
    private final TestCaseDesignValidator testCaseDesignValidator;

    @Autowired
    public TestCaseDesignService(ChatClient.Builder chatClientBuilder, ObjectMapper objectMapper, TestCaseDesignValidator testCaseDesignValidator) {
        this.chatClient = chatClientBuilder.build();
        this.objectMapper = objectMapper;
        this.testCaseDesignValidator = testCaseDesignValidator;
    }

    private static final String SYSTEM_PROMPT = """
            You are an experienced Java software test engineer.
            
            Your task is to design executable unit test cases for an existing
            Java application based on its requirements and analyzed source code.
            
            Rules:
            
            1. Generate UNIT test cases only.
            2. Use JUnit 5 and Mockito as the intended testing technologies.
            3. Identify the exact target class and method signature from the
               supplied source analysis.
            4. Never invent classes, methods, method signatures, or dependencies.
            5. Use the dependency analysis to identify dependencies that should
               be mocked.
            6. Each test case must describe one specific behavior.
            7. Include meaningful positive, negative, and boundary scenarios
               where applicable.
            8. Use descriptive Java test method names beginning with "should".
            9. Reference only acceptance criterion IDs supplied in the request.
            10. Cover every acceptance criterion with at least one test case.
            11. Do not assume behavior that cannot be established from the
                requirements or source code.
            12. Record uncertain or untestable areas in uncoveredAreas.
            13. Return only structured JSON matching the requested schema.
            """;

    public TestCaseDesign design(TestCaseDesignRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Test case design request must not be null.");
        }

        if (request.requirementRequest() == null || request.requirementAnalysis() == null
                || request.analyzedProjectSourceFiles() == null || request.analyzedProjectSourceFiles().isEmpty()) {
            throw new IllegalArgumentException("Test case design request must contain requirements, requirement analysis, and analyzed source files.");
        }

        String userPrompt = this.buildUserPrompt(request);

        TestCaseDesign design = this.chatClient.prompt().system(SYSTEM_PROMPT)
                .user(userPrompt).call().entity(TestCaseDesign.class);

        Set<String> validCriterionIds = request.requirementRequest().acceptanceCriteria()
                .stream().map(AcceptanceCriterion::id)
                .collect(Collectors.toSet());

        this.testCaseDesignValidator.validate(design, validCriterionIds, request.analyzedProjectSourceFiles());

        return design;
    }

    private String buildUserPrompt(TestCaseDesignRequest request) {
        try {
            return """
                    Design executable unit test cases using the following project information.
                    
                    PROJECT INFORMATION:
                    %s
                    """.formatted(this.objectMapper.writeValueAsString(request));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize test case design request.", exception);
        }
    }
}
