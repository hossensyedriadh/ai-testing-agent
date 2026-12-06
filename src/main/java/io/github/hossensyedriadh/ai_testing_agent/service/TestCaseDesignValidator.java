
package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.*;
import io.github.hossensyedriadh.ai_testing_agent.model.AnalyzedProjectSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.ExecutableTestCase;
import io.github.hossensyedriadh.ai_testing_agent.model.TestCaseDesign;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class TestCaseDesignValidator {
    private static final Set<String> VALID_TEST_TYPES = Set.of(
            "UNIT",
            "INTEGRATION",
            "WEB_MVC",
            "SECURITY"
    );

    private static final Set<String> VALID_PRIORITIES = Set.of(
            "LOW",
            "MEDIUM",
            "HIGH",
            "CRITICAL"
    );

    private static final Pattern METHOD_SIGNATURE_PATTERN = Pattern.compile("^([\\w$]+)\\s*\\((.*)\\)$");

    public void validate(TestCaseDesign design, Set<String> validCriterionIds) {
        this.validateStructure(design, validCriterionIds);
    }

    public void validate(TestCaseDesign design, Set<String> validCriterionIds, List<AnalyzedProjectSourceFile> sourceFiles) {
        this.validateStructure(design, validCriterionIds);

        if (sourceFiles == null || sourceFiles.isEmpty()) {
            throw new IllegalArgumentException("Analyzed source files must not be empty.");
        }

        for (ExecutableTestCase testCase : design.testCases()) {
            this.validateTargetMethod(testCase, sourceFiles);
        }
    }

    private void validateStructure(TestCaseDesign design, Set<String> validCriterionIds) {
        if (design == null) {
            throw new IllegalArgumentException("Test case design must not be null.");
        }

        if (design.testCases() == null || design.testCases().isEmpty()) {
            throw new IllegalArgumentException("Test cases must not be empty.");
        }

        if (validCriterionIds == null || validCriterionIds.isEmpty()) {
            throw new IllegalArgumentException("Valid acceptance criterion IDs must not be empty.");
        }

        Set<String> testCaseIds = new HashSet<>();
        Set<String> coveredCriterionIds = new HashSet<>();

        for (ExecutableTestCase testCase : design.testCases()) {
            if (testCase == null) {
                throw new IllegalArgumentException("Test case must not be null.");
            }

            this.requireNonBlank(testCase.id(), "Test case ID");
            this.requireNonBlank(testCase.testMethodName(), "Test method name");
            this.requireNonBlank(testCase.targetClassName(), "Target class name");
            this.requireNonBlank(testCase.targetMethodSignature(), "Target method signature");
            this.requireNonBlank(testCase.testType(), "Test type");
            this.requireNonBlank(testCase.description(), "Test description");
            this.requireNonBlank(testCase.priority(), "Test priority");
            this.requireNonBlank(testCase.expectedResult(), "Expected result");

            if (!testCaseIds.add(testCase.id())) {
                throw new IllegalArgumentException("Duplicate test case ID: " + testCase.id());
            }

            if (!VALID_TEST_TYPES.contains(testCase.testType())) {
                throw new IllegalArgumentException("Invalid test type: " + testCase.testType());
            }

            if (!VALID_PRIORITIES.contains(testCase.priority())) {
                throw new IllegalArgumentException("Invalid test priority: " + testCase.priority());
            }

            this.requireNonEmpty(testCase.steps(), "Test steps");
            this.requireNonEmpty(
                    testCase.acceptanceCriteriaReferences(),
                    "Acceptance criteria references"
            );

            if (testCase.preconditions() == null) {
                throw new IllegalArgumentException("Test preconditions must not be null.");
            }

            if (testCase.mockedDependencies() == null) {
                throw new IllegalArgumentException("Mocked dependencies must not be null.");
            }

            for (String criterionId : testCase.acceptanceCriteriaReferences()) {
                this.requireNonBlank(criterionId, "Acceptance criterion reference");

                if (!validCriterionIds.contains(criterionId)) {
                    throw new IllegalArgumentException("Unknown acceptance criterion reference: " + criterionId);
                }

                coveredCriterionIds.add(criterionId);
            }
        }

        Set<String> uncoveredCriteria = new HashSet<>(validCriterionIds);
        uncoveredCriteria.removeAll(coveredCriterionIds);

        if (!uncoveredCriteria.isEmpty()) {
            throw new IllegalArgumentException("Acceptance criteria not covered by test cases: " + uncoveredCriteria);
        }

        if (design.uncoveredAreas() == null) {
            throw new IllegalArgumentException("Uncovered areas must not be null.");
        }
    }

    private void validateTargetMethod(ExecutableTestCase testCase, List<AnalyzedProjectSourceFile> sourceFiles) {
        Matcher matcher = METHOD_SIGNATURE_PATTERN.matcher(testCase.targetMethodSignature().trim());

        if (!matcher.matches()) {
            throw new IllegalArgumentException("Invalid target method signature: " + testCase.targetMethodSignature());
        }

        String methodName = matcher.group(1);
        List<String> expectedParameterTypes = this.parseParameterTypes(matcher.group(2));

        for (AnalyzedProjectSourceFile projectSourceFile : sourceFiles) {
            if (projectSourceFile == null || projectSourceFile.analyzedSourceFile() == null) {
                continue;
            }

            AnalyzedSourceFile sourceFile = projectSourceFile.analyzedSourceFile();

            if (sourceFile.types() == null) {
                continue;
            }

            for (AnalyzedType type : sourceFile.types()) {
                if (type == null || !this.matchesTargetClass(testCase.targetClassName(), sourceFile.packageName(), type.name())) {
                    continue;
                }

                if (type.methods() == null) {
                    continue;
                }

                AnalyzedMethod targetMethod = type.methods().stream().filter(Objects::nonNull).filter(method -> method.name().equals(methodName)
                                && this.matchesParameters(method.parameters(), expectedParameterTypes)).findFirst().orElse(null);

                if (targetMethod != null) {
                    this.validateMethodParameters(testCase, targetMethod);
                    this.validateMockedDependencies(testCase, type, projectSourceFile.typeDependencies());
                    return;
                }
            }
        }

        throw new IllegalArgumentException("Target method not found in analyzed source: " + testCase.targetClassName() + "#" + testCase.targetMethodSignature());
    }

    private void validateMethodParameters(ExecutableTestCase testCase, AnalyzedMethod targetMethod) {
        if (targetMethod.parameters().isEmpty()) {
            return;
        }

        String testContext = String.join(" ", testCase.preconditions()) + " " + String.join(" ", testCase.steps());

        for (AnalyzedParameter parameter : targetMethod.parameters()) {
            if (parameter == null || parameter.name() == null || parameter.name().isBlank()) {
                throw new IllegalArgumentException("Parameter information is incomplete for target method: " + targetMethod.name());
            }

            Pattern parameterPattern = Pattern.compile("(?<![\\w$])" + Pattern.quote(parameter.name()) + "(?![\\w$])");

            if (!parameterPattern.matcher(testContext).find()) {
                throw new IllegalArgumentException("Test case does not account for target method parameter: " + parameter.name());
            }
        }
    }

    private void validateMockedDependencies(ExecutableTestCase testCase, AnalyzedType targetType, List<AnalyzedTypeDependencies> typeDependencies) {
        if (testCase.mockedDependencies().isEmpty()) {
            return;
        }

        if (typeDependencies == null) {
            throw new IllegalArgumentException(
                    "Dependency analysis is missing for target class: " + targetType.name()
            );
        }

        AnalyzedTypeDependencies targetDependencies = typeDependencies.stream().filter(Objects::nonNull)
                .filter(dependencies ->
                        this.normalizeType(dependencies.className()).equals(this.normalizeType(targetType.name()))
                                || this.normalizeType(dependencies.className()).endsWith("." + targetType.name()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Dependency analysis not found for target class: " + targetType.name()));

        if (targetDependencies.dependencies() == null) {
            throw new IllegalArgumentException("Dependencies must not be null for target class: " + targetType.name());
        }

        for (String mockedDependency : testCase.mockedDependencies()) {
            boolean dependencyFound = targetDependencies.dependencies().stream().filter(Objects::nonNull)
                    .anyMatch(dependency -> this.matchesDependency(mockedDependency, dependency));

            if (!dependencyFound) {
                throw new IllegalArgumentException("Mocked dependency not found in target class " + targetType.name() + ": " + mockedDependency);
            }
        }
    }

    private boolean matchesDependency(String mockedDependency, AnalyzedDependency dependency) {
        String expected = this.normalizeType(mockedDependency);

        return expected.equals(this.normalizeType(dependency.name())) || expected.equals(this.normalizeType(dependency.type()))
                || expected.equals(this.normalizeType(dependency.resolvedType()));
    }

    private boolean matchesTargetClass(String targetClassName, String packageName, String simpleClassName) {
        if (targetClassName.equals(simpleClassName)) {
            return true;
        }

        String fullyQualifiedName = packageName == null || packageName.isBlank() ? simpleClassName : packageName + "." + simpleClassName;

        return targetClassName.equals(fullyQualifiedName);
    }

    private boolean matchesParameters(List<AnalyzedParameter> actualParameters, List<String> expectedParameterTypes) {
        if (actualParameters == null || actualParameters.size() != expectedParameterTypes.size()) {
            return false;
        }

        for (int i = 0; i < actualParameters.size(); i++) {
            AnalyzedParameter actual = actualParameters.get(i);
            String expected = this.normalizeType(expectedParameterTypes.get(i));

            if (actual == null) {
                return false;
            }

            String actualType = this.normalizeType(actual.type());
            String resolvedType = this.normalizeType(actual.resolvedType());

            if (!expected.equals(actualType) && !expected.equals(resolvedType)) {
                return false;
            }
        }

        return true;
    }

    private List<String> parseParameterTypes(String parameters) {
        if (parameters == null || parameters.isBlank()) {
            return List.of();
        }

        List<String> result = new java.util.ArrayList<>();
        int genericDepth = 0;
        int start = 0;

        for (int i = 0; i < parameters.length(); i++) {
            char character = parameters.charAt(i);

            if (character == '<') {
                genericDepth++;
            } else if (character == '>') {
                genericDepth--;
            } else if (character == ',' && genericDepth == 0) {
                result.add(parameters.substring(start, i).trim());
                start = i + 1;
            }
        }

        result.add(parameters.substring(start).trim());

        return result;
    }

    private String normalizeType(String type) {
        if (type == null) {
            return "";
        }

        return type.replaceAll("\\s+", "").replaceAll("(?:[\\w$]+\\.)+([\\w$]+)", "$1");
    }

    private void requireNonBlank(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
    }

    private void requireNonEmpty(List<String> values, String fieldName) {
        if (values == null || values.isEmpty()) {
            throw new IllegalArgumentException(fieldName + " must not be empty.");
        }

        for (String value : values) {
            this.requireNonBlank(value, fieldName + " entry");
        }
    }
}
