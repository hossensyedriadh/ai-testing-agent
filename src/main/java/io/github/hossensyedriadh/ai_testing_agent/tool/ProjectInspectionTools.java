package io.github.hossensyedriadh.ai_testing_agent.tool;

import io.github.hossensyedriadh.ai_testing_agent.configuration.ProjectWorkspaceProperties;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

@Component
public class ProjectInspectionTools {
    private static final Logger logger = Logger.getLogger(ProjectInspectionTools.class.getName());

    private static final int MAX_RESULTS = 500;
    private static final int MAX_DEPTH = 20;

    private static final Set<String> EXCLUDED_DIRECTORIES = Set.of(
            ".git", ".gradle", "build", "target", "logs", "gradle"
    );

    private final ProjectWorkspaceProperties workspaceProperties;

    @Autowired
    public ProjectInspectionTools(ProjectWorkspaceProperties workspaceProperties) {
        this.workspaceProperties = workspaceProperties;
    }

    @Tool(description = """
            Lists Java source files in the configured project workspace.
            Returns workspace-relative file paths.
            Use this too to understand the project's source structure""")
    public List<String> listJavaSourceFiles() {
        logger.info("Executing tool: listJavaSourceFiles");

        try {
            Path root = this.workspaceProperties.root().toRealPath();

            if (!Files.isDirectory(root)) {
                throw new IllegalStateException("Configured workspace is not a directory");
            }

            try (Stream<Path> paths = Files.walk(root, MAX_DEPTH)) {
                return paths.filter(path -> !path.equals(root))
                        .filter(path -> !containsExcludedDirectory(root, path))
                        .filter(path -> Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS))
                        .filter(path -> path.toString().endsWith(".java"))
                        .sorted().limit(MAX_RESULTS)
                        .map(root::relativize)
                        .map(path -> path.toString().replace('\\', '/'))
                        .toList();
            }
        } catch (IOException e) {
            throw new IllegalStateException("Unable to inspect the project workspace", e);
        }
    }

    @Tool(description = """
            Reads the source code of a Java file.
            
            IMPORTANT:
            You MUST use this tool to inspect Java source files.
            Do not infer class names, interfaces, methods, annotations,
            or implementation details from file paths.
            
            Use paths returned by listJavaSourceFiles.
            """)
    public String inspectJavaSourceFile(@ToolParam(description = "Workspace relative path of the Java source file") String filePath) {
        logger.info("Executing tool: inspectJavaSourceFile, file: " + filePath);

        try {
            Path workspaceRoot = this.workspaceProperties.root().toRealPath();
            Path requestedPath = workspaceRoot.resolve(filePath).normalize();

            if (!requestedPath.startsWith(workspaceRoot)) {
                return "Error: Access outside the project workspace is prohibited";
            }

            Path realPath = requestedPath.toRealPath();

            if (!realPath.startsWith(workspaceRoot)) {
                return "Error: Access outside the project workspace is prohibited";
            }

            if (!Files.isRegularFile(realPath)) {
                return "Error: The requested path is not a regular file";
            }

            if (!realPath.toString().endsWith(".java")) {
                return "Error: Only Java source files can be inspected";
            }

            long maxFileSize = 100 * 1024;

            if (Files.size(realPath) > maxFileSize) {
                return "Error: The requested Java file exceeds the 100KB size limit";
            }

            String sourceCode = Files.readString(realPath);

            return """
                    File: %s
                    
                    Source code:
                    %s
                    """.formatted(workspaceRoot.relativize(realPath), sourceCode);
        } catch (NoSuchFileException e) {
            return "Error: The requested Java file does not exist";
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Failed to inspect Java source file: " + filePath, e);
            return "Error: Unable to read the requested Java file";
        }
    }

    private boolean containsExcludedDirectory(Path root, Path path) {
        Path relativePath = root.relativize(path);

        for (Path segment : relativePath) {
            if (EXCLUDED_DIRECTORIES.contains(segment.toString())) {
                return true;
            }
        }

        return false;
    }
}
