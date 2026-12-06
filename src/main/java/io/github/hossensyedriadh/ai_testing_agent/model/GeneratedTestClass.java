package io.github.hossensyedriadh.ai_testing_agent.model;

import java.util.List;

public record GeneratedTestClass(String testCaseId, String targetClassName, String packageName,
                                 String className, String sourceCode, List<String> assumptions,
                                 List<String> uncoveredAreas) {
}
