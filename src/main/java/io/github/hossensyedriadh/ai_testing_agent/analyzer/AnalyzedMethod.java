package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import java.util.List;

public record AnalyzedMethod(String name, String returnType, List<String> modifiers, List<String> annotations,
                             List<AnalyzedAnnotation> analyzedAnnotations, List<AnalyzedParameter> parameters,
                             String body, List<AnalyzedMethodCall> methodCalls,
                             AnalyzedDocumentation documentation, SourceLocation sourceLocation) {
}