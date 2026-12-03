package io.github.hossensyedriadh.ai_testing_agent.controller;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.dto.ProjectInspectionRequest;
import io.github.hossensyedriadh.ai_testing_agent.service.ProjectInspectionService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/v1/projects")
public class ProjectInspectionController {
    private final ProjectInspectionService projectInspectionService;

    @Autowired
    public ProjectInspectionController(ProjectInspectionService projectInspectionService) {
        this.projectInspectionService = projectInspectionService;
    }

    @PostMapping(value = "/inspection", consumes = {MediaType.APPLICATION_JSON_VALUE})
    public String inspectProject(@RequestBody @Valid ProjectInspectionRequest inspectionRequest) {
        return this.projectInspectionService.inspect(inspectionRequest.question());
    }

    @GetMapping("/analysis")
    public Map<String, List<AnalyzedSourceFile>> analyzeProjectStructure() {
        return this.projectInspectionService.analyzeProjectStructure();
    }
}
