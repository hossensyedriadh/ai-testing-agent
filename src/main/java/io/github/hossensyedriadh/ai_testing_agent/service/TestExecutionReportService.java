package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.model.*;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class TestExecutionReportService {
    public TestExecutionReport createReport(TestWorkflowExecutionResult workflowExecutionResult) {
        if (workflowExecutionResult == null || workflowExecutionResult.workflowResult() == null || workflowExecutionResult.executionResults() == null
                || workflowExecutionResult.executionSummary() == null) {
            throw new IllegalArgumentException("Workflow execution result and its required components are required");
        }

        TestWorkflowResult workflowResult = workflowExecutionResult.workflowResult();
        TestCaseDesign testCaseDesign = workflowResult.testCaseDesign();

        if (workflowResult.requirementAnalysis() == null || testCaseDesign == null || testCaseDesign.testCases() == null || testCaseDesign.uncoveredAreas() == null
                || workflowResult.generatedTestClasses() == null || workflowResult.generatedTestFilePaths() == null) {
            throw new IllegalArgumentException("Workflow result contains incomplete report data");
        }

        List<ExecutableTestCase> testCases = testCaseDesign.testCases();
        List<GeneratedTestClass> generatedTestClasses = workflowResult.generatedTestClasses();
        List<String> generatedTestFilePaths = workflowResult.generatedTestFilePaths();
        List<GeneratedTestExecutionResult> executionResults = workflowExecutionResult.executionResults();

        if (testCases.size() != generatedTestClasses.size() || generatedTestClasses.size() != generatedTestFilePaths.size()
                || generatedTestClasses.size() != executionResults.size()) {
            throw new IllegalArgumentException("Workflow execution result contains inconsistent test entry counts");
        }

        List<TestCaseExecutionReport> testCaseReports = new ArrayList<>();

        for (int i = 0; i < testCases.size(); i++) {
            ExecutableTestCase testCase = testCases.get(i);
            GeneratedTestClass generatedTestClass = generatedTestClasses.get(i);
            GeneratedTestExecutionResult executionResult = executionResults.get(i);

            if (testCase == null || generatedTestClass == null || executionResult == null || generatedTestFilePaths.get(i) == null
                    || !testCase.id().equals(generatedTestClass.testCaseId())) {
                throw new IllegalArgumentException("Workflow execution result contains an invalid test entry at index " + i);
            }

            testCaseReports.add(new TestCaseExecutionReport(testCase.id(), testCase.testMethodName(),
                    testCase.targetClassName(), testCase.targetMethodSignature(), testCase.testType(),
                    testCase.description(), testCase.priority(), testCase.acceptanceCriteriaReferences(),
                    generatedTestClass.className(), generatedTestFilePaths.get(i),
                    this.resolveStatus(executionResult), executionResult.compilationSuccessful(),
                    executionResult.timedOut(), executionResult.exitCode(), executionResult.duration(),
                    executionResult.testResults(), executionResult.errors()));
        }

        return new TestExecutionReport(workflowResult.requirementAnalysis(), workflowExecutionResult.executionSummary(), List.copyOf(testCaseReports), List.copyOf(testCaseDesign.uncoveredAreas()));
    }

    private String resolveStatus(GeneratedTestExecutionResult executionResult) {
        if (executionResult.timedOut()) {
            return "TIMED_OUT";
        }

        if (!executionResult.compilationSuccessful()) {
            return "COMPILATION_FAILED";
        }

        return executionResult.executionSuccessful() ? "PASSED" : "FAILED";
    }
}