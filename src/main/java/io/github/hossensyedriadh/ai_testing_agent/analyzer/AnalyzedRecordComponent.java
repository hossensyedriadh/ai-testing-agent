package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import java.util.List;

public record AnalyzedRecordComponent(String name, String type, List<String> annotations,
                                      List<AnalyzedAnnotation> analyzedAnnotations, SourceLocation sourceLocation) {
}