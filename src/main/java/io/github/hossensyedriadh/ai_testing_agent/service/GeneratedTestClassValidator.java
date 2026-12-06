package io.github.hossensyedriadh.ai_testing_agent.service;

import com.github.javaparser.ParseProblemException;
import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.nodeTypes.NodeWithName;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedMethod;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedParameter;
import io.github.hossensyedriadh.ai_testing_agent.model.ExecutableTestCase;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestClass;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
public class GeneratedTestClassValidator {
    private static final Map<String, String> PRIMITIVE_WRAPPERS = Map.of(
            "byte", "Byte",
            "short", "Short",
            "int", "Integer",
            "long", "Long",
            "float", "Float",
            "double", "Double",
            "boolean", "Boolean",
            "char", "Character"
    );

    private static final Map<String, Set<String>> WIDENING_CONVERSIONS = Map.of(
            "byte", Set.of("short", "int", "long", "float", "double"),
            "short", Set.of("int", "long", "float", "double"),
            "char", Set.of("int", "long", "float", "double"),
            "int", Set.of("long", "float", "double"),
            "long", Set.of("float", "double"),
            "float", Set.of("double")
    );

    public void validate(GeneratedTestClass generatedTestClass, ExecutableTestCase testCase, AnalyzedMethod targetMethod) {
        if (generatedTestClass == null || generatedTestClass.sourceCode() == null || generatedTestClass.sourceCode().isBlank()) {
            throw new IllegalArgumentException("Generated test class must contain source code.");
        }

        if (testCase == null || testCase.targetMethodSignature() == null || testCase.targetMethodSignature().isBlank()) {
            throw new IllegalArgumentException("Test case must identify its target method.");
        }

        if (!testCase.targetMethodSignature().matches("[\\w$]+\\s*\\(.*\\)")) {
            throw new IllegalArgumentException("Test case contains an invalid target method signature.");
        }

        if (targetMethod == null) {
            throw new IllegalArgumentException("Target method must be resolved from analyzed source.");
        }

        this.validateTargetMethodSignature(testCase, targetMethod);

        CompilationUnit compilationUnit;

        try {
            compilationUnit = StaticJavaParser.parse(generatedTestClass.sourceCode());
        } catch (ParseProblemException exception) {
            throw new IllegalArgumentException("Generated test source code is not valid Java.", exception);
        }

        String actualPackageName = compilationUnit.getPackageDeclaration().map(NodeWithName::getNameAsString).orElse("");

        String expectedPackageName = generatedTestClass.packageName() == null ? "" : generatedTestClass.packageName();

        if (!actualPackageName.equals(expectedPackageName)) {
            throw new IllegalArgumentException("Generated test package does not match the declared package name.");
        }

        if (compilationUnit.getTypes().size() != 1 || !compilationUnit.getType(0).isClassOrInterfaceDeclaration()) {
            throw new IllegalArgumentException("Generated test source must contain exactly one top-level class.");
        }

        ClassOrInterfaceDeclaration testClass = compilationUnit.getType(0).asClassOrInterfaceDeclaration();

        if (testClass.isInterface() || !testClass.getNameAsString().equals(generatedTestClass.className())) {
            throw new IllegalArgumentException("Generated test class name does not match the declared class name.");
        }

        if (generatedTestClass.targetClassName() == null || generatedTestClass.targetClassName().isBlank()) {
            throw new IllegalArgumentException("Generated test class must identify its target class.");
        }

        String expectedTargetClassName = generatedTestClass.targetClassName();
        String expectedSimpleClassName = expectedTargetClassName.substring(expectedTargetClassName.lastIndexOf('.') + 1);

        boolean referencesTargetClass = compilationUnit.findAll(ClassOrInterfaceType.class)
                .stream()
                .anyMatch(type -> type.getNameAsString().equals(expectedSimpleClassName));

        if (!referencesTargetClass) {
            throw new IllegalArgumentException("Generated test source does not reference the expected target class.");
        }

        boolean containsTestMethod = testClass.getMethods().stream().anyMatch(method -> method.getAnnotations().stream()
                .anyMatch(this::isTestAnnotation));

        if (!containsTestMethod) {
            throw new IllegalArgumentException("Generated test class must contain at least one JUnit @Test method.");
        }

        int expectedArgumentCount = targetMethod.parameters().size();

        boolean testMethodInvokesTargetMethod = testClass.getMethods().stream()
                .filter(method -> method.getAnnotations().stream().anyMatch(this::isTestAnnotation))
                .anyMatch(method -> method.getBody()
                        .map(body -> body.findAll(MethodCallExpr.class).stream()
                                .anyMatch(methodCall -> methodCall.getNameAsString().equals(targetMethod.name())
                                        && methodCall.getArguments().size() == expectedArgumentCount
                                        && this.hasCompatibleArgumentTypes(methodCall, targetMethod)))
                        .orElse(false));

        if (!testMethodInvokesTargetMethod) {
            throw new IllegalArgumentException("Generated test source does not invoke the expected target method with the expected number of compatible arguments inside a JUnit @Test method.");
        }
    }

    private void validateTargetMethodSignature(ExecutableTestCase testCase, AnalyzedMethod targetMethod) {
        String signature = testCase.targetMethodSignature().trim();

        int openingParenthesis = signature.indexOf('(');
        int closingParenthesis = signature.lastIndexOf(')');

        String methodName = signature.substring(0, openingParenthesis).trim();
        String parameterTypes = signature.substring(openingParenthesis + 1, closingParenthesis).trim();

        if (!methodName.equals(targetMethod.name())) {
            throw new IllegalArgumentException("Test case target method name does not match the analyzed method.");
        }

        List<String> expectedParameterTypes = parameterTypes.isBlank()
                ? List.of()
                : this.splitParameterTypes(parameterTypes);

        if (expectedParameterTypes.size() != targetMethod.parameters().size()) {
            throw new IllegalArgumentException("Test case target method parameter count does not match the analyzed method.");
        }

        for (int i = 0; i < expectedParameterTypes.size(); i++) {
            String declaredType = this.normalizeSignatureType(expectedParameterTypes.get(i));
            String analyzedType = this.normalizeSignatureType(this.getParameterType(targetMethod.parameters().get(i)));

            if (!declaredType.equals(analyzedType)) {
                throw new IllegalArgumentException("Test case target method parameter types do not match the analyzed method.");
            }
        }
    }

    private List<String> splitParameterTypes(String parameterTypes) {
        List<String> types = new java.util.ArrayList<>();
        StringBuilder currentType = new StringBuilder();
        int genericDepth = 0;

        for (char character : parameterTypes.toCharArray()) {
            if (character == '<') {
                genericDepth++;
            } else if (character == '>') {
                genericDepth--;
            }

            if (character == ',' && genericDepth == 0) {
                types.add(currentType.toString().trim());
                currentType.setLength(0);
            } else {
                currentType.append(character);
            }
        }

        if (!currentType.isEmpty()) {
            types.add(currentType.toString().trim());
        }

        return types;
    }

    private String normalizeSignatureType(String typeName) {
        if (typeName == null) {
            return "";
        }

        return typeName.trim().replaceAll("\\s+", "").replace("java.lang.", "")
                .replaceAll("(?:[a-zA-Z_$][\\w$]*\\.)+([A-Z_$][\\w$]*)", "$1");
    }

    private boolean hasCompatibleArgumentTypes(MethodCallExpr methodCall, AnalyzedMethod targetMethod) {
        for (int i = 0; i < methodCall.getArguments().size(); i++) {
            String actualType = this.inferLiteralType(methodCall.getArgument(i));
            String expectedType = this.getParameterType(targetMethod.parameters().get(i));

            if (actualType != null && expectedType != null && !this.isCompatibleType(actualType, expectedType)) {
                return false;
            }
        }

        return true;
    }

    private String getParameterType(AnalyzedParameter parameter) {
        return parameter.resolvedType() != null && !parameter.resolvedType().isBlank()
                ? parameter.resolvedType()
                : parameter.type();
    }

    private String inferLiteralType(Expression expression) {
        if (expression instanceof StringLiteralExpr) {
            return "String";
        }

        if (expression instanceof BooleanLiteralExpr) {
            return "boolean";
        }

        if (expression instanceof CharLiteralExpr) {
            return "char";
        }

        if (expression instanceof LongLiteralExpr) {
            return "long";
        }

        if (expression instanceof IntegerLiteralExpr) {
            return "int";
        }

        if (expression instanceof DoubleLiteralExpr) {
            return expression.toString().toLowerCase().endsWith("f") ? "float" : "double";
        }

        if (expression instanceof NullLiteralExpr) {
            return "null";
        }

        if (expression instanceof ObjectCreationExpr objectCreationExpr) {
            return objectCreationExpr.getType().getNameWithScope();
        }

        return null;
    }

    private boolean isCompatibleType(String actualType, String expectedType) {
        actualType = this.normalizeTypeName(actualType);
        expectedType = this.normalizeTypeName(expectedType);

        if (actualType.equals(expectedType)) {
            return true;
        }

        if (actualType.equals("null")) {
            return !Set.of("void", "byte", "short", "int", "long", "float", "double", "boolean", "char").contains(expectedType);
        }

        String actualPrimitive = this.toPrimitiveType(actualType);
        String expectedPrimitive = this.toPrimitiveType(expectedType);

        boolean actualIsPrimitive = PRIMITIVE_WRAPPERS.containsKey(actualType);
        boolean expectedIsPrimitive = PRIMITIVE_WRAPPERS.containsKey(expectedType);

        if (actualPrimitive == null || expectedPrimitive == null) {
            return false;
        }

        if (actualIsPrimitive && expectedIsPrimitive) {
            return actualPrimitive.equals(expectedPrimitive)
                    || WIDENING_CONVERSIONS.getOrDefault(actualPrimitive, Set.of()).contains(expectedPrimitive);
        }

        if (actualIsPrimitive) {
            return PRIMITIVE_WRAPPERS.get(actualPrimitive).equals(expectedType);
        }

        if (expectedIsPrimitive) {
            return actualPrimitive.equals(expectedPrimitive)
                    || WIDENING_CONVERSIONS.getOrDefault(actualPrimitive, Set.of()).contains(expectedPrimitive);
        }

        return false;
    }

    private String toPrimitiveType(String typeName) {
        if (PRIMITIVE_WRAPPERS.containsKey(typeName)) {
            return typeName;
        }

        return PRIMITIVE_WRAPPERS.entrySet().stream()
                .filter(entry -> entry.getValue().equals(typeName))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElse(null);
    }

    private String normalizeTypeName(String typeName) {
        if (typeName == null) {
            return "";
        }

        String normalizedType = typeName.trim().replace("java.lang.", "");

        return normalizedType.substring(normalizedType.lastIndexOf('.') + 1);
    }

    private boolean isTestAnnotation(AnnotationExpr annotation) {
        String annotationName = annotation.getNameAsString();

        return annotationName.equals("Test") || annotationName.endsWith(".Test");
    }
}
