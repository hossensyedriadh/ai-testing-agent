package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;

public class DependencyAnalyzerTest {
    private final DependencyAnalyzer dependencyAnalyzer = new DependencyAnalyzer();

    @Test
    void shouldAnalyzeConstructorDependencies() {
        AnalyzedParameter parameter = new AnalyzedParameter("accountRepository", "AccountRepository",
                "io.github.example.AccountRepository", List.of(), List.of());

        AnalyzedConstructor constructor = new AnalyzedConstructor(List.of("public"), List.of("@Autowired"),
                List.of(new AnalyzedAnnotation("Autowired", java.util.Map.of())), List.of(parameter), new SourceLocation(10, 5, 12, 5));

        AnalyzedType analyzedType = new AnalyzedType("AccountService", "CLASS", List.of("public"), null, List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(constructor), List.of(), null, null);

        List<AnalyzedDependency> dependencies = this.dependencyAnalyzer.analyze(analyzedType);

        Assertions.assertEquals(1, dependencies.size());
        Assertions.assertEquals("accountRepository", dependencies.getFirst().name());
        Assertions.assertEquals("AccountRepository", dependencies.getFirst().type());
        Assertions.assertEquals("io.github.example.AccountRepository", dependencies.getFirst().resolvedType());
        Assertions.assertEquals("CONSTRUCTOR", dependencies.getFirst().injectionType());
        Assertions.assertEquals(new SourceLocation(10, 5, 12, 5), dependencies.getFirst().sourceLocation());
    }

    @Test
    void shouldAnalyzeFieldInjectionDependencies() {
        AnalyzedField field = new AnalyzedField("accountRepository", "AccountRepository", "io.github.example.AccountRepository",
                List.of("private"), List.of("@Autowired"), List.of(new AnalyzedAnnotation("Autowired", java.util.Map.of())),
                new SourceLocation(15, 5, 15, 55));

        AnalyzedType analyzedType = new AnalyzedType("AccountService", "CLASS", List.of("public"), null, List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(field), List.of(), List.of(), null, null);

        List<AnalyzedDependency> dependencies = this.dependencyAnalyzer.analyze(analyzedType);

        Assertions.assertEquals(1, dependencies.size());
        Assertions.assertEquals("accountRepository", dependencies.getFirst().name());
        Assertions.assertEquals("io.github.example.AccountRepository", dependencies.getFirst().resolvedType());
        Assertions.assertEquals("FIELD", dependencies.getFirst().injectionType());
        Assertions.assertEquals(new SourceLocation(15, 5, 15, 55), dependencies.getFirst().sourceLocation());
    }

    @Test
    void shouldAnalyzeSetterInjectionDependencies() {
        AnalyzedParameter parameter = new AnalyzedParameter("accountRepository", "AccountRepository", "io.github.example.AccountRepository",
                List.of(), List.of());

        AnalyzedMethod method = new AnalyzedMethod("setAccountRepository", "void", List.of("public"), List.of("@Autowired"),
                List.of(new AnalyzedAnnotation("Autowired", java.util.Map.of())), List.of(parameter), null, List.of(), null,
                new SourceLocation(20, 5, 22, 5));

        AnalyzedType analyzedType = new AnalyzedType("AccountService", "CLASS", List.of("public"), null, List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(method), null, null);

        List<AnalyzedDependency> dependencies = this.dependencyAnalyzer.analyze(analyzedType);

        Assertions.assertEquals(1, dependencies.size());
        Assertions.assertEquals("accountRepository", dependencies.getFirst().name());
        Assertions.assertEquals("io.github.example.AccountRepository", dependencies.getFirst().resolvedType());
        Assertions.assertEquals("SETTER", dependencies.getFirst().injectionType());
        Assertions.assertEquals(new SourceLocation(20, 5, 22, 5), dependencies.getFirst().sourceLocation());
    }

    @Test
    void shouldIgnoreUnannotatedConstructor() {
        AnalyzedParameter parameter = new AnalyzedParameter("accountRepository", "AccountRepository",
                "io.github.example.AccountRepository", List.of(), List.of());

        AnalyzedConstructor constructor = new AnalyzedConstructor(List.of("public"), List.of(), List.of(), List.of(parameter), null);

        AnalyzedType analyzedType = new AnalyzedType("AccountService", "CLASS", List.of("public"), null, List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of(constructor), List.of(), null, null);

        List<AnalyzedDependency> dependencies = this.dependencyAnalyzer.analyze(analyzedType);

        Assertions.assertTrue(dependencies.isEmpty());
    }

    @Test
    void shouldNotTreatConstructorAssignedFieldAsFieldInjection() {
        AnalyzedParameter parameter = new AnalyzedParameter("accountRepository", "AccountRepository",
                "io.github.example.AccountRepository", List.of(), List.of());

        AnalyzedConstructor constructor = new AnalyzedConstructor(List.of("public"), List.of("@Autowired"),
                List.of(new AnalyzedAnnotation("Autowired", java.util.Map.of())), List.of(parameter), null);

        AnalyzedField field = new AnalyzedField("accountRepository", "AccountRepository", "io.github.example.AccountRepository",
                List.of("private", "final"), List.of(), List.of(), null);

        AnalyzedType analyzedType = new AnalyzedType("AccountService", "CLASS", List.of("public"), null,
                List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(field), List.of(constructor), List.of(),
                null, null);

        List<AnalyzedDependency> dependencies = this.dependencyAnalyzer.analyze(analyzedType);

        Assertions.assertEquals(1, dependencies.size());
        Assertions.assertEquals("CONSTRUCTOR", dependencies.getFirst().injectionType());
    }
}
