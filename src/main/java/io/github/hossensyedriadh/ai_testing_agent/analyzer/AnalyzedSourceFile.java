package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import java.util.List;

public record AnalyzedSourceFile(String filePath, String packageName, List<AnalyzedType> types) {
}
