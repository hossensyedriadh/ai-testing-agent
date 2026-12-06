package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import java.util.List;

public record AnalyzedField(String name, String type, String resolvedType, List<String> modifiers,
                            List<String> annotations,
                            List<AnalyzedAnnotation> analyzedAnnotations, SourceLocation sourceLocation) {
}
