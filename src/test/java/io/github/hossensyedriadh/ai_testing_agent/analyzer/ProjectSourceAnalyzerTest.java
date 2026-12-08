package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import io.github.hossensyedriadh.ai_testing_agent.model.AnalyzedProjectSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.ProjectAnalysisResult;
import io.github.hossensyedriadh.ai_testing_agent.service.ProjectSourceAnalyzer;
import io.github.hossensyedriadh.ai_testing_agent.tool.ProjectInspectionTools;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;

class ProjectSourceAnalyzerTest {
    private ProjectInspectionTools projectInspectionTools;
    private SourceCodeAnalyzer sourceCodeAnalyzer;
    private DependencyAnalyzer dependencyAnalyzer;

    private ProjectSourceAnalyzer projectSourceAnalyzer;

    @BeforeEach
    void setUp() {
        this.projectInspectionTools = Mockito.mock(ProjectInspectionTools.class);
        this.sourceCodeAnalyzer = Mockito.mock(SourceCodeAnalyzer.class);
        this.dependencyAnalyzer = Mockito.mock(DependencyAnalyzer.class);

        this.projectSourceAnalyzer = new ProjectSourceAnalyzer(this.projectInspectionTools, this.sourceCodeAnalyzer, this.dependencyAnalyzer);
    }

    @Test
    void shouldInstantiateProjectSourceAnalyzer() {
        Assertions.assertNotNull(this.projectSourceAnalyzer);
    }

    @Test
    void shouldAnalyzeRelevantSourceFileAndCollectDependencies() {
        String filePath = "api/AccountService.java";
        String sourceCode = """
                package com.example;
                
                public class AccountService {
                }
                """;

        AnalyzedType accountService = this.createAnalyzedType("AccountService");

        AnalyzedSourceFile analyzedSourceFile = new AnalyzedSourceFile(filePath, "com.example", List.of(accountService));

        AnalyzedDependency dependency = new AnalyzedDependency("accountRepository", "AccountRepository",
                "com.example.AccountRepository", "CONSTRUCTOR", null);

        Mockito.when(this.projectInspectionTools.listJavaSourceFiles()).thenReturn(List.of(filePath));

        Mockito.when(this.projectInspectionTools.inspectJavaSourceFile(filePath)).thenReturn(sourceCode);

        Mockito.when(this.sourceCodeAnalyzer.analyze(ArgumentMatchers.eq(filePath), ArgumentMatchers.eq(sourceCode),
                ArgumentMatchers.any(SourceIndex.class))).thenReturn(analyzedSourceFile);

        Mockito.when(this.dependencyAnalyzer.analyze(accountService)).thenReturn(List.of(dependency));

        ProjectAnalysisResult result = this.projectSourceAnalyzer.analyze(Map.of("account", List.of(filePath)));

        Assertions.assertEquals(1, result.analyzedModules().size());
        Assertions.assertTrue(result.analyzedModules().containsKey("account"));

        List<AnalyzedProjectSourceFile> analyzedFiles = result.analyzedModules().get("account");

        Assertions.assertEquals(1, analyzedFiles.size());

        AnalyzedProjectSourceFile analyzedProjectSourceFile = analyzedFiles.getFirst();

        Assertions.assertEquals(filePath, analyzedProjectSourceFile.inspectedSourceFile().filePath());

        Assertions.assertEquals(analyzedSourceFile, analyzedProjectSourceFile.analyzedSourceFile());

        Assertions.assertEquals(1, analyzedProjectSourceFile.typeDependencies().size());

        AnalyzedTypeDependencies typeDependencies = analyzedProjectSourceFile.typeDependencies().getFirst();

        Assertions.assertEquals("AccountService", typeDependencies.className());
        Assertions.assertEquals(List.of(dependency), typeDependencies.dependencies());

        Mockito.verify(this.dependencyAnalyzer).analyze(accountService);
        Mockito.verify(this.sourceCodeAnalyzer).analyze(ArgumentMatchers.eq(filePath), ArgumentMatchers.eq(sourceCode), ArgumentMatchers.any(SourceIndex.class));
    }

    @Test
    void shouldAnalyzeDependenciesForMultipleTypesInSourceFile() {
        String filePath = "api/AccountService.java";
        String sourceCode = """
                package com.example;
                
                public class AccountService {
                }
                
                class AccountMapper {
                }
                """;

        AnalyzedType accountService = this.createAnalyzedType("AccountService");
        AnalyzedType accountMapper = this.createAnalyzedType("AccountMapper");

        AnalyzedSourceFile analyzedSourceFile = new AnalyzedSourceFile(filePath, "com.example", List.of(accountService, accountMapper));

        AnalyzedDependency serviceDependency = new AnalyzedDependency("accountRepository", "AccountRepository",
                "com.example.AccountRepository", "CONSTRUCTOR", null);

        AnalyzedDependency mapperDependency = new AnalyzedDependency("customerMapper", "CustomerMapper",
                "com.example.CustomerMapper", "FIELD", null);

        Mockito.when(this.projectInspectionTools.listJavaSourceFiles()).thenReturn(List.of(filePath));

        Mockito.when(this.projectInspectionTools.inspectJavaSourceFile(filePath)).thenReturn(sourceCode);

        Mockito.when(this.sourceCodeAnalyzer.analyze(ArgumentMatchers.eq(filePath), ArgumentMatchers.eq(sourceCode), ArgumentMatchers.any(SourceIndex.class)
        )).thenReturn(analyzedSourceFile);

        Mockito.when(this.dependencyAnalyzer.analyze(accountService)).thenReturn(List.of(serviceDependency));

        Mockito.when(this.dependencyAnalyzer.analyze(accountMapper)).thenReturn(List.of(mapperDependency));

        ProjectAnalysisResult result = this.projectSourceAnalyzer.analyze(Map.of("account", List.of(filePath)));

        AnalyzedProjectSourceFile analyzedFile = result.analyzedModules().get("account").getFirst();

        Assertions.assertEquals(2, analyzedFile.typeDependencies().size());

        Assertions.assertEquals("AccountService", analyzedFile.typeDependencies().get(0).className());

        Assertions.assertEquals(List.of(serviceDependency), analyzedFile.typeDependencies().get(0).dependencies());

        Assertions.assertEquals("AccountMapper", analyzedFile.typeDependencies().get(1).className());

        Assertions.assertEquals(List.of(mapperDependency), analyzedFile.typeDependencies().get(1).dependencies());

        Mockito.verify(this.dependencyAnalyzer).analyze(accountService);
        Mockito.verify(this.dependencyAnalyzer).analyze(accountMapper);
    }

    @Test
    void shouldSkipIrrelevantSourceFiles() {
        String filePath = "domain/Account.java";
        String sourceCode = """
                package com.example;
                
                public class Account {
                }
                """;

        Mockito.when(this.projectInspectionTools.listJavaSourceFiles()).thenReturn(List.of(filePath));

        Mockito.when(this.projectInspectionTools.inspectJavaSourceFile(filePath)).thenReturn(sourceCode);

        ProjectAnalysisResult result = this.projectSourceAnalyzer.analyze(Map.of("account", List.of(filePath)));

        Assertions.assertTrue(result.analyzedModules().containsKey("account"));
        Assertions.assertTrue(result.analyzedModules().get("account").isEmpty());

        Mockito.verify(this.sourceCodeAnalyzer, Mockito.never()).analyze(ArgumentMatchers.anyString(), ArgumentMatchers.anyString(), ArgumentMatchers.any(SourceIndex.class));

        Mockito.verifyNoInteractions(this.dependencyAnalyzer);
    }

    @Test
    void shouldSkipFileWhenSourceInspectionFails() {
        String filePath = "api/AccountService.java";

        Mockito.when(this.projectInspectionTools.listJavaSourceFiles()).thenReturn(List.of(filePath));

        Mockito.when(this.projectInspectionTools.inspectJavaSourceFile(filePath)).thenReturn("Error: Unable to inspect source file");

        ProjectAnalysisResult result = this.projectSourceAnalyzer.analyze(
                Map.of("account", List.of(filePath))
        );

        Assertions.assertTrue(result.analyzedModules().containsKey("account"));
        Assertions.assertTrue(result.analyzedModules().get("account").isEmpty());

        Mockito.verifyNoInteractions(this.sourceCodeAnalyzer);
        Mockito.verifyNoInteractions(this.dependencyAnalyzer);
    }

    @Test
    void shouldSkipFileWhenSourceAnalysisFails() {
        String filePath = "api/AccountService.java";
        String sourceCode = """
                package com.example;
                
                public class AccountService {
                }
                """;

        Mockito.when(this.projectInspectionTools.listJavaSourceFiles()).thenReturn(List.of(filePath));

        Mockito.when(this.projectInspectionTools.inspectJavaSourceFile(filePath)).thenReturn(sourceCode);

        Mockito.when(this.sourceCodeAnalyzer.analyze(ArgumentMatchers.eq(filePath),
                        ArgumentMatchers.eq(sourceCode), ArgumentMatchers.any(SourceIndex.class)))
                .thenThrow(new RuntimeException("Source analysis failed"));

        ProjectAnalysisResult result = this.projectSourceAnalyzer.analyze(Map.of("account", List.of(filePath)));

        Assertions.assertTrue(result.analyzedModules().containsKey("account"));
        Assertions.assertTrue(result.analyzedModules().get("account").isEmpty());

        Mockito.verify(this.sourceCodeAnalyzer).analyze(ArgumentMatchers.eq(filePath), ArgumentMatchers.eq(sourceCode), ArgumentMatchers.any(SourceIndex.class));

        Mockito.verifyNoInteractions(this.dependencyAnalyzer);
    }

    private AnalyzedType createAnalyzedType(String name) {
        return new AnalyzedType(name, "CLASS", List.of("public"), null, List.of(), List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), null, null);
    }
}
