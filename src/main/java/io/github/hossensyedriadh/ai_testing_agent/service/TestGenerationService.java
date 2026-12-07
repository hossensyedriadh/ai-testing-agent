package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedMethod;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.SourceIndex;
import io.github.hossensyedriadh.ai_testing_agent.model.AnalyzedProjectSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestClass;
import io.github.hossensyedriadh.ai_testing_agent.model.TestGenerationRequest;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

@Service
public class TestGenerationService {
    private final ChatClient chatClient;
    private final ObjectMapper objectMapper;
    private final GeneratedTestClassValidator generatedTestClassValidator;

    @Autowired
    public TestGenerationService(ChatClient.Builder chatClientBuilder, ObjectMapper objectMapper,
                                 GeneratedTestClassValidator generatedTestClassValidator) {
        this.chatClient = chatClientBuilder.build();
        this.objectMapper = objectMapper;
        this.generatedTestClassValidator = generatedTestClassValidator;
    }

    private static final String SYSTEM_PROMPT = """
            You are an experienced Java software test engineer specializing in JUnit 5 and Mockito.
            
            Your task is to generate a complete, executable Java unit test class for an existing Java application.
            
            Rules:
            
            1. Generate UNIT tests using JUnit 5 and Mockito only.
            2. Generate a complete Java test class, including package declaration and imports where applicable.
            3. Test only the target class and method specified in the supplied test case.
            4. Use the supplied production source code and analyzed dependencies as the authoritative source of truth.
            5. Never invent production classes, methods, constructors, fields, or dependencies.
            6. Mock only dependencies identified in the test case and supported by the supplied source analysis.
            7. Use the actual constructor and method signatures found in the source code.
            8. Do not use Spring Boot integration testing or application context initialization.
            9. Do not modify production code.
            10. Implement the behavior described by the test case steps and expected result.
            11. Use descriptive test method names beginning with "should".
            12. Include necessary Mockito setup and dependency injection.
            13. Do not use unnecessary mocks or stubbing.
            14. Do not invent expected values or business behavior that cannot be established from the supplied information.
            15. Record uncertain implementation details in assumptions or uncoveredAreas.
            16. Return only structured JSON matching the GeneratedTestClass schema.
            """;

    public GeneratedTestClass generate(TestGenerationRequest request, SourceIndex sourceIndex) {
        if (request == null || request.testCase() == null || request.analyzedProjectSourceFiles() == null || request.analyzedProjectSourceFiles().isEmpty()) {
            throw new IllegalArgumentException("Test generation request must contain a test case and analyzed source files.");
        }

        request = this.findTargetSource(request);
        String userPrompt = this.buildUserPrompt(request);

        GeneratedTestClass generatedTestClass = this.chatClient.prompt().system(SYSTEM_PROMPT)
                .user(userPrompt).call().entity(GeneratedTestClass.class);

        if (generatedTestClass == null || generatedTestClass.sourceCode() == null
                || generatedTestClass.sourceCode().isBlank()) {
            throw new IllegalStateException("AI did not generate valid Java test source code.");
        }

        if (!request.testCase().id().equals(generatedTestClass.testCaseId())) {
            throw new IllegalStateException("Generated test class does not reference the requested test case.");
        }

        AnalyzedMethod targetMethod = this.findTargetMethod(request);

        this.generatedTestClassValidator.validate(generatedTestClass, request.testCase(), targetMethod, request.analyzedProjectSourceFiles(), sourceIndex);

        return generatedTestClass;
    }

    private String buildUserPrompt(TestGenerationRequest request) {
        try {
            return """
                    Generate a complete Java unit test class using the following test generation request.
                    
                    TEST GENERATION REQUEST:
                    %s
                    """.formatted(this.objectMapper.writeValueAsString(request));
        } catch (JacksonException exception) {
            throw new IllegalStateException("Unable to serialize test generation request.", exception);
        }
    }

    TestGenerationRequest findTargetSource(TestGenerationRequest request) {
        String targetClassName = request.testCase().targetClassName();

        List<AnalyzedProjectSourceFile> matchingSourceFiles = request.analyzedProjectSourceFiles().stream()
                .filter(projectSourceFile -> projectSourceFile.analyzedSourceFile().types().stream()
                        .anyMatch(type -> {
                            String fullyQualifiedName = projectSourceFile.analyzedSourceFile().packageName() + "." + type.name();

                            return type.name().equals(targetClassName) || fullyQualifiedName.equals(targetClassName);
                        }))
                .toList();

        if (matchingSourceFiles.size() != 1) {
            throw new IllegalArgumentException("Expected exactly one analyzed source file for target class: " + targetClassName);
        }

        return new TestGenerationRequest(request.testCase(), matchingSourceFiles);
    }

    AnalyzedMethod findTargetMethod(TestGenerationRequest request) {
        String targetClassName = request.testCase().targetClassName();
        String targetMethodSignature = request.testCase().targetMethodSignature();

        int parameterStart = targetMethodSignature.indexOf('(');
        int parameterEnd = targetMethodSignature.lastIndexOf(')');

        if (parameterStart < 1 || parameterEnd < parameterStart) {
            throw new IllegalArgumentException("Test case contains an invalid target method signature.");
        }

        String targetMethodName = targetMethodSignature.substring(0, parameterStart).trim();
        String parameterTypes = targetMethodSignature.substring(parameterStart + 1, parameterEnd).trim();

        List<String> expectedParameterTypes = parameterTypes.isBlank()
                ? List.of()
                : List.of(parameterTypes.split("\\s*,\\s*"));

        List<AnalyzedMethod> matchingMethods = request.analyzedProjectSourceFiles().stream().flatMap(sourceFile -> sourceFile.analyzedSourceFile().types().stream())
                .filter(type -> type.name().equals(targetClassName) || (!sourceFilePackageName(request).isEmpty() && (sourceFilePackageName(request) + "." + type.name()).equals(targetClassName)))
                .flatMap(type -> type.methods().stream())
                .filter(method -> method.name().equals(targetMethodName))
                .filter(method -> method.parameters().size() == expectedParameterTypes.size())
                .filter(method -> {
                    for (int i = 0; i < expectedParameterTypes.size(); i++) {
                        String actualType = method.parameters().get(i).resolvedType() == null
                                ? method.parameters().get(i).type()
                                : method.parameters().get(i).resolvedType();

                        if (!getSimpleTypeName(actualType).equals(getSimpleTypeName(expectedParameterTypes.get(i)))) {
                            return false;
                        }
                    }

                    return true;
                }).toList();

        if (matchingMethods.size() != 1) {
            throw new IllegalArgumentException("Expected exactly one analyzed target method matching signature: " + targetMethodSignature);
        }

        return matchingMethods.getFirst();
    }

    private String sourceFilePackageName(TestGenerationRequest request) {
        return request.analyzedProjectSourceFiles().getFirst().analyzedSourceFile().packageName();
    }

    private String getSimpleTypeName(String typeName) {
        return typeName.substring(typeName.lastIndexOf('.') + 1).trim();
    }
}
