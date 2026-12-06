package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedType;
import io.github.hossensyedriadh.ai_testing_agent.model.AnalyzedProjectSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.ExecutableTestCase;
import io.github.hossensyedriadh.ai_testing_agent.model.InspectedSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.TestGenerationRequest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.ai.chat.client.ChatClient;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

class TestGenerationServiceTest {
    private TestGenerationService testGenerationService;

    @BeforeEach
    void setUp() {
        ChatClient.Builder chatClientBuilder = Mockito.mock(ChatClient.Builder.class);
        Mockito.when(chatClientBuilder.build()).thenReturn(Mockito.mock(ChatClient.class));

        this.testGenerationService = new TestGenerationService(chatClientBuilder, new ObjectMapper());
    }

    @Test
    void shouldFindTargetSourceBySimpleClassName() {
        AnalyzedProjectSourceFile accountService = this.createSourceFile("com.example", "AccountService");
        TestGenerationRequest request = this.createRequest("AccountService", List.of(accountService));

        TestGenerationRequest result = this.testGenerationService.findTargetSource(request);

        Assertions.assertEquals(1, result.analyzedProjectSourceFiles().size());
        Assertions.assertSame(accountService, result.analyzedProjectSourceFiles().getFirst());
    }

    @Test
    void shouldFindTargetSourceByFullyQualifiedClassName() {
        AnalyzedProjectSourceFile accountService = this.createSourceFile("com.example", "AccountService");
        TestGenerationRequest request = this.createRequest("com.example.AccountService", List.of(accountService));

        TestGenerationRequest result = this.testGenerationService.findTargetSource(request);

        Assertions.assertEquals(1, result.analyzedProjectSourceFiles().size());
        Assertions.assertSame(accountService, result.analyzedProjectSourceFiles().getFirst());
    }

    @Test
    void shouldRejectWhenTargetClassIsNotFound() {
        AnalyzedProjectSourceFile customerService = this.createSourceFile("com.example", "CustomerService");
        TestGenerationRequest request = this.createRequest("AccountService", List.of(customerService));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testGenerationService.findTargetSource(request));
    }

    @Test
    void shouldRejectWhenMultipleSourceFilesContainTargetClass() {
        AnalyzedProjectSourceFile firstAccountService = this.createSourceFile("com.example.account", "AccountService");
        AnalyzedProjectSourceFile secondAccountService = this.createSourceFile("com.example.customer", "AccountService");
        TestGenerationRequest request = this.createRequest("AccountService", List.of(firstAccountService, secondAccountService));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testGenerationService.findTargetSource(request));
    }

    @Test
    void shouldExcludeUnrelatedSourceFiles() {
        AnalyzedProjectSourceFile accountService = this.createSourceFile("com.example", "AccountService");
        AnalyzedProjectSourceFile customerService = this.createSourceFile("com.example", "CustomerService");
        TestGenerationRequest request = this.createRequest("AccountService", List.of(accountService, customerService));

        TestGenerationRequest result = this.testGenerationService.findTargetSource(request);

        Assertions.assertEquals(1, result.analyzedProjectSourceFiles().size());
        Assertions.assertSame(accountService, result.analyzedProjectSourceFiles().getFirst());
    }

    private TestGenerationRequest createRequest(String targetClassName, List<AnalyzedProjectSourceFile> sourceFiles) {
        ExecutableTestCase testCase = new ExecutableTestCase("TC-1", "shouldGetAccount", targetClassName, "getAccount(Long)",
                "UNIT", "Should retrieve an account", "HIGH", List.of("An account exists"),
                List.of("accountRepository"), List.of("Invoke getAccount using accountId"), "The account should be returned", List.of("AC-1"));

        return new TestGenerationRequest(testCase, sourceFiles);
    }

    private AnalyzedProjectSourceFile createSourceFile(String packageName, String className) {
        AnalyzedType type = new AnalyzedType(className, "class", List.of("public"), null, List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), null, null);

        String filePath = "src/main/java/" + packageName.replace(".", "/") + "/" + className + ".java";

        return new AnalyzedProjectSourceFile(new InspectedSourceFile(filePath, "class " + className + " {}"),
                new AnalyzedSourceFile(filePath, packageName, List.of(type)), List.of());
    }
}
