package io.github.hossensyedriadh.ai_testing_agent;

import io.github.hossensyedriadh.ai_testing_agent.configuration.DockerExecutionProperties;
import io.github.hossensyedriadh.ai_testing_agent.configuration.ProjectWorkspaceProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({ProjectWorkspaceProperties.class, DockerExecutionProperties.class})
public class AiTestingAgentApplication {

	static void main(String[] args) {
		SpringApplication.run(AiTestingAgentApplication.class, args);
	}

}
