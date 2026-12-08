package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.SourceIndex;
import io.github.hossensyedriadh.ai_testing_agent.dto.AcceptanceCriterion;
import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementAnalysis;
import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementRequest;
import io.github.hossensyedriadh.ai_testing_agent.model.*;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

@ExtendWith(MockitoExtension.class)
class TestWorkflowServiceTest {
    @Mock
    private ProjectInspectionService projectInspectionService;

    @Mock
    private RequirementAnalyzer requirementAnalyzer;

    @Mock
    private TestCaseDesignService testCaseDesignService;

    @Mock
    private TestGenerationService testGenerationService;

    @Mock
    private GeneratedTestFileService generatedTestFileService;

    @Mock
    private GeneratedTestExecutionService generatedTestExecutionService;

    @Mock
    private TestExecutionReportService testExecutionReportService;

    @InjectMocks
    private TestWorkflowService testWorkflowService;

    @TempDir
    Path workspace;

    private RequirementRequest requirementRequest;

    private ProjectAnalysisResult projectAnalysisResult;

    private RequirementAnalysis requirementAnalysis;

    private List<AnalyzedProjectSourceFile> analyzedProjectSourceFiles;

    private ExecutableTestCase firstTestCase;

    private ExecutableTestCase secondTestCase;

    private GeneratedTestClass firstGeneratedTestClass;

    private GeneratedTestClass secondGeneratedTestClass;

    @BeforeEach
    void setUp() {
        this.requirementRequest = new RequirementRequest(List.of(new AcceptanceCriterion("AC-001", "Account can be activated")),
                "Account activation and deactivation");

        AnalyzedProjectSourceFile analyzedProjectSourceFile = new AnalyzedProjectSourceFile(new InspectedSourceFile("cbs/src/main/java/AccountServiceImpl.java", ""),
                new io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedSourceFile(
                        "AccountServiceImpl.java", "io.github.hossensyedriadh.cbs.account",
                        List.of()),
                List.of());

        this.analyzedProjectSourceFiles = List.of(analyzedProjectSourceFile);

        this.projectAnalysisResult = new ProjectAnalysisResult(Map.of("cbs", this.analyzedProjectSourceFiles), new SourceIndex());

        this.requirementAnalysis = new RequirementAnalysis("Account activation and deactivation", List.of(), List.of(), List.of(), List.of());

        this.firstTestCase = this.createTestCase("TC-001", "activateAccount");
        this.secondTestCase = this.createTestCase("TC-002", "deactivateAccount");

        this.firstGeneratedTestClass = this.createGeneratedTestClass("TC-001", "AccountServiceImplTest");
        this.secondGeneratedTestClass = this.createGeneratedTestClass("TC-002", "AccountServiceImplTest2");
    }

    @Test
    void designTestsShouldAnalyzeDesignGenerateAndWriteTestClasses() throws IOException {
        TestCaseDesign testCaseDesign = new TestCaseDesign(List.of(this.firstTestCase, this.secondTestCase), List.of());

        Mockito.when(this.projectInspectionService.analyzeProjectResult()).thenReturn(this.projectAnalysisResult);
        Mockito.when(this.requirementAnalyzer.analyze(this.requirementRequest, this.projectAnalysisResult)).thenReturn(this.requirementAnalysis);
        Mockito.when(this.testCaseDesignService.design(ArgumentMatchers.any(TestCaseDesignRequest.class))).thenReturn(testCaseDesign);
        Mockito.when(this.testGenerationService.generate(ArgumentMatchers.any(TestGenerationRequest.class), ArgumentMatchers.eq(this.projectAnalysisResult.sourceIndex())))
                .thenReturn(this.firstGeneratedTestClass, this.secondGeneratedTestClass);
        Mockito.when(this.generatedTestFileService.write(ArgumentMatchers.any(ExecutableTestCase.class), ArgumentMatchers.any(GeneratedTestClass.class), ArgumentMatchers.eq(this.analyzedProjectSourceFiles)))
                .thenReturn(this.workspace.resolve("AccountServiceImplTest.java"), this.workspace.resolve("AccountServiceImplTest2.java"));

        TestWorkflowResult result = this.testWorkflowService.designTests(this.requirementRequest);

        Assertions.assertEquals(this.requirementAnalysis, result.requirementAnalysis());
        Assertions.assertEquals(testCaseDesign, result.testCaseDesign());
        Assertions.assertEquals(List.of(this.firstGeneratedTestClass, this.secondGeneratedTestClass), result.generatedTestClasses());
        Assertions.assertEquals(List.of(this.workspace.resolve("AccountServiceImplTest.java").toString(),
                this.workspace.resolve("AccountServiceImplTest2.java").toString()), result.generatedTestFilePaths());

        Mockito.verify(this.projectInspectionService, Mockito.times(1)).analyzeProjectResult();
        Mockito.verify(this.requirementAnalyzer).analyze(this.requirementRequest, this.projectAnalysisResult);
        Mockito.verify(this.testCaseDesignService).design(ArgumentMatchers.any(TestCaseDesignRequest.class));
        Mockito.verify(this.testGenerationService, Mockito.times(2)).generate(ArgumentMatchers.any(TestGenerationRequest.class), ArgumentMatchers.eq(this.projectAnalysisResult.sourceIndex()));
        Mockito.verify(this.generatedTestFileService).write(this.firstTestCase, this.firstGeneratedTestClass, this.analyzedProjectSourceFiles);
        Mockito.verify(this.generatedTestFileService).write(this.secondTestCase, this.secondGeneratedTestClass, this.analyzedProjectSourceFiles);
    }

    @Test
    void designTestsShouldReturnEmptyListsWhenNoTestCasesAreDesigned() throws IOException {
        TestCaseDesign testCaseDesign = new TestCaseDesign(List.of(), List.of("Uncovered area"));

        Mockito.when(this.projectInspectionService.analyzeProjectResult()).thenReturn(this.projectAnalysisResult);
        Mockito.when(this.requirementAnalyzer.analyze(this.requirementRequest, this.projectAnalysisResult)).thenReturn(this.requirementAnalysis);
        Mockito.when(this.testCaseDesignService.design(ArgumentMatchers.any(TestCaseDesignRequest.class))).thenReturn(testCaseDesign);

        TestWorkflowResult result = this.testWorkflowService.designTests(this.requirementRequest);

        Assertions.assertEquals(List.of(), result.generatedTestClasses());
        Assertions.assertEquals(List.of(), result.generatedTestFilePaths());

        Mockito.verify(this.testGenerationService, Mockito.never()).generate(ArgumentMatchers.any(), ArgumentMatchers.any());
        Mockito.verify(this.generatedTestFileService, Mockito.never()).write(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    void designTestsShouldNotGenerateTestsWhenRequirementAnalysisFails() throws IOException {
        Mockito.when(this.projectInspectionService.analyzeProjectResult()).thenReturn(this.projectAnalysisResult);
        Mockito.when(this.requirementAnalyzer.analyze(this.requirementRequest, this.projectAnalysisResult)).thenThrow(new IllegalStateException("Requirement analysis failed"));

        Assertions.assertThrows(IllegalStateException.class, () -> this.testWorkflowService.designTests(this.requirementRequest));

        Mockito.verify(this.testCaseDesignService, Mockito.never()).design(ArgumentMatchers.any());
        Mockito.verify(this.testGenerationService, Mockito.never()).generate(ArgumentMatchers.any(), ArgumentMatchers.any());
        Mockito.verify(this.generatedTestFileService, Mockito.never()).write(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    void designTestsShouldNotGenerateTestsWhenTestCaseDesignFails() throws IOException {
        Mockito.when(this.projectInspectionService.analyzeProjectResult()).thenReturn(this.projectAnalysisResult);
        Mockito.when(this.requirementAnalyzer.analyze(this.requirementRequest, this.projectAnalysisResult)).thenReturn(this.requirementAnalysis);
        Mockito.when(this.testCaseDesignService.design(ArgumentMatchers.any(TestCaseDesignRequest.class))).thenThrow(new IllegalStateException("Test case design failed"));

        Assertions.assertThrows(IllegalStateException.class, () -> this.testWorkflowService.designTests(this.requirementRequest));

        Mockito.verify(this.testGenerationService, Mockito.never()).generate(ArgumentMatchers.any(), ArgumentMatchers.any());
        Mockito.verify(this.generatedTestFileService, Mockito.never()).write(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    void designTestsShouldNotWriteFilesWhenTestGenerationFails() throws IOException {
        TestCaseDesign testCaseDesign = new TestCaseDesign(List.of(this.firstTestCase, this.secondTestCase), List.of());

        Mockito.when(this.projectInspectionService.analyzeProjectResult()).thenReturn(this.projectAnalysisResult);
        Mockito.when(this.requirementAnalyzer.analyze(this.requirementRequest, this.projectAnalysisResult)).thenReturn(this.requirementAnalysis);
        Mockito.when(this.testCaseDesignService.design(ArgumentMatchers.any(TestCaseDesignRequest.class))).thenReturn(testCaseDesign);
        Mockito.when(this.testGenerationService.generate(ArgumentMatchers.any(TestGenerationRequest.class), ArgumentMatchers.any())).thenReturn(this.firstGeneratedTestClass)
                .thenThrow(new IllegalStateException("Test generation failed"));

        Assertions.assertThrows(IllegalStateException.class, () -> this.testWorkflowService.designTests(this.requirementRequest));

        Mockito.verify(this.generatedTestFileService, Mockito.never()).write(ArgumentMatchers.any(), ArgumentMatchers.any(), ArgumentMatchers.any());
    }

    @Test
    void designTestsShouldPropagateFileWritingFailure() throws IOException {
        TestCaseDesign testCaseDesign = new TestCaseDesign(List.of(this.firstTestCase), List.of());

        Mockito.when(this.projectInspectionService.analyzeProjectResult()).thenReturn(this.projectAnalysisResult);
        Mockito.when(this.requirementAnalyzer.analyze(this.requirementRequest, this.projectAnalysisResult)).thenReturn(this.requirementAnalysis);
        Mockito.when(this.testCaseDesignService.design(ArgumentMatchers.any(TestCaseDesignRequest.class))).thenReturn(testCaseDesign);
        Mockito.when(this.testGenerationService.generate(ArgumentMatchers.any(TestGenerationRequest.class), ArgumentMatchers.any())).thenReturn(this.firstGeneratedTestClass);
        Mockito.when(this.generatedTestFileService.write(this.firstTestCase, this.firstGeneratedTestClass, this.analyzedProjectSourceFiles))
                .thenThrow(new IOException("File writing failed"));

        Assertions.assertThrows(IOException.class, () -> this.testWorkflowService.designTests(this.requirementRequest));

        Mockito.verify(this.generatedTestFileService).write(this.firstTestCase, this.firstGeneratedTestClass, this.analyzedProjectSourceFiles);
    }

    @Test
    void executeTestsShouldExecuteAllGeneratedTestClasses() throws IOException, InterruptedException {
        TestWorkflowResult workflowResult = new TestWorkflowResult(this.requirementAnalysis, new TestCaseDesign(List.of(this.firstTestCase, this.secondTestCase), List.of()),
                List.of(this.firstGeneratedTestClass, this.secondGeneratedTestClass),
                List.of(this.workspace.resolve("AccountServiceImplTest.java").toString(), this.workspace.resolve("AccountServiceImplTest2.java").toString())
        );

        GeneratedTestExecutionResult firstExecutionResult = this.createExecutionResult(true);
        GeneratedTestExecutionResult secondExecutionResult = this.createExecutionResult(true);

        Mockito.when(this.generatedTestExecutionService.execute(this.firstGeneratedTestClass, workflowResult.generatedTestFilePaths().get(0))).thenReturn(firstExecutionResult);
        Mockito.when(this.generatedTestExecutionService.execute(this.secondGeneratedTestClass, workflowResult.generatedTestFilePaths().get(1))).thenReturn(secondExecutionResult);

        TestWorkflowExecutionResult result = this.testWorkflowService.executeTests(workflowResult);

        Assertions.assertEquals(workflowResult, result.workflowResult());
        Assertions.assertEquals(List.of(firstExecutionResult, secondExecutionResult), result.executionResults());

        Mockito.verify(this.generatedTestExecutionService).execute(this.firstGeneratedTestClass, workflowResult.generatedTestFilePaths().get(0));
        Mockito.verify(this.generatedTestExecutionService).execute(this.secondGeneratedTestClass, workflowResult.generatedTestFilePaths().get(1));
    }

    @Test
    void executeTestsShouldReturnFailedExecutionResults() throws IOException, InterruptedException {
        TestWorkflowResult workflowResult = new TestWorkflowResult(this.requirementAnalysis, new TestCaseDesign(List.of(this.firstTestCase), List.of()),
                List.of(this.firstGeneratedTestClass), List.of(this.workspace.resolve("AccountServiceImplTest.java").toString())
        );

        GeneratedTestExecutionResult failedExecutionResult = this.createExecutionResult(false);

        Mockito.when(this.generatedTestExecutionService.execute(this.firstGeneratedTestClass, workflowResult.generatedTestFilePaths().getFirst())).thenReturn(failedExecutionResult);

        TestWorkflowExecutionResult result = this.testWorkflowService.executeTests(workflowResult);

        Assertions.assertEquals(1, result.executionResults().size());
        Assertions.assertFalse(result.executionResults().getFirst().executionSuccessful());
        Assertions.assertEquals(failedExecutionResult, result.executionResults().getFirst());
    }

    @Test
    void executeTestsShouldPropagateIOException() throws IOException, InterruptedException {
        TestWorkflowResult workflowResult = new TestWorkflowResult(this.requirementAnalysis, new TestCaseDesign(List.of(this.firstTestCase), List.of()),
                List.of(this.firstGeneratedTestClass), List.of(this.workspace.resolve("AccountServiceImplTest.java").toString()));

        Mockito.when(this.generatedTestExecutionService.execute(this.firstGeneratedTestClass, workflowResult.generatedTestFilePaths().getFirst()))
                .thenThrow(new IOException("Gradle execution failed"));

        Assertions.assertThrows(IOException.class, () -> this.testWorkflowService.executeTests(workflowResult));

        Mockito.verify(this.generatedTestExecutionService).execute(this.firstGeneratedTestClass, workflowResult.generatedTestFilePaths().getFirst());
    }

    @Test
    void executeTestsShouldPropagateInterruption() throws IOException, InterruptedException {
        TestWorkflowResult workflowResult = new TestWorkflowResult(this.requirementAnalysis, new TestCaseDesign(List.of(this.firstTestCase), List.of()),
                List.of(this.firstGeneratedTestClass), List.of(this.workspace.resolve("AccountServiceImplTest.java").toString()));

        Mockito.when(this.generatedTestExecutionService.execute(this.firstGeneratedTestClass, workflowResult.generatedTestFilePaths().getFirst()))
                .thenThrow(new InterruptedException("Execution interrupted"));

        Assertions.assertThrows(InterruptedException.class, () -> this.testWorkflowService.executeTests(workflowResult));
    }

    @Test
    void designTestsShouldRollbackPreviouslyWrittenFilesWhenFileWritingFails() throws IOException {
        Path firstFile = this.workspace.resolve("AccountServiceImplTest.java");

        Mockito.when(this.projectInspectionService.analyzeProjectResult()).thenReturn(this.projectAnalysisResult);
        Mockito.when(this.requirementAnalyzer.analyze(this.requirementRequest, this.projectAnalysisResult))
                .thenReturn(this.requirementAnalysis);
        Mockito.when(this.testCaseDesignService.design(ArgumentMatchers.any(TestCaseDesignRequest.class)))
                .thenReturn(new TestCaseDesign(List.of(this.firstTestCase, this.secondTestCase), List.of()));
        Mockito.when(this.testGenerationService.generate(ArgumentMatchers.any(TestGenerationRequest.class),
                        ArgumentMatchers.any(SourceIndex.class)))
                .thenReturn(this.firstGeneratedTestClass, this.secondGeneratedTestClass);
        Mockito.when(this.generatedTestFileService.write(this.firstTestCase, this.firstGeneratedTestClass,
                this.analyzedProjectSourceFiles)).thenReturn(firstFile);
        Mockito.when(this.generatedTestFileService.write(this.secondTestCase, this.secondGeneratedTestClass,
                this.analyzedProjectSourceFiles)).thenThrow(new IOException("File writing failed"));

        Mockito.doNothing().when(this.generatedTestFileService).deleteGeneratedTestFile(firstFile);

        Assertions.assertThrows(IOException.class,
                () -> this.testWorkflowService.designTests(this.requirementRequest));

        Mockito.verify(this.generatedTestFileService).deleteGeneratedTestFile(firstFile);
    }

    @Test
    void executeTestsShouldRejectNullWorkflowResult() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testWorkflowService.executeTests(null));
    }

    @Test
    void executeTestsShouldRejectMismatchedTestCaseAndGeneratedClassCounts() {
        TestWorkflowResult workflowResult = new TestWorkflowResult(
                this.requirementAnalysis,
                new TestCaseDesign(List.of(this.firstTestCase, this.secondTestCase), List.of()),
                List.of(this.firstGeneratedTestClass),
                List.of(this.workspace.resolve("AccountServiceImplTest.java").toString())
        );

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testWorkflowService.executeTests(workflowResult));

        Mockito.verifyNoInteractions(this.generatedTestExecutionService);
    }

    @Test
    void executeTestsShouldRejectMismatchedGeneratedClassAndFilePathCounts() {
        TestWorkflowResult workflowResult = new TestWorkflowResult(this.requirementAnalysis, new TestCaseDesign(List.of(this.firstTestCase), List.of()),
                List.of(this.firstGeneratedTestClass), List.of());

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testWorkflowService.executeTests(workflowResult));

        Mockito.verifyNoInteractions(this.generatedTestExecutionService);
    }

    @Test
    void executeTestsShouldRejectGeneratedClassThatDoesNotMatchTestCase() {
        GeneratedTestClass mismatchedGeneratedTestClass = new GeneratedTestClass("AC-999", this.firstGeneratedTestClass.targetClassName(),
                this.firstGeneratedTestClass.packageName(), this.firstGeneratedTestClass.className(), this.firstGeneratedTestClass.sourceCode(),
                List.of(), List.of());

        TestWorkflowResult workflowResult = new TestWorkflowResult(this.requirementAnalysis, new TestCaseDesign(List.of(this.firstTestCase), List.of()),
                List.of(mismatchedGeneratedTestClass), List.of(this.workspace.resolve("AccountServiceImplTest.java").toString()));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testWorkflowService.executeTests(workflowResult));

        Mockito.verifyNoInteractions(this.generatedTestExecutionService);
    }

    @Test
    void executeTestsShouldRejectBlankGeneratedTestFilePath() {
        TestWorkflowResult workflowResult = new TestWorkflowResult(this.requirementAnalysis, new TestCaseDesign(List.of(this.firstTestCase), List.of()),
                List.of(this.firstGeneratedTestClass), List.of(" "));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testWorkflowService.executeTests(workflowResult));

        Mockito.verifyNoInteractions(this.generatedTestExecutionService);
    }

    @Test
    void executeTestsShouldRejectGeneratedTestFilePathThatDoesNotMatchClassName() {
        TestWorkflowResult workflowResult = new TestWorkflowResult(this.requirementAnalysis, new TestCaseDesign(List.of(this.firstTestCase), List.of()),
                List.of(this.firstGeneratedTestClass), List.of(this.workspace.resolve("AnotherTest.java").toString()));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testWorkflowService.executeTests(workflowResult));

        Mockito.verifyNoInteractions(this.generatedTestExecutionService);
    }

    @Test
    void summarizeExecutionResultsShouldCountSuccessfulExecutions() {
        TestMethodExecutionResult firstMethod = new TestMethodExecutionResult(
                "AccountServiceImplTest", "shouldActivateAccount", "PASSED", null, null, null);
        TestMethodExecutionResult secondMethod = new TestMethodExecutionResult(
                "AccountServiceImplTest", "shouldDeactivateAccount", "PASSED", null, null, null);

        GeneratedTestExecutionResult firstResult = new GeneratedTestExecutionResult(this.workspace.toString(), true, true,
                false, 0, Duration.ofSeconds(2), List.of(), List.of(), List.of(firstMethod, secondMethod));
        GeneratedTestExecutionResult secondResult = this.createExecutionResult(true);

        TestExecutionSummary summary = this.testWorkflowService.summarizeExecutionResults(List.of(firstResult, secondResult));

        Assertions.assertEquals(2, summary.totalTestClasses());
        Assertions.assertEquals(2, summary.passedTestClasses());
        Assertions.assertEquals(0, summary.failedTestClasses());
        Assertions.assertEquals(0, summary.compilationFailures());
        Assertions.assertEquals(0, summary.timedOutTestClasses());
        Assertions.assertEquals(2, summary.totalTestMethods());
        Assertions.assertEquals(2, summary.passedTestMethods());
        Assertions.assertEquals(0, summary.failedTestMethods());
        Assertions.assertEquals(0, summary.skippedTestMethods());
        Assertions.assertEquals(Duration.ofSeconds(4), summary.totalDuration());
        Assertions.assertTrue(summary.executionSuccessful());
    }

    @Test
    void summarizeExecutionResultsShouldCountTestFailures() {
        TestMethodExecutionResult passedMethod = new TestMethodExecutionResult(
                "AccountServiceImplTest", "shouldActivateAccount", "PASSED", null, null, null);
        TestMethodExecutionResult failedMethod = new TestMethodExecutionResult(
                "AccountServiceImplTest", "shouldRejectInvalidAccount", "FAILED",
                "Expected exception", "AssertionFailedError", "Failure stack trace");

        GeneratedTestExecutionResult firstResult = new GeneratedTestExecutionResult(this.workspace.toString(), true, true,
                false, 0, Duration.ofSeconds(2), List.of(), List.of(), List.of(passedMethod));
        GeneratedTestExecutionResult secondResult = new GeneratedTestExecutionResult(this.workspace.toString(), true, false,
                false, 1, Duration.ofSeconds(2), List.of(), List.of("Test execution failed"), List.of(failedMethod));

        TestExecutionSummary summary = this.testWorkflowService.summarizeExecutionResults(List.of(firstResult, secondResult));

        Assertions.assertEquals(1, summary.passedTestClasses());
        Assertions.assertEquals(1, summary.failedTestClasses());
        Assertions.assertEquals(2, summary.totalTestMethods());
        Assertions.assertEquals(1, summary.passedTestMethods());
        Assertions.assertEquals(1, summary.failedTestMethods());
        Assertions.assertEquals(0, summary.skippedTestMethods());
        Assertions.assertFalse(summary.executionSuccessful());
    }

    @Test
    void summarizeExecutionResultsShouldCountCompilationFailures() {
        GeneratedTestExecutionResult compilationFailure = new GeneratedTestExecutionResult(this.workspace.toString(), false, false,
                false, 1, Duration.ofSeconds(3), List.of(), List.of("Compilation failed"), List.of());

        TestExecutionSummary summary = this.testWorkflowService.summarizeExecutionResults(
                List.of(this.createExecutionResult(true), compilationFailure));

        Assertions.assertEquals(1, summary.passedTestClasses());
        Assertions.assertEquals(0, summary.failedTestClasses());
        Assertions.assertEquals(1, summary.compilationFailures());
        Assertions.assertEquals(0, summary.totalTestMethods());
        Assertions.assertFalse(summary.executionSuccessful());
    }

    @Test
    void summarizeExecutionResultsShouldCountTimeouts() {
        GeneratedTestExecutionResult timedOutResult = new GeneratedTestExecutionResult(this.workspace.toString(), true, false,
                true, -1, Duration.ofSeconds(10), List.of(), List.of("Execution timed out"), List.of());

        TestExecutionSummary summary = this.testWorkflowService.summarizeExecutionResults(
                List.of(this.createExecutionResult(true), timedOutResult));

        Assertions.assertEquals(1, summary.passedTestClasses());
        Assertions.assertEquals(1, summary.failedTestClasses());
        Assertions.assertEquals(1, summary.timedOutTestClasses());
        Assertions.assertEquals(0, summary.totalTestMethods());
        Assertions.assertFalse(summary.executionSuccessful());
    }

    @Test
    void summarizeExecutionResultsShouldCountSkippedTestMethods() {
        TestMethodExecutionResult skippedMethod = new TestMethodExecutionResult(
                "AccountServiceImplTest", "shouldSkipWhenAccountIsInactive", "SKIPPED",
                null, null, null);

        GeneratedTestExecutionResult result = new GeneratedTestExecutionResult(this.workspace.toString(), true, true,
                false, 0, Duration.ofSeconds(2), List.of(), List.of(), List.of(skippedMethod));

        TestExecutionSummary summary = this.testWorkflowService.summarizeExecutionResults(List.of(result));

        Assertions.assertEquals(1, summary.totalTestMethods());
        Assertions.assertEquals(0, summary.passedTestMethods());
        Assertions.assertEquals(0, summary.failedTestMethods());
        Assertions.assertEquals(1, summary.skippedTestMethods());
    }

    @Test
    void summarizeExecutionResultsShouldReturnSuccessfulEmptySummary() {
        TestExecutionSummary summary = this.testWorkflowService.summarizeExecutionResults(List.of());

        Assertions.assertEquals(0, summary.totalTestClasses());
        Assertions.assertEquals(0, summary.passedTestClasses());
        Assertions.assertEquals(0, summary.failedTestClasses());
        Assertions.assertEquals(Duration.ZERO, summary.totalDuration());
        Assertions.assertTrue(summary.executionSuccessful());
    }

    @Test
    void summarizeExecutionResultsShouldRejectNullResults() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testWorkflowService.summarizeExecutionResults(null));
    }

    @Test
    void summarizeExecutionResultsShouldRejectNullEntries() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testWorkflowService.summarizeExecutionResults(
                Arrays.asList(this.createExecutionResult(true), null)));
    }

    @Test
    void executeTestsShouldIncludeIndividualTestResultsAndExecutionSummary() throws IOException, InterruptedException {
        TestWorkflowResult workflowResult = new TestWorkflowResult(this.requirementAnalysis,
                new TestCaseDesign(List.of(this.firstTestCase, this.secondTestCase), List.of()),
                List.of(this.firstGeneratedTestClass, this.secondGeneratedTestClass),
                List.of(this.workspace.resolve("AccountServiceImplTest.java").toString(),
                        this.workspace.resolve("AccountServiceImplTest2.java").toString()));

        TestMethodExecutionResult passedMethod = new TestMethodExecutionResult(
                "AccountServiceImplTest", "shouldActivateAccount", "PASSED", null, null, null);

        TestMethodExecutionResult failedMethod = new TestMethodExecutionResult(
                "AccountServiceImplTest2", "shouldDeactivateAccount", "FAILED",
                "Expected account to be inactive", "AssertionFailedError", "Failure stack trace");

        GeneratedTestExecutionResult firstExecutionResult = new GeneratedTestExecutionResult(
                this.workspace.toString(), true, true, false, 0, Duration.ofSeconds(2),
                List.of("Gradle execution output"), List.of(), List.of(passedMethod));

        GeneratedTestExecutionResult secondExecutionResult = new GeneratedTestExecutionResult(
                this.workspace.toString(), true, false, false, 1, Duration.ofSeconds(3),
                List.of("Gradle execution output"), List.of("Test execution failed"), List.of(failedMethod));

        Mockito.when(this.generatedTestExecutionService.execute(this.firstGeneratedTestClass,
                workflowResult.generatedTestFilePaths().getFirst())).thenReturn(firstExecutionResult);
        Mockito.when(this.generatedTestExecutionService.execute(this.secondGeneratedTestClass,
                workflowResult.generatedTestFilePaths().get(1))).thenReturn(secondExecutionResult);

        TestWorkflowExecutionResult result = this.testWorkflowService.executeTests(workflowResult);

        Assertions.assertEquals(List.of(firstExecutionResult, secondExecutionResult), result.executionResults());

        Assertions.assertEquals(2, result.executionSummary().totalTestClasses());
        Assertions.assertEquals(1, result.executionSummary().passedTestClasses());
        Assertions.assertEquals(1, result.executionSummary().failedTestClasses());
        Assertions.assertEquals(0, result.executionSummary().compilationFailures());
        Assertions.assertEquals(0, result.executionSummary().timedOutTestClasses());
        Assertions.assertEquals(Duration.ofSeconds(5), result.executionSummary().totalDuration());
        Assertions.assertFalse(result.executionSummary().executionSuccessful());

        Assertions.assertEquals(List.of(passedMethod), result.executionResults().get(0).testResults());
        Assertions.assertEquals(List.of(failedMethod), result.executionResults().get(1).testResults());
    }

    @Test
    void summarizeExecutionResultsShouldRejectNullTestResults() {
        GeneratedTestExecutionResult result = new GeneratedTestExecutionResult(this.workspace.toString(), true, true,
                false, 0, Duration.ofSeconds(2), List.of(), List.of(), null);

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testWorkflowService.summarizeExecutionResults(List.of(result)));
    }

    @Test
    void summarizeExecutionResultsShouldRejectNullTestMethodEntries() {
        GeneratedTestExecutionResult result = new GeneratedTestExecutionResult(this.workspace.toString(), true, true,
                false, 0, Duration.ofSeconds(2), List.of(), List.of(), Collections.singletonList((TestMethodExecutionResult) null));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testWorkflowService.summarizeExecutionResults(List.of(result)));
    }

    @Test
    void summarizeExecutionResultsShouldRejectNullTestMethodStatus() {
        TestMethodExecutionResult testResult = new TestMethodExecutionResult("AccountServiceImplTest", "shouldActivateAccount",
                null, null, null, null);

        GeneratedTestExecutionResult result = new GeneratedTestExecutionResult(this.workspace.toString(), true, true,
                false, 0, Duration.ofSeconds(2), List.of(), List.of(), List.of(testResult));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testWorkflowService.summarizeExecutionResults(List.of(result)));
    }

    @Test
    void summarizeExecutionResultsShouldRejectUnsupportedTestMethodStatus() {
        TestMethodExecutionResult testResult = new TestMethodExecutionResult("AccountServiceImplTest", "shouldActivateAccount", "UNKNOWN",
                null, null, null);

        GeneratedTestExecutionResult result = new GeneratedTestExecutionResult(this.workspace.toString(), true, true,
                false, 0, Duration.ofSeconds(2), List.of(), List.of(), List.of(testResult));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.testWorkflowService.summarizeExecutionResults(List.of(result)));
    }

    @Test
    void executeAndGenerateReportShouldCompleteWorkflowAndGenerateReport() throws IOException, InterruptedException {
        TestCaseDesign testCaseDesign = new TestCaseDesign(List.of(this.firstTestCase), List.of("Uncovered area"));
        GeneratedTestExecutionResult executionResult = this.createExecutionResult(true);
        TestWorkflowExecutionResult workflowExecutionResult = new TestWorkflowExecutionResult(
                this.createWorkflowResult(), List.of(executionResult),
                this.testWorkflowService.summarizeExecutionResults(List.of(executionResult)));

        TestExecutionReport expectedReport = new TestExecutionReport(this.requirementAnalysis,
                workflowExecutionResult.executionSummary(), List.of(), List.of("Uncovered area"));

        this.stubDesignTests(testCaseDesign);

        Mockito.when(this.generatedTestExecutionService.execute(this.firstGeneratedTestClass,
                this.workspace.resolve("AccountServiceImplTest.java").toString())).thenReturn(executionResult);

        Mockito.when(this.testExecutionReportService.createReport(ArgumentMatchers.any(TestWorkflowExecutionResult.class)))
                .thenReturn(expectedReport);

        TestExecutionReport report = this.testWorkflowService.executeAndGenerateReport(this.requirementRequest);

        Assertions.assertSame(expectedReport, report);

        Mockito.verify(this.projectInspectionService).analyzeProjectResult();
        Mockito.verify(this.requirementAnalyzer).analyze(this.requirementRequest, this.projectAnalysisResult);
        Mockito.verify(this.testCaseDesignService).design(ArgumentMatchers.any(TestCaseDesignRequest.class));
        Mockito.verify(this.testGenerationService).generate(ArgumentMatchers.any(TestGenerationRequest.class),
                ArgumentMatchers.eq(this.projectAnalysisResult.sourceIndex()));
        Mockito.verify(this.generatedTestFileService).write(this.firstTestCase, this.firstGeneratedTestClass,
                this.analyzedProjectSourceFiles);
        Mockito.verify(this.generatedTestExecutionService).execute(this.firstGeneratedTestClass,
                this.workspace.resolve("AccountServiceImplTest.java").toString());
        Mockito.verify(this.testExecutionReportService).createReport(ArgumentMatchers.any(TestWorkflowExecutionResult.class));
    }

    @Test
    void executeAndGenerateReportShouldPropagateDesignFailure() throws IOException {
        Mockito.when(this.projectInspectionService.analyzeProjectResult())
                .thenThrow(new IllegalStateException("Project analysis failed"));

        Assertions.assertThrows(IllegalStateException.class,
                () -> this.testWorkflowService.executeAndGenerateReport(this.requirementRequest));

        Mockito.verifyNoInteractions(this.generatedTestExecutionService, this.testExecutionReportService);
    }

    @Test
    void executeAndGenerateReportShouldPropagateExecutionFailure() throws IOException, InterruptedException {
        this.stubDesignTests(new TestCaseDesign(List.of(this.firstTestCase), List.of()));

        Mockito.when(this.generatedTestExecutionService.execute(this.firstGeneratedTestClass,
                        this.workspace.resolve("AccountServiceImplTest.java").toString()))
                .thenThrow(new IOException("Test execution failed"));

        Assertions.assertThrows(IOException.class,
                () -> this.testWorkflowService.executeAndGenerateReport(this.requirementRequest));

        Mockito.verify(this.generatedTestExecutionService).execute(this.firstGeneratedTestClass,
                this.workspace.resolve("AccountServiceImplTest.java").toString());
        Mockito.verifyNoInteractions(this.testExecutionReportService);
    }

    @Test
    void executeAndGenerateReportShouldPropagateReportGenerationFailure() throws IOException, InterruptedException {
        this.stubDesignTests(new TestCaseDesign(List.of(this.firstTestCase), List.of()));

        GeneratedTestExecutionResult executionResult = this.createExecutionResult(true);

        Mockito.when(this.generatedTestExecutionService.execute(this.firstGeneratedTestClass,
                this.workspace.resolve("AccountServiceImplTest.java").toString())).thenReturn(executionResult);

        Mockito.when(this.testExecutionReportService.createReport(ArgumentMatchers.any(TestWorkflowExecutionResult.class)))
                .thenThrow(new IllegalArgumentException("Invalid report data"));

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.testWorkflowService.executeAndGenerateReport(this.requirementRequest));

        Mockito.verify(this.testExecutionReportService).createReport(ArgumentMatchers.any(TestWorkflowExecutionResult.class));
    }

    private void stubDesignTests(TestCaseDesign testCaseDesign) throws IOException {
        Mockito.when(this.projectInspectionService.analyzeProjectResult()).thenReturn(this.projectAnalysisResult);
        Mockito.when(this.requirementAnalyzer.analyze(this.requirementRequest, this.projectAnalysisResult))
                .thenReturn(this.requirementAnalysis);
        Mockito.when(this.testCaseDesignService.design(ArgumentMatchers.any(TestCaseDesignRequest.class)))
                .thenReturn(testCaseDesign);

        if (!testCaseDesign.testCases().isEmpty()) {
            Mockito.when(this.testGenerationService.generate(ArgumentMatchers.any(TestGenerationRequest.class),
                    ArgumentMatchers.eq(this.projectAnalysisResult.sourceIndex()))).thenReturn(this.firstGeneratedTestClass);

            Mockito.when(this.generatedTestFileService.write(this.firstTestCase, this.firstGeneratedTestClass,
                    this.analyzedProjectSourceFiles)).thenReturn(this.workspace.resolve("AccountServiceImplTest.java"));
        }
    }

    private TestWorkflowResult createWorkflowResult() {
        return new TestWorkflowResult(this.requirementAnalysis,
                new TestCaseDesign(List.of(this.firstTestCase), List.of()),
                List.of(this.firstGeneratedTestClass),
                List.of(this.workspace.resolve("AccountServiceImplTest.java").toString()));
    }

    private TestExecutionSummary createExecutionSummary() {
        return this.testWorkflowService.summarizeExecutionResults(List.of(this.createExecutionResult(true)));
    }

    private GeneratedTestExecutionResult createExecutionResult(boolean successful) {
        return new GeneratedTestExecutionResult(this.workspace.toString(), true, successful, false,
                successful ? 0 : 1, Duration.ofSeconds(2), List.of("Gradle execution output"), successful ? List.of() : List.of("Test execution failed"),
                List.of());
    }

    private ExecutableTestCase createTestCase(String id, String methodName) {
        return new ExecutableTestCase(id, "should" + methodName, "io.github.hossensyedriadh.cbs.account.AccountServiceImpl",
                methodName + "(Long)", "UNIT", "Test " + methodName, "HIGH",
                List.of(), List.of(), List.of(), "Expected result", List.of());
    }

    private GeneratedTestClass createGeneratedTestClass(String testCaseId, String className) {
        return new GeneratedTestClass(testCaseId, "io.github.hossensyedriadh.cbs.account.AccountServiceImpl",
                "io.github.hossensyedriadh.cbs.account", className,
                "class " + className + " {}", List.of(), List.of());
    }
}
