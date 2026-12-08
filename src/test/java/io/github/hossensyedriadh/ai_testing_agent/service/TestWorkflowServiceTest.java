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

    @InjectMocks
    private TestWorkflowService testWorkflowService;

    @TempDir
    Path workspace;

    private RequirementRequest requirementRequest;

    private ProjectAnalysisResult projectAnalysisResult;

    private RequirementAnalysis requirementAnalysis;

    private AnalyzedProjectSourceFile analyzedProjectSourceFile;

    private List<AnalyzedProjectSourceFile> analyzedProjectSourceFiles;

    private ExecutableTestCase firstTestCase;

    private ExecutableTestCase secondTestCase;

    private GeneratedTestClass firstGeneratedTestClass;

    private GeneratedTestClass secondGeneratedTestClass;

    @BeforeEach
    void setUp() {
        this.requirementRequest = new RequirementRequest(List.of(new AcceptanceCriterion("AC-001", "Account can be activated")),
                "Account activation and deactivation");

        this.analyzedProjectSourceFile = new AnalyzedProjectSourceFile(new InspectedSourceFile("cbs/src/main/java/AccountServiceImpl.java", ""),
                new io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedSourceFile(
                        "AccountServiceImpl.java", "io.github.hossensyedriadh.cbs.account",
                        List.of()),
                List.of());

        this.analyzedProjectSourceFiles = List.of(this.analyzedProjectSourceFile);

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
