package io.github.hossensyedriadh.ai_testing_agent.controller;

import io.github.hossensyedriadh.ai_testing_agent.dto.ProjectInspectionRequest;
import io.github.hossensyedriadh.ai_testing_agent.service.ProjectInspectionService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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
}
