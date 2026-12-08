
package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.AnalyzedProjectSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.ProjectAnalysisResult;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

@Service
public class ProjectInspectionService {
    private static final Logger logger = Logger.getLogger(ProjectInspectionService.class.getName());

    private final ChatClient chatClient;
    private final ProjectSourceAnalyzer projectSourceAnalyzer;

    @Autowired
    public ProjectInspectionService(ChatClient.Builder chatClientBuilder, ProjectSourceAnalyzer projectSourceAnalyzer) {
        this.chatClient = chatClientBuilder.build();
        this.projectSourceAnalyzer = projectSourceAnalyzer;
    }

    private static final String SYSTEM_PROMPT = """
            You are a software project inspection assistant.
            
            Analyze the supplied Java source analysis and answer
            the user's questions based on evidence.
            
            Rules:
            
            - Use only the supplied source analysis as evidence.
            - Identify actual classes, interfaces, records, and enums
              from their declarations, not their filenames.
            - Explain responsibilities only when supported by the
              supplied information.
            - Never invent missing classes or functionality.
            - If the supplied information is insufficient to establish
              something, explicitly mention that limitation.
            - Distinguish verified findings from assumptions.
            """;

    private ProjectAnalysisResult analyzeProject() {
        Map<String, List<String>> modules = this.discoverProjectModules();

        logger.info("Discovered modules: " + modules.keySet());

        return this.projectSourceAnalyzer.analyze(modules);
    }

    public String inspect(String question) {
        logger.info("Starting project inspection...");

        ProjectAnalysisResult analyzedModules = this.analyzeProject();

        String sourceContext = analyzedModules.analyzedModules().entrySet().stream().map(entry -> {
            String files = entry.getValue().stream()
                    .map(file -> """
                            File: %s
                            
                            Structured analysis:
                            %s
                            
                            Original source:
                            %s
                            """.formatted(file.inspectedSourceFile().filePath(), file.analyzedSourceFile(),
                            file.inspectedSourceFile().sourceCode()
                    )).collect(Collectors.joining("\n"));

            return """
                    MODULE: %s
                    
                    %s
                    """.formatted(entry.getKey(), files);
        }).collect(Collectors.joining("\n\n"));

        if (sourceContext.isBlank()) {
            return "No relevant Java source files could be inspected.";
        }

        logger.info("Sending analyzed source context to the LLM.");

        ChatResponse response = this.chatClient.prompt().system(SYSTEM_PROMPT)
                .user("""
                        Question:
                        %s
                        
                        Inspected project source:
                        %s
                        """.formatted(question, sourceContext))
                .call()
                .chatResponse();

        if (response == null || response.getResult() == null) {
            logger.log(Level.SEVERE, "ChatResponse or its result is null");
            return "The model returned no response.";
        }

        AssistantMessage output = response.getResult().getOutput();

        return output.getText() == null ? "The model returned no textual content." : output.getText();
    }

    public Map<String, List<AnalyzedSourceFile>> analyzeProjectStructure() {
        ProjectAnalysisResult analyzedModules = this.analyzeProject();

        return analyzedModules.analyzedModules().entrySet().stream().collect(Collectors.toMap(
                Map.Entry::getKey, entry -> entry.getValue().stream()
                        .map(AnalyzedProjectSourceFile::analyzedSourceFile)
                        .toList(),
                (first, _) -> first,
                TreeMap::new
        ));
    }

    public ProjectAnalysisResult analyzeProjectResult() {
        return this.analyzeProject();
    }

    private Map<String, List<String>> discoverProjectModules() {
        List<String> sourceFiles = this.projectSourceAnalyzer.discoverSourceFiles();

        return sourceFiles.stream().filter(path -> path.endsWith(".java"))
                .collect(Collectors.groupingBy(this::extractModuleName, TreeMap::new, Collectors.toList()));
    }

    private String extractModuleName(String filePath) {
        String[] segments = filePath.split("/");

        return segments.length > 1 ? segments[0] : "root";
    }
}
