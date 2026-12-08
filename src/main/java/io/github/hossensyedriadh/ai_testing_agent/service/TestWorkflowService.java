
package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementAnalysis;
import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementRequest;
import io.github.hossensyedriadh.ai_testing_agent.model.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
public class TestWorkflowService {
    private final ProjectInspectionService projectInspectionService;
    private final RequirementAnalyzer requirementAnalyzer;
    private final TestCaseDesignService testCaseDesignService;
    private final TestGenerationService testGenerationService;
    private final GeneratedTestFileService generatedTestFileService;
    private final GeneratedTestExecutionService generatedTestExecutionService;
    private final TestExecutionReportService testExecutionReportService;

    @Autowired
    public TestWorkflowService(ProjectInspectionService projectInspectionService, RequirementAnalyzer requirementAnalyzer,
                               TestCaseDesignService testCaseDesignService, TestGenerationService testGenerationService,
                               GeneratedTestFileService generatedTestFileService, GeneratedTestExecutionService generatedTestExecutionService,
                               TestExecutionReportService testExecutionReportService) {
        this.projectInspectionService = projectInspectionService;
        this.requirementAnalyzer = requirementAnalyzer;
        this.testCaseDesignService = testCaseDesignService;
        this.testGenerationService = testGenerationService;
        this.generatedTestFileService = generatedTestFileService;
        this.generatedTestExecutionService = generatedTestExecutionService;
        this.testExecutionReportService = testExecutionReportService;
    }

    public TestWorkflowResult designTests(RequirementRequest requirementRequest) throws IOException {
        ProjectAnalysisResult projectAnalysisResult = this.projectInspectionService.analyzeProjectResult();

        RequirementAnalysis requirementAnalysis = this.requirementAnalyzer.analyze(requirementRequest, projectAnalysisResult);

        List<AnalyzedProjectSourceFile> analyzedProjectSourceFiles = projectAnalysisResult.analyzedModules().values().stream().flatMap(List::stream).toList();

        TestCaseDesignRequest testCaseDesignRequest = new TestCaseDesignRequest(requirementRequest, requirementAnalysis, analyzedProjectSourceFiles);

        TestCaseDesign testCaseDesign = this.testCaseDesignService.design(testCaseDesignRequest);

        List<GeneratedTestClass> generatedTestClasses = testCaseDesign.testCases().stream()
                .map(testCase -> this.testGenerationService.generate(new TestGenerationRequest(testCase, analyzedProjectSourceFiles),
                        projectAnalysisResult.sourceIndex())).toList();

        List<String> generatedTestFilePaths = new ArrayList<>();

        try {
            for (int i = 0; i < testCaseDesign.testCases().size(); i++) {
                generatedTestFilePaths.add(this.generatedTestFileService.write(testCaseDesign.testCases().get(i), generatedTestClasses.get(i),
                        analyzedProjectSourceFiles).toString());
            }
        } catch (IOException | RuntimeException exception) {
            for (String generatedTestFilePath : generatedTestFilePaths) {
                try {
                    this.generatedTestFileService.deleteGeneratedTestFile(Path.of(generatedTestFilePath));
                } catch (IOException | RuntimeException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }
            }

            throw exception;
        }

        return new TestWorkflowResult(requirementAnalysis, testCaseDesign, generatedTestClasses, generatedTestFilePaths);
    }

    public TestWorkflowExecutionResult executeTests(TestWorkflowResult workflowResult) throws IOException, InterruptedException {
        this.validateWorkflowResult(workflowResult);

        List<GeneratedTestExecutionResult> executionResults = new ArrayList<>();

        for (int i = 0; i < workflowResult.generatedTestClasses().size(); i++) {
            executionResults.add(this.generatedTestExecutionService.execute(workflowResult.generatedTestClasses().get(i), workflowResult.generatedTestFilePaths().get(i)));
        }

        return new TestWorkflowExecutionResult(workflowResult, executionResults, this.summarizeExecutionResults(executionResults));
    }

    public TestExecutionReport executeAndGenerateReport(RequirementRequest requirementRequest) throws IOException, InterruptedException {
        TestWorkflowResult workflowResult = this.designTests(requirementRequest);
        TestWorkflowExecutionResult workflowExecutionResult = this.executeTests(workflowResult);

        return this.testExecutionReportService.createReport(workflowExecutionResult);
    }

    public TestExecutionSummary summarizeExecutionResults(List<GeneratedTestExecutionResult> executionResults) {
        if (executionResults == null || executionResults.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("Execution results must not be null or contain null entries");
        }

        int totalTestClasses = executionResults.size();
        int passedTestClasses = 0;
        int failedTestClasses = 0;
        int compilationFailures = 0;
        int timedOutTestClasses = 0;
        int totalTestMethods = 0;
        int passedTestMethods = 0;
        int failedTestMethods = 0;
        int skippedTestMethods = 0;
        Duration totalDuration = Duration.ZERO;

        for (GeneratedTestExecutionResult result : executionResults) {
            if (result.testResults() == null || result.testResults().stream().anyMatch(Objects::isNull)) {
                throw new IllegalArgumentException("Test method results must not be null or contain null entries");
            }

            totalDuration = totalDuration.plus(result.duration());

            if (result.timedOut()) {
                timedOutTestClasses++;
            }

            if (!result.compilationSuccessful()) {
                compilationFailures++;
            } else if (result.executionSuccessful()) {
                passedTestClasses++;
            } else {
                failedTestClasses++;
            }

            for (TestMethodExecutionResult testResult : result.testResults()) {
                totalTestMethods++;

                if (testResult.status() == null) {
                    throw new IllegalArgumentException("Test method status is required");
                }

                switch (testResult.status()) {
                    case "PASSED" -> passedTestMethods++;
                    case "FAILED" -> failedTestMethods++;
                    case "SKIPPED" -> skippedTestMethods++;
                    default -> throw new IllegalArgumentException("Unsupported test method status: " + testResult.status());
                }
            }
        }

        return new TestExecutionSummary(totalTestClasses, passedTestClasses, failedTestClasses, compilationFailures, timedOutTestClasses, totalTestMethods,
                passedTestMethods, failedTestMethods, skippedTestMethods, totalDuration, passedTestClasses == totalTestClasses);
    }

    private void validateWorkflowResult(TestWorkflowResult workflowResult) {
        if (workflowResult == null || workflowResult.testCaseDesign() == null
                || workflowResult.generatedTestClasses() == null || workflowResult.generatedTestFilePaths() == null) {
            throw new IllegalArgumentException("Workflow result and its required components are required");
        }

        List<ExecutableTestCase> testCases = workflowResult.testCaseDesign().testCases();
        List<GeneratedTestClass> generatedTestClasses = workflowResult.generatedTestClasses();
        List<String> generatedTestFilePaths = workflowResult.generatedTestFilePaths();

        if (testCases == null || testCases.size() != generatedTestClasses.size()
                || generatedTestClasses.size() != generatedTestFilePaths.size()) {
            throw new IllegalArgumentException("Workflow result contains inconsistent test case, generated class and file path counts");
        }

        for (int i = 0; i < testCases.size(); i++) {
            ExecutableTestCase testCase = testCases.get(i);
            GeneratedTestClass generatedTestClass = generatedTestClasses.get(i);
            String generatedTestFilePath = generatedTestFilePaths.get(i);

            if (testCase == null || generatedTestClass == null || generatedTestFilePath == null || generatedTestFilePath.isBlank()) {
                throw new IllegalArgumentException("Workflow result contains an incomplete generated test entry at index " + i);
            }

            if (!testCase.id().equals(generatedTestClass.testCaseId())
                    || !testCase.targetClassName().equals(generatedTestClass.targetClassName())) {
                throw new IllegalArgumentException("Generated test class does not match its test case at index " + i);
            }

            String expectedFileName = generatedTestClass.className() + ".java";

            if (!Path.of(generatedTestFilePath).getFileName().toString().equals(expectedFileName)) {
                throw new IllegalArgumentException("Generated test file path does not match its class name at index " + i);
            }
        }
    }
}