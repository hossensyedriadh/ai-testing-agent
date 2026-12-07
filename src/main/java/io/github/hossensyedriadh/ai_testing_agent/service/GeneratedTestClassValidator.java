package io.github.hossensyedriadh.ai_testing_agent.service;

import com.github.javaparser.ParseProblemException;
import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.nodeTypes.NodeWithName;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.ast.stmt.Statement;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedMethod;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedParameter;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.SourceIndex;
import io.github.hossensyedriadh.ai_testing_agent.model.AnalyzedProjectSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.ExecutableTestCase;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestClass;
import io.github.hossensyedriadh.ai_testing_agent.model.InspectedSourceFile;
import org.springframework.stereotype.Service;

import java.util.HashSet;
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

    private static final Map<String, Set<String>> REFERENCE_TYPE_HIERARCHY = Map.ofEntries(
            Map.entry("String", Set.of("Object", "CharSequence", "Serializable", "Comparable")),
            Map.entry("Integer", Set.of("Number", "Object", "Serializable", "Comparable")),
            Map.entry("Long", Set.of("Number", "Object", "Serializable", "Comparable")),
            Map.entry("Double", Set.of("Number", "Object", "Serializable", "Comparable")),
            Map.entry("Float", Set.of("Number", "Object", "Serializable", "Comparable")),
            Map.entry("Short", Set.of("Number", "Object", "Serializable", "Comparable")),
            Map.entry("Byte", Set.of("Number", "Object", "Serializable", "Comparable")),
            Map.entry("BigDecimal", Set.of("Number", "Object", "Serializable", "Comparable")),
            Map.entry("BigInteger", Set.of("Number", "Object", "Serializable", "Comparable")),
            Map.entry("ArrayList", Set.of("AbstractList", "AbstractCollection", "List", "Collection", "Iterable", "RandomAccess", "Cloneable", "Serializable", "Object")),
            Map.entry("LinkedList", Set.of("AbstractSequentialList", "AbstractList", "AbstractCollection", "List", "Deque", "Queue", "Collection", "Iterable", "Cloneable", "Serializable", "Object")),
            Map.entry("HashSet", Set.of("AbstractSet", "AbstractCollection", "Set", "Collection", "Iterable", "Cloneable", "Serializable", "Object")),
            Map.entry("HashMap", Set.of("AbstractMap", "Map", "Cloneable", "Serializable", "Object"))
    );

    public void validate(GeneratedTestClass generatedTestClass, ExecutableTestCase testCase, AnalyzedMethod targetMethod,
                         List<AnalyzedProjectSourceFile> analyzedProjectSourceFiles, SourceIndex sourceIndex) {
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

        CompilationUnit targetCompilationUnit = this.parseTargetCompilationUnit(analyzedProjectSourceFiles);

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
                                        && this.hasCompatibleArgumentTypes(methodCall, targetMethod, method, testClass,
                                        compilationUnit, targetCompilationUnit, sourceIndex)))
                        .orElse(false));

        if (!testMethodInvokesTargetMethod) {
            throw new IllegalArgumentException("Generated test source does not invoke the expected target method with the expected number of compatible arguments inside a JUnit @Test method.");
        }
    }

    private CompilationUnit parseTargetCompilationUnit(List<AnalyzedProjectSourceFile> analyzedProjectSourceFiles) {
        if (analyzedProjectSourceFiles == null || analyzedProjectSourceFiles.isEmpty()) {
            return null;
        }

        InspectedSourceFile inspectedSourceFile = analyzedProjectSourceFiles.getFirst().inspectedSourceFile();

        if (inspectedSourceFile == null || inspectedSourceFile.sourceCode() == null || inspectedSourceFile.sourceCode().isBlank()) {
            return null;
        }

        try {
            return StaticJavaParser.parse(inspectedSourceFile.sourceCode());
        } catch (ParseProblemException exception) {
            throw new IllegalArgumentException("Analyzed target source code is not valid Java.", exception);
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

    private boolean hasCompatibleArgumentTypes(MethodCallExpr methodCall, AnalyzedMethod targetMethod, MethodDeclaration testMethod, ClassOrInterfaceDeclaration testClass,
                                               CompilationUnit testCompilationUnit, CompilationUnit targetCompilationUnit, SourceIndex sourceIndex) {
        for (int i = 0; i < methodCall.getArguments().size(); i++) {
            String actualType = this.inferExpressionType(methodCall.getArgument(i), methodCall, testMethod, testClass);
            String expectedType = this.getParameterType(targetMethod.parameters().get(i));

            if (actualType != null && expectedType != null
                    && !this.isCompatibleType(actualType, expectedType, testCompilationUnit, targetCompilationUnit, sourceIndex)) {
                return false;
            }
        }

        return true;
    }

    private String inferExpressionType(Expression expression, MethodCallExpr methodCall,
                                       MethodDeclaration testMethod, ClassOrInterfaceDeclaration testClass) {
        return this.inferExpressionType(expression, methodCall, testMethod, testClass, new java.util.HashSet<>());
    }

    private String inferExpressionType(Expression expression, MethodCallExpr methodCall,
                                       MethodDeclaration testMethod, ClassOrInterfaceDeclaration testClass,
                                       Set<String> resolvingVariables) {
        String literalType = this.inferLiteralType(expression);

        if (literalType != null) {
            return literalType;
        }

        if (expression instanceof FieldAccessExpr fieldAccessExpr) {
            if (fieldAccessExpr.getScope() instanceof ThisExpr) {
                return this.findFieldType(fieldAccessExpr.getNameAsString(), testClass);
            }

            return null;
        }

        if (!(expression instanceof NameExpr nameExpr)) {
            return null;
        }

        String variableName = nameExpr.getNameAsString();

        if (!resolvingVariables.add(variableName)) {
            return null;
        }

        try {
            String parameterType = testMethod.getParameters().stream()
                    .filter(parameter -> parameter.getNameAsString().equals(variableName))
                    .map(parameter -> parameter.getType().asString())
                    .findFirst()
                    .orElse(null);

            if (parameterType != null) {
                return parameterType;
            }

            VariableDeclarator localVariable = this.findVisibleLocalVariable(variableName, methodCall, testMethod);

            if (localVariable != null) {
                if (localVariable.getType().asString().equals("var")) {
                    return localVariable.getInitializer()
                            .map(initializer -> this.inferExpressionType(initializer, methodCall, testMethod,
                                    testClass, resolvingVariables))
                            .orElse(null);
                }

                return localVariable.getType().asString();
            }

            return this.findFieldType(variableName, testClass);
        } finally {
            resolvingVariables.remove(variableName);
        }
    }

    private VariableDeclarator findVisibleLocalVariable(String variableName, MethodCallExpr methodCall,
                                                        MethodDeclaration testMethod) {
        List<VariableDeclarator> visibleVariables = testMethod.findAll(VariableDeclarator.class).stream()
                .filter(variable -> variable.getNameAsString().equals(variableName))
                .filter(variable -> {
                    BlockStmt variableBlock = this.findParentBlock(variable);
                    BlockStmt invocationBlock = this.findParentBlock(methodCall);

                    if (variableBlock == null || invocationBlock == null || !variableBlock.isAncestorOf(methodCall) && !variableBlock.equals(invocationBlock)) {
                        return false;
                    }

                    Node variableStatement = variable;

                    while (variableStatement.getParentNode().isPresent() && !variableStatement.getParentNode().get().equals(variableBlock)) {
                        variableStatement = variableStatement.getParentNode().get();
                    }

                    Node invocationStatement = methodCall;

                    while (invocationStatement.getParentNode().isPresent() && !invocationStatement.getParentNode().get().equals(variableBlock)) {
                        invocationStatement = invocationStatement.getParentNode().get();
                    }

                    if (!(variableStatement instanceof Statement) || !(invocationStatement instanceof Statement)) {
                        return false;
                    }

                    int variableIndex = variableBlock.getStatements().indexOf(variableStatement);
                    int invocationIndex = variableBlock.getStatements().indexOf(invocationStatement);

                    return variableIndex >= 0 && invocationIndex >= 0 && variableIndex < invocationIndex;
                }).toList();

        VariableDeclarator visibleVariable = null;
        int deepestBlockDepth = -1;

        for (VariableDeclarator variable : visibleVariables) {
            BlockStmt variableBlock = this.findParentBlock(variable);

            if (variableBlock == null) {
                continue;
            }

            int depth = 0;
            Node currentNode = variableBlock;

            while (currentNode.getParentNode().isPresent()) {
                depth++;
                currentNode = currentNode.getParentNode().get();
            }

            if (depth > deepestBlockDepth) {
                visibleVariable = variable;
                deepestBlockDepth = depth;
            }
        }

        return visibleVariable;
    }

    private BlockStmt findParentBlock(Node node) {
        Node currentNode = node;

        while (currentNode.getParentNode().isPresent()) {
            currentNode = currentNode.getParentNode().get();

            if (currentNode instanceof BlockStmt blockStmt) {
                return blockStmt;
            }
        }

        return null;
    }

    private String findFieldType(String fieldName, ClassOrInterfaceDeclaration testClass) {
        List<VariableDeclarator> fields = testClass.getFields().stream().flatMap(field -> field.getVariables().stream())
                .filter(variable -> variable.getNameAsString().equals(fieldName))
                .toList();

        if (fields.size() == 1) {
            return fields.getFirst().getType().asString();
        }

        return null;
    }

    private String getParameterType(AnalyzedParameter parameter) {
        return parameter.resolvedType() != null && !parameter.resolvedType().isBlank() ? parameter.resolvedType() : parameter.type();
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

    private boolean isCompatibleType(String actualType, String expectedType,
                                     CompilationUnit testCompilationUnit, CompilationUnit targetCompilationUnit,
                                     SourceIndex sourceIndex) {
        String actualProjectType = this.resolveProjectType(actualType, testCompilationUnit, sourceIndex);
        String expectedProjectType = this.resolveProjectType(expectedType, targetCompilationUnit, sourceIndex);

        boolean actualIsProjectType = actualProjectType != null && sourceIndex.containsClass(actualProjectType);
        boolean expectedIsProjectType = expectedProjectType != null && sourceIndex.containsClass(expectedProjectType);

        if (actualIsProjectType && expectedIsProjectType) {
            return sourceIndex.isAssignableTo(actualProjectType, expectedProjectType);
        }

        if (actualIsProjectType && expectedProjectType != null) {
            return sourceIndex.isAssignableTo(actualProjectType, expectedProjectType);
        }

        if (expectedIsProjectType) {
            return false;
        }

        return this.isCompatibleType(actualType, expectedType);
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

        if (actualPrimitive != null && expectedPrimitive != null) {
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
        }

        if (!actualIsPrimitive && !expectedIsPrimitive) {
            return this.isReferenceTypeAssignable(actualType, expectedType);
        }

        return false;
    }

    private String resolveProjectType(String typeName, CompilationUnit compilationUnit, SourceIndex sourceIndex) {
        if (typeName == null || typeName.isBlank()) {
            return null;
        }

        String normalizedType = typeName.trim();

        int genericStart = normalizedType.indexOf('<');
        if (genericStart >= 0) {
            normalizedType = normalizedType.substring(0, genericStart);
        }

        if (normalizedType.endsWith("[]")) {
            normalizedType = normalizedType.substring(0, normalizedType.length() - 2);
        }

        if (sourceIndex.containsClass(normalizedType)) {
            return normalizedType;
        }

        String simpleName = normalizedType.substring(normalizedType.lastIndexOf('.') + 1);

        if (compilationUnit == null) {
            return null;
        }

        for (ImportDeclaration importDeclaration : compilationUnit.getImports()) {
            if (importDeclaration.isStatic() || importDeclaration.isAsterisk()) {
                continue;
            }

            String importedClass = importDeclaration.getNameAsString();

            if (importedClass.endsWith("." + simpleName)) {
                return importedClass;
            }
        }

        String packageName = compilationUnit.getPackageDeclaration().map(NodeWithName::getNameAsString)
                .orElse("");

        if (!packageName.isBlank()) {
            String samePackageClass = packageName + "." + simpleName;

            if (sourceIndex.containsClass(samePackageClass)) {
                return samePackageClass;
            }
        }

        Set<String> wildcardImportMatches = new HashSet<>();

        for (ImportDeclaration importDeclaration : compilationUnit.getImports()) {
            if (importDeclaration.isStatic() || !importDeclaration.isAsterisk()) {
                continue;
            }

            String importedPackage = importDeclaration.getNameAsString();
            String candidate = importedPackage + "." + simpleName;

            if (sourceIndex.containsClass(candidate)) {
                wildcardImportMatches.add(candidate);
            }
        }

        if (wildcardImportMatches.size() == 1) {
            return wildcardImportMatches.iterator().next();
        }

        return null;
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

        int genericStart = normalizedType.indexOf('<');

        if (genericStart >= 0) {
            normalizedType = normalizedType.substring(0, genericStart);
        }

        return normalizedType.substring(normalizedType.lastIndexOf('.') + 1);
    }

    private boolean isTestAnnotation(AnnotationExpr annotation) {
        String annotationName = annotation.getNameAsString();

        return annotationName.equals("Test") || annotationName.endsWith(".Test");
    }

    private boolean isReferenceTypeAssignable(String actualType, String expectedType) {
        if (expectedType.equals("Object")) {
            return true;
        }

        return REFERENCE_TYPE_HIERARCHY.getOrDefault(actualType, Set.of()).contains(expectedType);
    }
}
