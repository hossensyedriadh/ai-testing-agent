package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import java.util.List;

public record AnalyzedType(String name, String kind, List<String> modifiers, String superClass, List<String> extendedInterfaces,
                           List<String> implementedInterfaces, List<String> annotations, List<AnalyzedAnnotation> analyzedAnnotations,
                           List<String> enumConstants, List<AnalyzedRecordComponent> components, List<AnalyzedField> fields,
                           List<AnalyzedConstructor> constructors, List<AnalyzedMethod> methods, AnalyzedDocumentation documentation,
                           SourceLocation sourceLocation) {
}