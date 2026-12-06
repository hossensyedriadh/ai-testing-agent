
package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.*;
import io.github.hossensyedriadh.ai_testing_agent.model.AnalyzedProjectSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.ExecutableTestCase;
import io.github.hossensyedriadh.ai_testing_agent.model.InspectedSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.TestCaseDesign;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Set;

class TestCaseDesignValidatorTest {
    private TestCaseDesignValidator validator;
    private Set<String> validCriterionIds;

    @BeforeEach
    void setUp() {
        this.validator = new TestCaseDesignValidator();
        this.validCriterionIds = Set.of("AC-1", "AC-2");
    }

    @Test
    void shouldAcceptValidTestCaseDesign() {
        TestCaseDesign design = new TestCaseDesign(List.of(this.createTestCase("TC-1", "AC-1"), this.createTestCase("TC-2", "AC-2")
        ), List.of());

        Assertions.assertDoesNotThrow(() -> this.validator.validate(design, this.validCriterionIds));
    }

    @Test
    void shouldRejectNullTestCaseDesign() {
        this.assertValidationFails(null, this.validCriterionIds);
    }

    @Test
    void shouldRejectEmptyTestCases() {
        TestCaseDesign design = new TestCaseDesign(List.of(), List.of());

        this.assertValidationFails(design, this.validCriterionIds);
    }

    @Test
    void shouldRejectNullAcceptanceCriterionIds() {
        this.assertValidationFails(new TestCaseDesign(List.of(this.createTestCase("TC-1", "AC-1")), List.of()), null);
    }

    @Test
    void shouldRejectEmptyAcceptanceCriterionIds() {
        this.assertValidationFails(new TestCaseDesign(List.of(this.createTestCase("TC-1", "AC-1")), List.of()), Set.of());
    }

    @Test
    void shouldRejectNullTestCase() {
        TestCaseDesign design = new TestCaseDesign(Collections.singletonList(null), List.of());

        this.assertValidationFails(design, this.validCriterionIds);
    }

    @Test
    void shouldRejectDuplicateTestCaseIds() {
        TestCaseDesign design = new TestCaseDesign(List.of(this.createTestCase("TC-1", "AC-1"), this.createTestCase("TC-1", "AC-2")),
                List.of()
        );

        this.assertValidationFails(design, this.validCriterionIds);
    }

    @Test
    void shouldRejectBlankTestMethodName() {
        ExecutableTestCase testCase = new ExecutableTestCase("TC-1", " ", "AccountService",
                "getAccount(Long)", "UNIT", "Test description",
                "HIGH", List.of(), List.of(), List.of("Execute method"), "Expected result", List.of("AC-1")
        );

        this.assertValidationFails(new TestCaseDesign(List.of(testCase), List.of()), this.validCriterionIds);
    }

    @Test
    void shouldRejectInvalidTestType() {
        ExecutableTestCase testCase = this.createTestCase("TC-1", "AC-1", "END_TO_END");

        this.assertValidationFails(new TestCaseDesign(List.of(testCase), List.of()), this.validCriterionIds);
    }

    @Test
    void shouldRejectInvalidPriority() {
        ExecutableTestCase testCase = this.createTestCase("TC-1", "AC-1", "UNIT", "URGENT");

        this.assertValidationFails(new TestCaseDesign(List.of(testCase), List.of()), this.validCriterionIds);
    }

    @Test
    void shouldRejectEmptyTestSteps() {
        ExecutableTestCase testCase = new ExecutableTestCase("TC-1", "shouldGetAccount", "AccountService",
                "getAccount(Long)", "UNIT", "Test description", "HIGH", List.of(), List.of(),
                List.of(), "Expected result", List.of("AC-1"));

        this.assertValidationFails(new TestCaseDesign(List.of(testCase), List.of()), this.validCriterionIds);
    }

    @Test
    void shouldRejectBlankTestStep() {
        ExecutableTestCase testCase = new ExecutableTestCase("TC-1", "shouldGetAccount", "AccountService",
                "getAccount(Long)", "UNIT", "Test description",
                "HIGH", List.of(), List.of(), List.of(" "),
                "Expected result", List.of("AC-1")
        );

        this.assertValidationFails(new TestCaseDesign(List.of(testCase), List.of()), this.validCriterionIds);
    }

    @Test
    void shouldRejectEmptyAcceptanceCriteriaReferences() {
        ExecutableTestCase testCase = new ExecutableTestCase("TC-1", "shouldGetAccount", "AccountService",
                "getAccount(Long)", "UNIT", "Test description",
                "HIGH", List.of(), List.of(), List.of("Execute method"),
                "Expected result", List.of()
        );

        this.assertValidationFails(new TestCaseDesign(List.of(testCase), List.of()), this.validCriterionIds);
    }

    @Test
    void shouldRejectUnknownAcceptanceCriterionReference() {
        ExecutableTestCase testCase = this.createTestCase("TC-1", "AC-999");

        this.assertValidationFails(new TestCaseDesign(List.of(testCase), List.of()), this.validCriterionIds);
    }

    @Test
    void shouldRejectUncoveredAcceptanceCriteria() {
        TestCaseDesign design = new TestCaseDesign(List.of(this.createTestCase("TC-1", "AC-1")), List.of());

        this.assertValidationFails(design, this.validCriterionIds);
    }

    @Test
    void shouldRejectNullPreconditions() {
        ExecutableTestCase testCase = new ExecutableTestCase("TC-1", "shouldGetAccount", "AccountService",
                "getAccount(Long)", "UNIT", "Test description",
                "HIGH", null, List.of(), List.of("Execute method"),
                "Expected result", List.of("AC-1")
        );

        this.assertValidationFails(new TestCaseDesign(List.of(testCase), List.of()), this.validCriterionIds);
    }

    @Test
    void shouldRejectNullMockedDependencies() {
        ExecutableTestCase testCase = new ExecutableTestCase("TC-1", "shouldGetAccount", "AccountService",
                "getAccount(Long)", "UNIT", "Test description",
                "HIGH", List.of(), null, List.of("Execute method"),
                "Expected result", List.of("AC-1")
        );

        this.assertValidationFails(new TestCaseDesign(List.of(testCase), List.of()), this.validCriterionIds);
    }

    @Test
    void shouldRejectNullUncoveredAreas() {
        TestCaseDesign design = new TestCaseDesign(List.of(this.createTestCase("TC-1", "AC-1")), null);

        this.assertValidationFails(design, this.validCriterionIds);
    }

    @Test
    void shouldAcceptValidTargetClassAndMethod() {
        TestCaseDesign design = this.createValidDesign();

        Assertions.assertDoesNotThrow(() -> this.validator.validate(design, this.validCriterionIds, this.createSourceFiles()));
    }

    @Test
    void shouldAcceptFullyQualifiedTargetClassName() {
        ExecutableTestCase testCase = this.createTestCase("TC-1", "AC-1", "UNIT", "HIGH", "com.example.AccountService");

        TestCaseDesign design = this.createDesign(testCase);

        Assertions.assertDoesNotThrow(() -> this.validator.validate(design, this.validCriterionIds, this.createSourceFiles()));
    }

    @Test
    void shouldRejectNonExistentTargetClass() {
        ExecutableTestCase testCase = this.createTestCase("TC-1", "AC-1", "UNIT", "HIGH", "CustomerService");

        TestCaseDesign design = this.createDesign(testCase);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(design, this.validCriterionIds, this.createSourceFiles()));
    }

    @Test
    void shouldRejectNonExistentTargetMethod() {
        ExecutableTestCase testCase = new ExecutableTestCase("TC-1", "shouldDeleteAccount", "AccountService",
                "deleteAccount(Long)", "UNIT", "Test description",
                "HIGH", List.of(), List.of(), List.of("Execute method"),
                "Expected result", List.of("AC-1", "AC-2")
        );

        TestCaseDesign design = this.createDesign(testCase);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(design, this.validCriterionIds, this.createSourceFiles()));
    }

    @Test
    void shouldRejectIncorrectTargetMethodParameterType() {
        ExecutableTestCase testCase = new ExecutableTestCase("TC-1", "shouldGetAccount", "AccountService",
                "getAccount(String)", "UNIT", "Test description",
                "HIGH", List.of(), List.of(), List.of("Execute method"),
                "Expected result", List.of("AC-1", "AC-2")
        );

        TestCaseDesign design = this.createDesign(testCase);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(design, this.validCriterionIds, this.createSourceFiles()));
    }

    @Test
    void shouldAcceptCorrectOverloadedMethodSignature() {
        AnalyzedType type = this.createAccountServiceType(List.of(this.createMethod("String"), this.createMethod("Long")));

        List<AnalyzedProjectSourceFile> sourceFiles = this.createSourceFiles(type);

        Assertions.assertDoesNotThrow(() -> this.validator.validate(this.createValidDesign(), this.validCriterionIds, sourceFiles));
    }

    @Test
    void shouldRejectNonMatchingOverloadedMethodSignature() {
        AnalyzedType type = this.createAccountServiceType(List.of(this.createMethod("String")));

        List<AnalyzedProjectSourceFile> sourceFiles = this.createSourceFiles(type);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createValidDesign(), this.validCriterionIds, sourceFiles));
    }

    @Test
    void shouldRejectNullAnalyzedSourceFiles() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createValidDesign(), this.validCriterionIds, null));
    }

    @Test
    void shouldRejectEmptyAnalyzedSourceFiles() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createValidDesign(), this.validCriterionIds, List.of()));
    }

    @Test
    void shouldAcceptMockedDependencyByName() {
        ExecutableTestCase testCase = this.createTestCaseWithMockedDependency("accountRepository");

        Assertions.assertDoesNotThrow(() -> this.validator.validate(this.createDesign(testCase), this.validCriterionIds, this.createSourceFiles()));
    }

    @Test
    void shouldAcceptMockedDependencyBySimpleTypeName() {
        ExecutableTestCase testCase = this.createTestCaseWithMockedDependency("AccountRepository");

        Assertions.assertDoesNotThrow(() -> this.validator.validate(this.createDesign(testCase), this.validCriterionIds, this.createSourceFiles()));
    }

    @Test
    void shouldAcceptMockedDependencyByFullyQualifiedTypeName() {
        ExecutableTestCase testCase = this.createTestCaseWithMockedDependency("com.example.account.AccountRepository");

        Assertions.assertDoesNotThrow(() -> this.validator.validate(this.createDesign(testCase), this.validCriterionIds, this.createSourceFiles()));
    }

    @Test
    void shouldRejectNonExistentMockedDependency() {
        ExecutableTestCase testCase = this.createTestCaseWithMockedDependency("CustomerRepository");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createDesign(testCase), this.validCriterionIds,
                this.createSourceFiles()));
    }

    private ExecutableTestCase createTestCase(String id, String criterionId) {
        return this.createTestCase(id, criterionId, "UNIT", "HIGH");
    }

    private ExecutableTestCase createTestCase(String id, String criterionId, String testType) {
        return this.createTestCase(id, criterionId, testType, "HIGH");
    }

    private ExecutableTestCase createTestCase(String id, String criterionId, String testType, String priority) {
        return this.createTestCase(id, criterionId, testType, priority, "AccountService");
    }

    private ExecutableTestCase createTestCase(String id, String criterionId, String testType, String priority, String targetClassName) {
        return new ExecutableTestCase(id, "shouldGetAccount", targetClassName,
                "getAccount(Long)", testType, "Should retrieve an account", priority,
                List.of("Account exists"), List.of("AccountRepository"), List.of("Invoke getAccount"),
                "Account should be returned", List.of(criterionId));
    }

    private ExecutableTestCase createTestCaseWithMockedDependency(String dependency) {
        return new ExecutableTestCase("TC-1", "shouldGetAccount", "AccountService",
                "getAccount(Long)", "UNIT", "Should retrieve an account", "HIGH",
                List.of("Account exists"), List.of(dependency), List.of("Invoke getAccount"),
                "Account should be returned", List.of("AC-1"));
    }

    private TestCaseDesign createValidDesign() {
        return new TestCaseDesign(List.of(this.createTestCase("TC-1", "AC-1"), this.createTestCase("TC-2", "AC-2")), List.of());
    }

    private TestCaseDesign createDesign(ExecutableTestCase testCase) {
        return new TestCaseDesign(List.of(testCase, this.createTestCase("TC-2", "AC-2")), List.of());
    }

    private List<AnalyzedProjectSourceFile> createSourceFiles() {
        return this.createSourceFiles(this.createAccountServiceType(List.of(this.createMethod("Long"))));
    }

    private List<AnalyzedProjectSourceFile> createSourceFiles(AnalyzedType type) {
        AnalyzedSourceFile analyzedSourceFile = new AnalyzedSourceFile("src/main/java/com/example/AccountService.java", "com.example",
                List.of(type));

        AnalyzedDependency accountRepository = new AnalyzedDependency("accountRepository", "AccountRepository",
                "com.example.account.AccountRepository", "CONSTRUCTOR", null);

        AnalyzedTypeDependencies typeDependencies = new AnalyzedTypeDependencies("AccountService",
                List.of(accountRepository));

        return List.of(new AnalyzedProjectSourceFile(
                new InspectedSourceFile("src/main/java/com/example/AccountService.java", "AccountService source code"),
                analyzedSourceFile, List.of(typeDependencies)));
    }

    private AnalyzedType createAccountServiceType(List<AnalyzedMethod> methods) {
        return new AnalyzedType("AccountService", "class", List.of("public"), null, List.of(), List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), methods, null, null);
    }

    private AnalyzedMethod createMethod(String parameterType) {
        AnalyzedParameter parameter = new AnalyzedParameter("accountId", parameterType, "java.lang." + parameterType, List.of(), List.of());

        return new AnalyzedMethod("getAccount", "Account", List.of("public"), List.of(),
                List.of(), List.of(parameter), "", List.of(), null, null);
    }

    private void assertValidationFails(TestCaseDesign design, Set<String> criterionIds) {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(design, criterionIds));
    }
}
