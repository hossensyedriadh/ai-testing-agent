package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.*;
import io.github.hossensyedriadh.ai_testing_agent.dto.AcceptanceCriterion;
import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementAnalysis;
import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementRequest;
import io.github.hossensyedriadh.ai_testing_agent.model.*;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.springframework.ai.chat.client.ChatClient;

import java.util.List;

class TestCaseDesignServiceTest {
    private ChatClient.Builder chatClientBuilder;
    private ChatClient chatClient;
    private ChatClient.ChatClientRequestSpec requestSpec;
    private ChatClient.CallResponseSpec responseSpec;

    private TestCaseDesignService service;

    @BeforeEach
    void setUp() {
        this.chatClientBuilder = Mockito.mock(ChatClient.Builder.class);
        this.chatClient = Mockito.mock(ChatClient.class);
        this.requestSpec = Mockito.mock(ChatClient.ChatClientRequestSpec.class);
        this.responseSpec = Mockito.mock(ChatClient.CallResponseSpec.class);

        TestCaseDesignValidator validator = new TestCaseDesignValidator();

        Mockito.when(this.chatClientBuilder.build()).thenReturn(this.chatClient);
        Mockito.when(this.chatClient.prompt()).thenReturn(this.requestSpec);
        Mockito.when(this.requestSpec.system(ArgumentMatchers.anyString())).thenReturn(this.requestSpec);
        Mockito.when(this.requestSpec.user(ArgumentMatchers.anyString())).thenReturn(this.requestSpec);
        Mockito.when(this.requestSpec.call()).thenReturn(this.responseSpec);

        this.service = new TestCaseDesignService(this.chatClientBuilder, new tools.jackson.databind.ObjectMapper(), validator);
    }

    @Test
    void shouldGenerateAndValidateTestCaseDesign() {
        TestCaseDesign expectedDesign = createValidDesign();

        Mockito.when(this.responseSpec.entity(TestCaseDesign.class)).thenReturn(expectedDesign);

        TestCaseDesign result = this.service.design(createValidRequest());

        Assertions.assertNotNull(result);
        Assertions.assertEquals(expectedDesign, result);
        Assertions.assertEquals(1, result.testCases().size());

        Mockito.verify(this.chatClientBuilder).build();
        Mockito.verify(this.chatClient).prompt();
        Mockito.verify(this.requestSpec).system(ArgumentMatchers.anyString());
        Mockito.verify(this.requestSpec).user(ArgumentMatchers.anyString());
        Mockito.verify(this.requestSpec).call();
        Mockito.verify(this.responseSpec).entity(TestCaseDesign.class);
    }

    @Test
    void shouldRejectNullRequest() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.service.design(null));

        Mockito.verifyNoInteractions(this.chatClient);
    }

    @Test
    void shouldRejectMissingRequirementRequest() {
        TestCaseDesignRequest request = new TestCaseDesignRequest(null, this.createRequirementAnalysis(), this.createAnalyzedProjectSourceFiles());

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.service.design(request));

        Mockito.verifyNoInteractions(this.chatClient);
    }

    @Test
    void shouldRejectMissingRequirementAnalysis() {
        TestCaseDesignRequest request = new TestCaseDesignRequest(createRequirementRequest(), null, this.createAnalyzedProjectSourceFiles());

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.service.design(request));

        Mockito.verifyNoInteractions(this.chatClient);
    }

    @Test
    void shouldRejectMissingAnalyzedProjectSourceFiles() {
        TestCaseDesignRequest request = new TestCaseDesignRequest(createRequirementRequest(), this.createRequirementAnalysis(), null);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.service.design(request));

        Mockito.verifyNoInteractions(this.chatClient);
    }

    @Test
    void shouldRejectEmptyAnalyzedProjectSourceFiles() {
        TestCaseDesignRequest request = new TestCaseDesignRequest(createRequirementRequest(), this.createRequirementAnalysis(), List.of());

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.service.design(request));

        Mockito.verifyNoInteractions(this.chatClient);
    }

    @Test
    void shouldRejectInvalidGeneratedTestCaseDesign() {
        TestCaseDesign invalidDesign = new TestCaseDesign(List.of(new ExecutableTestCase(
                "TC-1", "shouldGetAccount", "AccountService",
                "getAccount(Long)", "UNIT", "Should retrieve an account", "HIGH",
                List.of(), List.of("AccountRepository"), List.of("Invoke getAccount"),
                "Account should be returned", List.of("AC-999"))),
                List.of()
        );

        Mockito.when(this.responseSpec.entity(TestCaseDesign.class)).thenReturn(invalidDesign);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.service.design(createValidRequest()));

        Mockito.verify(this.responseSpec).entity(TestCaseDesign.class);
    }

    @Test
    void shouldRejectGeneratedTestCaseWithNonExistentTargetMethod() {
        TestCaseDesign invalidDesign = new TestCaseDesign(List.of(new ExecutableTestCase(
                "TC-1", "shouldDeleteAccount", "AccountService",
                "deleteAccount(Long)", "UNIT", "Should delete an account", "HIGH",
                List.of(), List.of("AccountRepository"), List.of("Invoke deleteAccount"),
                "Account should be deleted", List.of("AC-1"))),
                List.of()
        );

        Mockito.when(this.responseSpec.entity(TestCaseDesign.class)).thenReturn(invalidDesign);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.service.design(createValidRequest()));

        Mockito.verify(this.responseSpec).entity(TestCaseDesign.class);
    }

    @Test
    void shouldRejectNullGeneratedTestCaseDesign() {
        Mockito.when(this.responseSpec.entity(TestCaseDesign.class)).thenReturn(null);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.service.design(createValidRequest()));
    }

    @Test
    void shouldIncludeProjectInformationInUserPrompt() {
        Mockito.when(this.responseSpec.entity(TestCaseDesign.class)).thenReturn(createValidDesign());

        this.service.design(createValidRequest());

        Mockito.verify(this.requestSpec).user(ArgumentMatchers.<String>argThat(prompt -> prompt.contains("AC-1") && prompt.contains("AccountService.java")
                && prompt.contains("AccountService source code"))
        );
    }

    private TestCaseDesignRequest createValidRequest() {
        return new TestCaseDesignRequest(createRequirementRequest(), this.createRequirementAnalysis(), this.createAnalyzedProjectSourceFiles());
    }

    private RequirementRequest createRequirementRequest() {
        return new RequirementRequest(List.of(new AcceptanceCriterion("AC-1", "The customer can retrieve their account.")), "Account retrieval");
    }

    private RequirementAnalysis createRequirementAnalysis() {
        return new RequirementAnalysis("Customers can retrieve their accounts.", List.of(), List.of(), List.of(), List.of());
    }

    private List<AnalyzedProjectSourceFile> createAnalyzedProjectSourceFiles() {
        AnalyzedParameter parameter = new AnalyzedParameter("accountId", "Long", "java.lang.Long", List.of(), List.of());

        AnalyzedMethod method = new AnalyzedMethod("getAccount", "Account", List.of("public"), List.of(),
                List.of(), List.of(parameter), "", List.of(), null, null);

        AnalyzedType type = new AnalyzedType("AccountService", "class", List.of("public"), null, List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(method), null, null);

        AnalyzedSourceFile analyzedSourceFile = new AnalyzedSourceFile("src/main/java/AccountService.java", "com.example.account",
                List.of(type));

        AnalyzedDependency accountRepository = new AnalyzedDependency("accountRepository", "AccountRepository",
                "com.example.account.AccountRepository", "CONSTRUCTOR", null);

        AnalyzedTypeDependencies typeDependencies = new AnalyzedTypeDependencies("AccountService", List.of(accountRepository));

        return List.of(new AnalyzedProjectSourceFile(
                new InspectedSourceFile("src/main/java/AccountService.java", "AccountService source code"),
                analyzedSourceFile, List.of(typeDependencies)));
    }

    private TestCaseDesign createValidDesign() {
        return new TestCaseDesign(List.of(new ExecutableTestCase("TC-1", "shouldGetAccount", "AccountService",
                "getAccount(Long)", "UNIT", "Should retrieve an account",
                "HIGH", List.of("Account exists", "accountId is provided"), List.of("AccountRepository"), List.of("Invoke getAccount using accountId"),
                "Account should be returned", List.of("AC-1"))), List.of());
    }
}
