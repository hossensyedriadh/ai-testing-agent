package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementAnalysis;
import io.github.hossensyedriadh.ai_testing_agent.model.*;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Collections;
import java.util.List;

class TestExecutionReportServiceTest {
    private TestExecutionReportService testExecutionReportService;
    private RequirementAnalysis requirementAnalysis;
    private TestCaseDesign testCaseDesign;
    private ExecutableTestCase testCase;
    private GeneratedTestClass generatedTestClass;
    private GeneratedTestExecutionResult executionResult;
    private TestExecutionSummary executionSummary;
    private TestWorkflowResult workflowResult;

    @BeforeEach
    void setUp() {
        this.testExecutionReportService = new TestExecutionReportService();

        this.requirementAnalysis = new RequirementAnalysis("Account activation", List.of(), List.of(), List.of(), List.of());

        this.testCase = this.createTestCase("TC-001", List.of("AC-001"));
        this.generatedTestClass = this.createGeneratedTestClass("TC-001");
        this.executionResult = this.createExecutionResult(true, true, false);
        this.executionSummary = this.createExecutionSummary();
        this.testCaseDesign = new TestCaseDesign(List.of(this.testCase), List.of("Account deactivation"));
        this.workflowResult = this.createWorkflowResult(List.of(this.testCase), List.of(this.generatedTestClass),
                List.of("build/generated/AccountServiceImplTest.java"));
    }

    @Test
    void createReportShouldMapWorkflowExecutionData() {
        TestExecutionReport report = this.testExecutionReportService.createReport(
                this.createWorkflowExecutionResult(this.workflowResult, List.of(this.executionResult)));

        Assertions.assertEquals(this.requirementAnalysis, report.requirementAnalysis());
        Assertions.assertEquals(this.executionSummary, report.summary());
        Assertions.assertEquals(List.of("Account deactivation"), report.uncoveredAreas());
        Assertions.assertEquals(1, report.testCases().size());

        TestCaseExecutionReport testCaseReport = report.testCases().getFirst();

        Assertions.assertEquals("TC-001", testCaseReport.testCaseId());
        Assertions.assertEquals("shouldActivateAccount", testCaseReport.testMethodName());
        Assertions.assertEquals("io.github.hossensyedriadh.cbs.account.AccountServiceImpl", testCaseReport.targetClassName());
        Assertions.assertEquals("activateAccount(Long)", testCaseReport.targetMethodSignature());
        Assertions.assertEquals("UNIT", testCaseReport.testType());
        Assertions.assertEquals("Test account activation", testCaseReport.description());
        Assertions.assertEquals("HIGH", testCaseReport.priority());
        Assertions.assertEquals(List.of("AC-001"), testCaseReport.acceptanceCriteriaReferences());
        Assertions.assertEquals("AccountServiceImplTest", testCaseReport.generatedTestClassName());
        Assertions.assertEquals("build/generated/AccountServiceImplTest.java", testCaseReport.generatedTestFilePath());
        Assertions.assertEquals("PASSED", testCaseReport.status());
        Assertions.assertTrue(testCaseReport.compilationSuccessful());
        Assertions.assertFalse(testCaseReport.timedOut());
        Assertions.assertEquals(0, testCaseReport.exitCode());
        Assertions.assertEquals(Duration.ofSeconds(2), testCaseReport.duration());
        Assertions.assertEquals(List.of(), testCaseReport.testResults());
        Assertions.assertEquals(List.of(), testCaseReport.errors());
    }

    @Test
    void createReportShouldPreserveTestMethodExecutionResults() {
        TestMethodExecutionResult methodResult = new TestMethodExecutionResult("AccountServiceImplTest",
                "shouldActivateAccount", "FAILED", "Expected true but was false",
                "AssertionFailedError", "stack trace");

        GeneratedTestExecutionResult failedExecutionResult = new GeneratedTestExecutionResult(
                this.executionResult.projectPath(), true, false, false, 1, Duration.ofSeconds(3),
                List.of("Gradle execution output"), List.of("Test execution failed"), List.of(methodResult));

        TestExecutionReport report = this.testExecutionReportService.createReport(
                this.createWorkflowExecutionResult(this.workflowResult, List.of(failedExecutionResult)));

        TestCaseExecutionReport testCaseReport = report.testCases().getFirst();

        Assertions.assertEquals("FAILED", testCaseReport.status());
        Assertions.assertEquals(List.of(methodResult), testCaseReport.testResults());
        Assertions.assertEquals("Expected true but was false", testCaseReport.testResults().getFirst().failureMessage());
        Assertions.assertEquals("AssertionFailedError", testCaseReport.testResults().getFirst().exceptionType());
        Assertions.assertEquals("stack trace", testCaseReport.testResults().getFirst().stackTrace());
        Assertions.assertEquals(List.of("Test execution failed"), testCaseReport.errors());
    }

    @Test
    void createReportShouldResolveCompilationFailureStatus() {
        GeneratedTestExecutionResult compilationFailure = this.createExecutionResult(false, false, false);

        TestExecutionReport report = this.testExecutionReportService.createReport(
                this.createWorkflowExecutionResult(this.workflowResult, List.of(compilationFailure)));

        Assertions.assertEquals("COMPILATION_FAILED", report.testCases().getFirst().status());
        Assertions.assertFalse(report.testCases().getFirst().compilationSuccessful());
    }

    @Test
    void createReportShouldResolveTimeoutStatus() {
        GeneratedTestExecutionResult timeout = this.createExecutionResult(true, false, true);

        TestExecutionReport report = this.testExecutionReportService.createReport(
                this.createWorkflowExecutionResult(this.workflowResult, List.of(timeout)));

        Assertions.assertEquals("TIMED_OUT", report.testCases().getFirst().status());
        Assertions.assertTrue(report.testCases().getFirst().timedOut());
    }

    @Test
    void createReportShouldPreserveAcceptanceCriteriaReferences() {
        ExecutableTestCase testCase = this.createTestCase("TC-001", List.of("AC-001", "AC-002"));
        TestWorkflowResult workflowResult = this.createWorkflowResult(List.of(testCase),
                List.of(this.generatedTestClass), List.of("build/generated/AccountServiceImplTest.java"));

        TestExecutionReport report = this.testExecutionReportService.createReport(
                this.createWorkflowExecutionResult(workflowResult, List.of(this.executionResult)));

        Assertions.assertEquals(List.of("AC-001", "AC-002"),
                report.testCases().getFirst().acceptanceCriteriaReferences());
    }

    @Test
    void createReportShouldReturnEmptyTestCasesWhenNoTestsWereDesigned() {
        TestWorkflowResult workflowResult = this.createWorkflowResult(List.of(), List.of(), List.of());

        TestExecutionReport report = this.testExecutionReportService.createReport(
                this.createWorkflowExecutionResult(workflowResult, List.of()));

        Assertions.assertTrue(report.testCases().isEmpty());
        Assertions.assertEquals(List.of("Account deactivation"), report.uncoveredAreas());
    }

    @Test
    void createReportShouldReturnImmutableTestCaseList() {
        TestExecutionReport report = this.testExecutionReportService.createReport(
                this.createWorkflowExecutionResult(this.workflowResult, List.of(this.executionResult)));

        Assertions.assertThrows(UnsupportedOperationException.class, () -> report.testCases().clear());
        Assertions.assertThrows(UnsupportedOperationException.class, () -> report.uncoveredAreas().clear());
    }

    @Test
    void createReportShouldRejectNullWorkflowExecutionResult() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testExecutionReportService.createReport(null));
    }

    @Test
    void createReportShouldRejectNullWorkflowResult() {
        TestWorkflowExecutionResult result = new TestWorkflowExecutionResult(null,
                List.of(this.executionResult), this.executionSummary);

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testExecutionReportService.createReport(result));
    }

    @Test
    void createReportShouldRejectNullExecutionResults() {
        TestWorkflowExecutionResult result = new TestWorkflowExecutionResult(this.workflowResult,
                null, this.executionSummary);

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testExecutionReportService.createReport(result));
    }

    @Test
    void createReportShouldRejectNullExecutionSummary() {
        TestWorkflowExecutionResult result = new TestWorkflowExecutionResult(this.workflowResult,
                List.of(this.executionResult), null);

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testExecutionReportService.createReport(result));
    }

    @Test
    void createReportShouldRejectIncompleteWorkflowResult() {
        TestWorkflowResult workflowResult = new TestWorkflowResult(null, this.testCaseDesign,
                List.of(this.generatedTestClass), List.of("build/generated/AccountServiceImplTest.java"));

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testExecutionReportService.createReport(
                        this.createWorkflowExecutionResult(workflowResult, List.of(this.executionResult))));
    }

    @Test
    void createReportShouldRejectMismatchedTestCaseCounts() {
        TestWorkflowResult workflowResult = this.createWorkflowResult(List.of(), List.of(this.generatedTestClass),
                List.of("build/generated/AccountServiceImplTest.java"));

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testExecutionReportService.createReport(
                        this.createWorkflowExecutionResult(workflowResult, List.of(this.executionResult))));
    }

    @Test
    void createReportShouldRejectMismatchedExecutionResultCounts() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testExecutionReportService.createReport(
                        this.createWorkflowExecutionResult(this.workflowResult, List.of())));
    }

    @Test
    void createReportShouldRejectMismatchedTestCaseIds() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("TC-002");
        TestWorkflowResult workflowResult = this.createWorkflowResult(List.of(this.testCase),
                List.of(generatedTestClass), List.of("build/generated/AccountServiceImplTest.java"));

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testExecutionReportService.createReport(
                        this.createWorkflowExecutionResult(workflowResult, List.of(this.executionResult))));
    }

    @Test
    void createReportShouldRejectNullTestCase() {
        TestWorkflowResult workflowResult = this.createWorkflowResult(
                Collections.singletonList((ExecutableTestCase) null), List.of(this.generatedTestClass),
                List.of("build/generated/AccountServiceImplTest.java"));

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testExecutionReportService.createReport(
                        this.createWorkflowExecutionResult(workflowResult, List.of(this.executionResult))));
    }

    @Test
    void createReportShouldRejectNullGeneratedTestClass() {
        TestWorkflowResult workflowResult = this.createWorkflowResult(List.of(this.testCase),
                Collections.singletonList(null),
                List.of("build/generated/AccountServiceImplTest.java"));

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testExecutionReportService.createReport(
                        this.createWorkflowExecutionResult(workflowResult, List.of(this.executionResult))));
    }

    @Test
    void createReportShouldRejectNullExecutionResultEntry() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testExecutionReportService.createReport(
                        this.createWorkflowExecutionResult(this.workflowResult,
                                Collections.singletonList(null))));
    }

    @Test
    void createReportShouldRejectNullGeneratedTestFilePath() {
        TestWorkflowResult workflowResult = this.createWorkflowResult(List.of(this.testCase),
                List.of(this.generatedTestClass), Collections.singletonList((String) null));

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testExecutionReportService.createReport(this.createWorkflowExecutionResult(workflowResult, List.of(this.executionResult))));
    }

    private TestWorkflowResult createWorkflowResult(List<ExecutableTestCase> testCases, List<GeneratedTestClass> generatedTestClasses, List<String> generatedTestFilePaths) {
        return new TestWorkflowResult(this.requirementAnalysis, new TestCaseDesign(testCases, List.of("Account deactivation")),
                generatedTestClasses, generatedTestFilePaths);
    }

    private TestWorkflowExecutionResult createWorkflowExecutionResult(TestWorkflowResult workflowResult, List<GeneratedTestExecutionResult> executionResults) {
        return new TestWorkflowExecutionResult(workflowResult, executionResults, this.executionSummary);
    }

    private ExecutableTestCase createTestCase(String id, List<String> acceptanceCriteriaReferences) {
        return new ExecutableTestCase(id, "shouldActivateAccount",
                "io.github.hossensyedriadh.cbs.account.AccountServiceImpl",
                "activateAccount(Long)", "UNIT", "Test account activation", "HIGH",
                List.of(), List.of(), List.of(), "Account should be activated",
                acceptanceCriteriaReferences);
    }

    private GeneratedTestClass createGeneratedTestClass(String testCaseId) {
        return new GeneratedTestClass(testCaseId, "io.github.hossensyedriadh.cbs.account.AccountServiceImpl",
                "io.github.hossensyedriadh.cbs.account", "AccountServiceImplTest",
                "class AccountServiceImplTest {}", List.of(), List.of());
    }

    private GeneratedTestExecutionResult createExecutionResult(boolean compilationSuccessful, boolean executionSuccessful, boolean timedOut) {
        return new GeneratedTestExecutionResult("project", compilationSuccessful, executionSuccessful,
                timedOut, executionSuccessful ? 0 : 1, Duration.ofSeconds(2),
                List.of("Gradle execution output"), List.of(), List.of());
    }

    private TestExecutionSummary createExecutionSummary() {
        return new TestExecutionSummary(1, 1, 0, 0, 0,
                1, 1, 0, 0, Duration.ofSeconds(2), true);
    }
}