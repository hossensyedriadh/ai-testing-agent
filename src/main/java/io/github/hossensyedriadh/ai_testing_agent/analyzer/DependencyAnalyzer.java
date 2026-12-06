package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Component
public class DependencyAnalyzer {
    public List<AnalyzedDependency> analyze(AnalyzedType analyzedType) {
        List<AnalyzedDependency> dependencies = new ArrayList<>();

        analyzedType.constructors().stream().filter(constructor -> constructor.analyzedAnnotations().stream()
                        .anyMatch(annotation -> annotation.name().equals("Autowired") || annotation.name().equals("Inject")))
                .forEach(constructor ->
                        constructor.parameters().forEach(parameter ->
                                dependencies.add(new AnalyzedDependency(parameter.name(), parameter.type(),
                                        parameter.resolvedType(), "CONSTRUCTOR", constructor.sourceLocation()
                                ))));

        analyzedType.fields().stream().filter(field -> field.analyzedAnnotations().stream().anyMatch(annotation ->
                annotation.name().equals("Autowired") || annotation.name().equals("Inject"))).forEach(field ->
                dependencies.add(new AnalyzedDependency(field.name(), field.type(), field.resolvedType(),
                        "FIELD", field.sourceLocation())));

        analyzedType.methods().stream().filter(method -> method.analyzedAnnotations().stream().anyMatch(annotation -> annotation.name().equals("Autowired")
                || annotation.name().equals("Inject"))).forEach(method -> method.parameters().forEach(parameter ->
                dependencies.add(new AnalyzedDependency(parameter.name(), parameter.type(), parameter.resolvedType(), "SETTER", method.sourceLocation()
                ))));

        return List.copyOf(dependencies);
    }
}
