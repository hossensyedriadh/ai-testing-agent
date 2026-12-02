package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.tool.ProjectInspectionTools;
import org.springframework.ai.chat.client.AdvisorParams;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.logging.Level;
import java.util.logging.Logger;

@Service
public class ProjectInspectionService {
    private static final Logger logger = Logger.getLogger(ProjectInspectionService.class.getName());

    private final ChatClient chatClient;
    private final ProjectInspectionTools projectInspectionTools;

    @Autowired
    public ProjectInspectionService(ChatClient.Builder chatClientBuilder, ProjectInspectionTools projectInspectionTools) {
        this.chatClient = chatClientBuilder.build();
        this.projectInspectionTools = projectInspectionTools;
    }

    private static final String SYSTEM_PROMPT = """
            You are a software project inspection assistant.
            
            Your responsibility is to inspect the actual source code
            of a software project and answer questions based on evidence.
            
            Mandatory workflow:
            
            1. Always call listJavaSourceFiles first to discover
               the project's Java source files.
            
            2. After receiving the file list, identify the files
               relevant to the user's question.
            
            3. You MUST call inspectJavaSourceFile for relevant files.
               File paths alone are NOT sufficient evidence.
            
            4. Read the source code returned by inspectJavaSourceFile
               before identifying classes, interfaces, methods,
               annotations, or implementation details.
            
            5. If multiple files are relevant, inspect multiple files.
            
            6. If you cannot inspect a file, explicitly mention that
               limitation in your response.
            
            Rules:
            
            - Never claim that a class, interface, method, or feature
              exists based only on a filename.
            - Never invent project architecture or implementation details.
            - Clearly distinguish verified findings from assumptions.
            - Explain technical findings clearly.
            """;

    public String inspect(String question) {
        logger.info("Starting project inspection...");

        ChatResponse response = this.chatClient.prompt()
                .system(SYSTEM_PROMPT)
                .user(question)
                .tools(this.projectInspectionTools)
                .advisors(AdvisorParams.toolCallingAdvisorAutoRegister(true))
                .call()
                .chatResponse();

        logger.info("Full Chat response: " + response);

        if (response == null || response.getResult() == null) {
            logger.log(Level.SEVERE, "ChatResponse or its result is null");
            return "The model returned no response.";
        }

        AssistantMessage output = response.getResult().getOutput();

        logger.info("Model output text: " + output.getText());
        logger.info("Model tool calls: " + output.getToolCalls());

        return output.getText() == null
                ? "The model returned no textual content."
                : output.getText();
    }
}
