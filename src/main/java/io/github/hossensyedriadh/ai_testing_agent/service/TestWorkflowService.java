package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementAnalysis;
import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementRequest;
import io.github.hossensyedriadh.ai_testing_agent.model.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TestWorkflowService {
    private final ProjectInspectionService projectInspectionService;
    private final RequirementAnalyzer requirementAnalyzer;
    private final TestCaseDesignService testCaseDesignService;
    private final TestGenerationService testGenerationService;

    @Autowired
    public TestWorkflowService(ProjectInspectionService projectInspectionService, RequirementAnalyzer requirementAnalyzer,
                               TestCaseDesignService testCaseDesignService, TestGenerationService testGenerationService) {
        this.projectInspectionService = projectInspectionService;
        this.requirementAnalyzer = requirementAnalyzer;
        this.testCaseDesignService = testCaseDesignService;
        this.testGenerationService = testGenerationService;
    }

    public TestWorkflowResult designTests(RequirementRequest requirementRequest) {
        ProjectAnalysisResult projectAnalysisResult = this.projectInspectionService.analyzeProjectResult();

        RequirementAnalysis requirementAnalysis = this.requirementAnalyzer.analyze(requirementRequest, projectAnalysisResult);

        List<AnalyzedProjectSourceFile> analyzedProjectSourceFiles = projectAnalysisResult.analyzedModules().values().stream().flatMap(List::stream).toList();

        TestCaseDesignRequest testCaseDesignRequest = new TestCaseDesignRequest(requirementRequest, requirementAnalysis, analyzedProjectSourceFiles);

        TestCaseDesign testCaseDesign = this.testCaseDesignService.design(testCaseDesignRequest);

        List<GeneratedTestClass> generatedTestClasses = testCaseDesign.testCases().stream()
                .map(testCase -> this.testGenerationService.generate(new TestGenerationRequest(testCase, analyzedProjectSourceFiles),
                        projectAnalysisResult.sourceIndex())).toList();

        return new TestWorkflowResult(requirementAnalysis, testCaseDesign, generatedTestClasses);
    }
}