package io.github.hossensyedriadh.ai_testing_agent;

import io.github.hossensyedriadh.ai_testing_agent.configuration.ProjectWorkspaceProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties(ProjectWorkspaceProperties.class)
public class AiTestingAgentApplication {

	public static void main(String[] args) {
		SpringApplication.run(AiTestingAgentApplication.class, args);
	}

}
