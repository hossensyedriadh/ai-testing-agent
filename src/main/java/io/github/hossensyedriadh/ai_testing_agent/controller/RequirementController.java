package io.github.hossensyedriadh.ai_testing_agent.controller;

import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementAnalysis;
import io.github.hossensyedriadh.ai_testing_agent.dto.RequirementRequest;
import io.github.hossensyedriadh.ai_testing_agent.service.RequirementAnalyzer;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(value = "/v1/requirements", produces = {MediaType.APPLICATION_JSON_VALUE})
public class RequirementController {
    private final RequirementAnalyzer requirementAnalyzer;

    @Autowired
    public RequirementController(RequirementAnalyzer requirementAnalyzer) {
        this.requirementAnalyzer = requirementAnalyzer;
    }

    @PostMapping(value = "/analysis", consumes = {MediaType.APPLICATION_JSON_VALUE})
    public ResponseEntity<RequirementAnalysis> analyze(@RequestBody RequirementRequest requirementRequest) {
        RequirementAnalysis analysis = this.requirementAnalyzer.analyze(requirementRequest);

        return ResponseEntity.ok(analysis);
    }
}
