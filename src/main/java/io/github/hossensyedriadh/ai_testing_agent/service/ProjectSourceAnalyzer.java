
package io.github.hossensyedriadh.ai_testing_agent.service;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Modifier;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.nodeTypes.NodeWithName;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.*;
import io.github.hossensyedriadh.ai_testing_agent.model.AnalyzedProjectSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.InspectedSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.ProjectAnalysisResult;
import io.github.hossensyedriadh.ai_testing_agent.tool.ProjectInspectionTools;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.logging.Logger;

@Service
public class ProjectSourceAnalyzer {
    private static final Logger logger = Logger.getLogger(ProjectSourceAnalyzer.class.getName());

    private static final int MAX_FILES_PER_MODULE = 20;

    private final ProjectInspectionTools projectInspectionTools;
    private final SourceCodeAnalyzer sourceCodeAnalyzer;
    private final DependencyAnalyzer dependencyAnalyzer;

    @Autowired
    public ProjectSourceAnalyzer(ProjectInspectionTools projectInspectionTools, SourceCodeAnalyzer sourceCodeAnalyzer,
                                 DependencyAnalyzer dependencyAnalyzer) {
        this.projectInspectionTools = projectInspectionTools;
        this.sourceCodeAnalyzer = sourceCodeAnalyzer;
        this.dependencyAnalyzer = dependencyAnalyzer;
    }

    public ProjectAnalysisResult analyze(Map<String, List<String>> modules) {
        SourceIndex sourceIndex = this.buildSourceIndex();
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

                            AnalyzedSourceFile analyzedSourceFile = this.sourceCodeAnalyzer.analyze(filePath, sourceCode, sourceIndex);

                            List<AnalyzedTypeDependencies> typeDependencies = analyzedSourceFile.types().stream().map(type ->
                                    new AnalyzedTypeDependencies(type.name(), this.dependencyAnalyzer.analyze(type))).toList();

                            analyzedFiles.add(new AnalyzedProjectSourceFile(inspectedSourceFile, analyzedSourceFile, typeDependencies));
                        } catch (Exception exception) {
                            logger.warning("Unable to parse source file: " + filePath + ". Reason: " + exception.getMessage());
                        }
                    });

            analyzedModules.put(moduleName, analyzedFiles);
        });

        return new ProjectAnalysisResult(analyzedModules, sourceIndex);
    }

    public List<String> discoverSourceFiles() {
        return this.projectInspectionTools.listJavaSourceFiles();
    }

    private boolean isRelevantSourceFile(String filePath) {
        return filePath.startsWith("api/") || filePath.contains("/api/")
                || filePath.startsWith("internal/") || filePath.contains("/internal/");
    }

    private SourceIndex buildSourceIndex() {
        SourceIndex sourceIndex = new SourceIndex();

        List<String> sourceFiles = this.discoverSourceFiles();
        Map<String, CompilationUnit> compilationUnits = new HashMap<>();

        logger.info("Building source index from " + sourceFiles.size() + " Java files.");

        sourceFiles.forEach(filePath -> {
            try {
                String sourceCode = this.projectInspectionTools.inspectJavaSourceFile(filePath);

                if (sourceCode == null || sourceCode.startsWith("Error:")) {
                    logger.warning("Unable to inspect source file for indexing: " + filePath);
                    return;
                }

                CompilationUnit compilationUnit = StaticJavaParser.parse(sourceCode);
                compilationUnits.put(filePath, compilationUnit);

                String packageName = compilationUnit.getPackageDeclaration().map(NodeWithName::getNameAsString).orElse("");

                compilationUnit.findAll(TypeDeclaration.class).forEach(typeDeclaration -> {
                    String fullyQualifiedClassName = this.getFullyQualifiedClassName(typeDeclaration, packageName);

                    sourceIndex.addClass(fullyQualifiedClassName);
                });

                compilationUnit.findAll(FieldDeclaration.class).forEach(field -> {
                    boolean isStatic = field.getModifiers().stream()
                            .anyMatch(modifier -> modifier.getKeyword() == Modifier.Keyword.STATIC);

                    boolean isFinal = field.getModifiers().stream()
                            .anyMatch(modifier -> modifier.getKeyword() == Modifier.Keyword.FINAL);

                    boolean isString = field.getElementType().asString().equals("String");

                    if (!isStatic || !isFinal || !isString) {
                        return;
                    }

                    TypeDeclaration<?> typeDeclaration = field.findAncestor(TypeDeclaration.class).orElse(null);

                    if (typeDeclaration == null) {
                        return;
                    }

                    String fullyQualifiedClassName = this.getFullyQualifiedClassName(typeDeclaration, packageName);

                    field.getVariables().stream().filter(variable -> variable.getInitializer().isPresent())
                            .forEach(variable -> sourceIndex.addConstant(fullyQualifiedClassName, variable));
                });
            } catch (Exception exception) {
                logger.warning("Unable to index source file: " + filePath + ". Reason: " + exception.getMessage());
            }
        });

        compilationUnits.values().forEach(compilationUnit -> {
            String packageName = compilationUnit.getPackageDeclaration().map(NodeWithName::getNameAsString).orElse("");

            compilationUnit.findAll(ClassOrInterfaceDeclaration.class).forEach(classDeclaration -> {
                String fullyQualifiedClassName = this.getFullyQualifiedClassName(classDeclaration, packageName);

                if (classDeclaration.isInterface()) {
                    classDeclaration.getExtendedTypes().forEach(extendedType -> {
                        String interfaceName = extendedType.getNameAsString();

                        this.sourceCodeAnalyzer.resolveImportedClassName(interfaceName, compilationUnit, sourceIndex)
                                .ifPresent(fullyQualifiedInterfaceName -> sourceIndex.addInterface(fullyQualifiedClassName, fullyQualifiedInterfaceName));
                    });
                } else if (!classDeclaration.getExtendedTypes().isEmpty()) {
                    String superClassName = classDeclaration.getExtendedTypes().getFirst().orElseThrow().getNameAsString();

                    this.sourceCodeAnalyzer.resolveImportedClassName(superClassName, compilationUnit, sourceIndex)
                            .ifPresent(fullyQualifiedSuperClassName -> sourceIndex.addSuperClass(fullyQualifiedClassName, fullyQualifiedSuperClassName));
                }

                classDeclaration.getImplementedTypes().forEach(implementedType -> {
                    String interfaceName = implementedType.getNameAsString();

                    this.sourceCodeAnalyzer.resolveImportedClassName(interfaceName, compilationUnit, sourceIndex)
                            .ifPresent(fullyQualifiedInterfaceName -> sourceIndex.addInterface(fullyQualifiedClassName, fullyQualifiedInterfaceName));
                });
            });
        });

        logger.info("Source index built successfully.");

        return sourceIndex;
    }

    private String getFullyQualifiedClassName(TypeDeclaration<?> declaration, String packageName) {
        List<String> typeNames = new ArrayList<>();

        Node current = declaration;

        while (current instanceof TypeDeclaration<?> typeDeclaration) {
            typeNames.addFirst(typeDeclaration.getNameAsString());
            current = typeDeclaration.getParentNode().orElse(null);
        }

        String className = String.join(".", typeNames);

        return packageName.isBlank() ? className : packageName + "." + className;
    }
}
