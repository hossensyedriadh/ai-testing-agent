package io.github.hossensyedriadh.ai_testing_agent.model;

import java.util.List;

public record ExecutableTestCase(String id, String testMethodName, String targetClassName, String targetMethodSignature,
                                 String testType, String description, String priority, List<String> preconditions,
                                 List<String> mockedDependencies, List<String> steps, String expectedResult,
                                 List<String> acceptanceCriteriaReferences) {
}