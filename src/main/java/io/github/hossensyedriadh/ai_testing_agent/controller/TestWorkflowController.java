package io.github.hossensyedriadh.ai_testing_agent.controller;

import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementRequest;
import io.github.hossensyedriadh.ai_testing_agent.model.TestExecutionReport;
import io.github.hossensyedriadh.ai_testing_agent.service.TestWorkflowService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;

@RestController
@RequestMapping(value = "/v1/test-workflows", produces = {MediaType.APPLICATION_JSON_VALUE})
public class TestWorkflowController {
    private final TestWorkflowService testWorkflowService;

    @Autowired
    public TestWorkflowController(TestWorkflowService testWorkflowService) {
        this.testWorkflowService = testWorkflowService;
    }

    @PostMapping(consumes = {MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<TestExecutionReport> execute(@RequestBody @Valid RequirementRequest requirementRequest)
            throws IOException, InterruptedException {
        TestExecutionReport report = this.testWorkflowService.executeAndGenerateReport(requirementRequest);

        return ResponseEntity.ok(report);
    }
}