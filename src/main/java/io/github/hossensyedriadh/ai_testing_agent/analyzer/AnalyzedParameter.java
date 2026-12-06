package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import java.util.List;

public record AnalyzedParameter(String name, String type, String resolvedType,
                                List<String> annotations, List<AnalyzedAnnotation> analyzedAnnotations) {
}