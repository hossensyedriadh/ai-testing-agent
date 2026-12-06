package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedMethod;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedParameter;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedType;
import io.github.hossensyedriadh.ai_testing_agent.model.*;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.springframework.ai.chat.client.ChatClient;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

class TestGenerationServiceTest {
    private TestGenerationService testGenerationService;
    private GeneratedTestClassValidator generatedTestClassValidator;

    @BeforeEach
    void setUp() {
        ChatClient.Builder chatClientBuilder = Mockito.mock(ChatClient.Builder.class);
        ChatClient chatClient = Mockito.mock(ChatClient.class, Mockito.RETURNS_DEEP_STUBS);
        this.generatedTestClassValidator = Mockito.mock(GeneratedTestClassValidator.class);

        Mockito.when(chatClientBuilder.build()).thenReturn(chatClient);

        this.testGenerationService = new TestGenerationService(chatClientBuilder, new ObjectMapper(), this.generatedTestClassValidator);
    }

    @Test
    void shouldFindTargetSourceBySimpleClassName() {
        AnalyzedProjectSourceFile accountService = createSourceFile("com.example", "AccountService");
        TestGenerationRequest request = createRequest("AccountService", List.of(accountService));

        TestGenerationRequest result = this.testGenerationService.findTargetSource(request);

        Assertions.assertEquals(1, result.analyzedProjectSourceFiles().size());
        Assertions.assertSame(accountService, result.analyzedProjectSourceFiles().getFirst());
    }

    @Test
    void shouldFindTargetSourceByFullyQualifiedClassName() {
        AnalyzedProjectSourceFile accountService = createSourceFile("com.example", "AccountService");
        TestGenerationRequest request = createRequest("com.example.AccountService", List.of(accountService));

        TestGenerationRequest result = this.testGenerationService.findTargetSource(request);

        Assertions.assertEquals(1, result.analyzedProjectSourceFiles().size());
        Assertions.assertSame(accountService, result.analyzedProjectSourceFiles().getFirst());
    }

    @Test
    void shouldRejectWhenTargetClassIsNotFound() {
        AnalyzedProjectSourceFile customerService = createSourceFile("com.example", "CustomerService");
        TestGenerationRequest request = createRequest("AccountService", List.of(customerService));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testGenerationService.findTargetSource(request));
    }

    @Test
    void shouldRejectWhenMultipleSourceFilesContainTargetClass() {
        AnalyzedProjectSourceFile firstAccountService = createSourceFile("com.example.account", "AccountService");
        AnalyzedProjectSourceFile secondAccountService = createSourceFile("com.example.customer", "AccountService");
        TestGenerationRequest request = createRequest("AccountService",
                List.of(firstAccountService, secondAccountService));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testGenerationService.findTargetSource(request));
    }

    @Test
    void shouldExcludeUnrelatedSourceFiles() {
        AnalyzedProjectSourceFile accountService = createSourceFile("com.example", "AccountService");
        AnalyzedProjectSourceFile customerService = createSourceFile("com.example", "CustomerService");
        TestGenerationRequest request = createRequest("AccountService",
                List.of(accountService, customerService));

        TestGenerationRequest result = this.testGenerationService.findTargetSource(request);

        Assertions.assertEquals(1, result.analyzedProjectSourceFiles().size());
        Assertions.assertSame(accountService, result.analyzedProjectSourceFiles().getFirst());
    }

    @Test
    void shouldValidateGeneratedTestClass() {
        ChatClient chatClient = Mockito.mock(ChatClient.class, Mockito.RETURNS_DEEP_STUBS);
        ChatClient.Builder chatClientBuilder = Mockito.mock(ChatClient.Builder.class);
        Mockito.when(chatClientBuilder.build()).thenReturn(chatClient);

        this.testGenerationService = new TestGenerationService(chatClientBuilder, new ObjectMapper(), this.generatedTestClassValidator);

        AnalyzedProjectSourceFile accountService = createSourceFile("com.example", "AccountService");
        TestGenerationRequest request = createRequest("AccountService", List.of(accountService));

        GeneratedTestClass generatedTestClass = new GeneratedTestClass("TC-1", "AccountService", "com.example",
                "AccountServiceTest",
                "package com.example; import org.junit.jupiter.api.Test; public class AccountServiceTest { @Test void shouldGetAccount() {} }",
                List.of(), List.of());

        Mockito.when(chatClient.prompt().system(ArgumentMatchers.anyString()).user(ArgumentMatchers.anyString()).call().entity(GeneratedTestClass.class))
                .thenReturn(generatedTestClass);

        GeneratedTestClass result = this.testGenerationService.generate(request);

        Assertions.assertSame(generatedTestClass, result);

        AnalyzedMethod targetMethod = this.testGenerationService.findTargetMethod(request);
        Mockito.verify(this.generatedTestClassValidator).validate(generatedTestClass, request.testCase(), targetMethod);
    }

    @Test
    void shouldFindTargetMethodBySignature() {
        AnalyzedProjectSourceFile accountService = createSourceFile("com.example", "AccountService");
        TestGenerationRequest request = createRequest("AccountService", List.of(accountService));

        AnalyzedMethod result = this.testGenerationService.findTargetMethod(request);

        Assertions.assertEquals("getAccount", result.name());
        Assertions.assertEquals("Long", result.parameters().getFirst().type());
    }

    @Test
    void shouldRejectWhenTargetMethodIsNotFound() {
        AnalyzedProjectSourceFile accountService = createSourceFile("com.example", "AccountService");

        ExecutableTestCase testCase = new ExecutableTestCase("TC-1", "shouldGetAccount", "AccountService", "getCustomer(Long)",
                "UNIT", "Should retrieve an account", "HIGH", List.of("An account exists"),
                List.of("accountRepository"), List.of("Invoke getCustomer using accountId"),
                "The account should be returned", List.of("AC-1"));

        TestGenerationRequest request = new TestGenerationRequest(testCase, List.of(accountService));

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testGenerationService.findTargetMethod(request));
    }

    private TestGenerationRequest createRequest(String targetClassName, List<AnalyzedProjectSourceFile> sourceFiles) {
        ExecutableTestCase testCase = new ExecutableTestCase("TC-1", "shouldGetAccount", targetClassName, "getAccount(Long)",
                "UNIT", "Should retrieve an account", "HIGH", List.of("An account exists"),
                List.of("accountRepository"), List.of("Invoke getAccount using accountId"), "The account should be returned", List.of("AC-1"));

        return new TestGenerationRequest(testCase, sourceFiles);
    }

    private AnalyzedProjectSourceFile createSourceFile(String packageName, String className) {
        AnalyzedMethod analyzedMethod = new AnalyzedMethod("getAccount", "Account", List.of("public"), List.of(),
                List.of(), List.of(new AnalyzedParameter("accountId", "Long", null, List.of(), List.of())),
                "", List.of(), null, null);

        AnalyzedType type = new AnalyzedType(className, "class", List.of("public"), null, List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(analyzedMethod), null, null);

        String filePath = "src/main/java/" + packageName.replace(".", "/") + "/" + className + ".java";

        return new AnalyzedProjectSourceFile(new InspectedSourceFile(filePath, "class " + className + " {}"),
                new AnalyzedSourceFile(filePath, packageName, List.of(type)), List.of());
    }
}
