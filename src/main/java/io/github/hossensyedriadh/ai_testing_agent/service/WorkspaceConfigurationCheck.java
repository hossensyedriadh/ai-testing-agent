package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.configuration.ProjectWorkspaceProperties;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.util.logging.Logger;

@Component
public class WorkspaceConfigurationCheck implements ApplicationRunner {
    private static final Logger logger = Logger.getLogger(WorkspaceConfigurationCheck.class.getName());

    private final ProjectWorkspaceProperties workspaceProperties;

    @Autowired
    public WorkspaceConfigurationCheck(ProjectWorkspaceProperties workspaceProperties) {
        this.workspaceProperties = workspaceProperties;
    }

    @Override
    public void run(@NonNull ApplicationArguments args) {
        logger.info("Configured workspace: " + this.workspaceProperties.root());
    }
}
