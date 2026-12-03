package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import java.util.List;

public record AnalyzedConstructor(List<String> modifiers, List<String> annotations,
                                  List<AnalyzedAnnotation> analyzedAnnotations, List<AnalyzedParameter> parameters,
                                  SourceLocation sourceLocation) {
}
