
package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.SourceCodeAnalyzer;
import io.github.hossensyedriadh.ai_testing_agent.model.AnalyzedProjectSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.InspectedSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.tool.ProjectInspectionTools;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.logging.Logger;

@Service
public class ProjectSourceAnalyzer {
    private static final Logger logger = Logger.getLogger(ProjectSourceAnalyzer.class.getName());

    private static final int MAX_FILES_PER_MODULE = 20;

    private final ProjectInspectionTools projectInspectionTools;
    private final SourceCodeAnalyzer sourceCodeAnalyzer;

    @Autowired
    public ProjectSourceAnalyzer(ProjectInspectionTools projectInspectionTools, SourceCodeAnalyzer sourceCodeAnalyzer) {
        this.projectInspectionTools = projectInspectionTools;
        this.sourceCodeAnalyzer = sourceCodeAnalyzer;
    }

    public Map<String, List<AnalyzedProjectSourceFile>> analyze(Map<String, List<String>> modules) {
        Map<String, List<AnalyzedProjectSourceFile>> analyzedModules = new TreeMap<>();

        modules.forEach((moduleName, filePaths) -> {
            logger.info("Analyzing module: " + moduleName);

            List<AnalyzedProjectSourceFile> analyzedFiles = new ArrayList<>();
            logger.info("Total Java files in module " + moduleName + ": " + filePaths.size());

            filePaths.stream().filter(this::isRelevantSourceFile).limit(MAX_FILES_PER_MODULE)
                    .forEach(filePath -> {
                        logger.info("Inspecting source file: " + filePath);

                        String sourceCode = this.projectInspectionTools.inspectJavaSourceFile(filePath);

                        if (sourceCode == null || sourceCode.startsWith("Error:")) {
                            logger.warning("Unable to inspect source file: " + filePath);
                            return;
                        }

                        try {
                            InspectedSourceFile inspectedSourceFile = new InspectedSourceFile(filePath, sourceCode);

                            String preview = sourceCode.substring(0, Math.min(sourceCode.length(), 200));

                            logger.info("Source preview for " + filePath + ": "
                                    + preview
                                    .replace("\\", "\\\\")
                                    .replace("\r", "\\r")
                                    .replace("\n", "\\n"));
                            
                            AnalyzedSourceFile analyzedSourceFile = this.sourceCodeAnalyzer.analyze(filePath, sourceCode);

                            analyzedFiles.add(new AnalyzedProjectSourceFile(inspectedSourceFile, analyzedSourceFile));
                        } catch (Exception exception) {
                            logger.warning("Unable to parse source file: " + filePath + ". Reason: " + exception.getMessage());
                        }
                    });

            analyzedModules.put(moduleName, analyzedFiles);
        });

        return analyzedModules;
    }

    public List<String> discoverSourceFiles() {
        return this.projectInspectionTools.listJavaSourceFiles();
    }

    private boolean isRelevantSourceFile(String filePath) {
        return filePath.startsWith("api/") || filePath.contains("/api/")
                || filePath.startsWith("internal/") || filePath.contains("/internal/");
    }
}
