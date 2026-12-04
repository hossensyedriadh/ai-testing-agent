
package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.*;
import com.github.javaparser.ast.nodeTypes.NodeWithJavadoc;
import com.github.javaparser.ast.nodeTypes.NodeWithName;
import com.github.javaparser.ast.nodeTypes.NodeWithParameters;
import com.github.javaparser.ast.nodeTypes.NodeWithSimpleName;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.javadoc.Javadoc;
import io.github.hossensyedriadh.ai_testing_agent.exception.CircularConstantReferenceException;
import org.springframework.stereotype.Component;

import java.util.*;

@Component
public class SourceCodeAnalyzer {
    public AnalyzedSourceFile analyze(String filePath, String sourceCode, SourceIndex sourceIndex) {
        CompilationUnit compilationUnit = StaticJavaParser.parse(sourceCode);

        String packageName = compilationUnit.getPackageDeclaration().map(NodeWithName::getNameAsString)
                .orElse("");

        List<AnalyzedType> types = compilationUnit.findAll(TypeDeclaration.class).stream()
                .map(type -> this.analyzeType(type, sourceIndex))
                .toList();

        return new AnalyzedSourceFile(filePath, packageName, types);
    }

    private AnalyzedType analyzeType(TypeDeclaration<?> declaration, SourceIndex sourceIndex) {
        CompilationUnit compilationUnit = declaration.findCompilationUnit().orElseThrow(() -> new IllegalStateException("Type declaration is not attached to a compilation unit."));

        List<String> modifiers = declaration.getModifiers().stream()
                .map(modifier -> modifier.getKeyword().asString())
                .toList();

        List<AnalyzedField> fields = declaration.getFields().stream()
                .flatMap(field -> field.getVariables().stream()
                        .map(variable -> new AnalyzedField(
                                variable.getNameAsString(), variable.getTypeAsString(),
                                field.getModifiers().stream()
                                        .map(modifier -> modifier.getKeyword().asString()).toList(),
                                field.getAnnotations().stream()
                                        .map(Object::toString).toList(),
                                field.getAnnotations().stream().map(annotation -> this.analyzeAnnotation(annotation, compilationUnit, sourceIndex)).toList(),
                                this.analyzeSourceLocation(field))
                        )).toList();

        List<AnalyzedMethod> methods = declaration.getMethods().stream().map(method -> new AnalyzedMethod(
                method.getNameAsString(),
                method.getTypeAsString(),
                method.getModifiers().stream().map(modifier -> modifier.getKeyword().asString()).toList(),
                method.getAnnotations().stream().map(Object::toString).toList(),
                method.getAnnotations().stream().map(annotation -> this.analyzeAnnotation(annotation, compilationUnit, sourceIndex)).toList(),
                this.analyzeParameters(method, sourceIndex),
                method.getBody().map(Object::toString).orElse(null),
                this.analyzeMethodCalls(method),
                this.analyzeDocumentation(method),
                this.analyzeSourceLocation(method)
        )).toList();

        String kind = this.determineKind(declaration);

        List<String> enumConstants = declaration instanceof EnumDeclaration enumDeclaration ?
                enumDeclaration.getEntries().stream().map(NodeWithSimpleName::getNameAsString).toList()
                : List.of();

        List<AnalyzedConstructor> constructors = declaration.getConstructors().stream()
                .map(constructor -> new AnalyzedConstructor(
                        constructor.getModifiers().stream().map(modifier -> modifier.getKeyword().asString()).toList(),
                        constructor.getAnnotations().stream().map(Object::toString).toList(),
                        constructor.getAnnotations().stream().map(annotation -> this.analyzeAnnotation(annotation, compilationUnit, sourceIndex)).toList(),
                        this.analyzeParameters(constructor, sourceIndex),
                        this.analyzeSourceLocation(constructor)
                )).toList();

        List<AnalyzedRecordComponent> components = this.analyzeRecordComponents(declaration, sourceIndex);

        List<AnalyzedAnnotation> annotations = declaration.getAnnotations().stream().map(annotation -> this.analyzeAnnotation(annotation, compilationUnit, sourceIndex))
                .toList();

        AnalyzedDocumentation documentation = this.analyzeDocumentation(declaration);

        return new AnalyzedType(declaration.getNameAsString(), kind, modifiers,
                this.analyzeSuperClass(declaration),
                this.analyzeExtendedInterfaces(declaration),
                this.analyzeImplementedInterfaces(declaration),
                declaration.getAnnotations().stream().map(Object::toString).toList(),
                annotations, enumConstants, components, fields, constructors, methods, documentation,
                this.analyzeSourceLocation(declaration));
    }

    private String determineKind(TypeDeclaration<?> declaration) {
        if (declaration instanceof AnnotationDeclaration) {
            return "ANNOTATION";
        }

        if (declaration instanceof EnumDeclaration) {
            return "ENUM";
        }

        if (declaration instanceof RecordDeclaration) {
            return "RECORD";
        }

        if (declaration instanceof ClassOrInterfaceDeclaration classOrInterface) {
            return classOrInterface.isInterface() ? "INTERFACE" : "CLASS";
        }

        return "UNKNOWN";
    }

    private List<AnalyzedMethodCall> analyzeMethodCalls(MethodDeclaration method) {
        return method.findAll(MethodCallExpr.class).stream().map(methodCall -> new AnalyzedMethodCall(
                methodCall.getScope().map(Object::toString).orElse(null),
                methodCall.getNameAsString(),
                methodCall.getArguments().toString()
        )).toList();
    }

    private String analyzeSuperClass(TypeDeclaration<?> declaration) {
        if (declaration instanceof ClassOrInterfaceDeclaration classDeclaration && !classDeclaration.isInterface()) {
            return classDeclaration.getExtendedTypes().stream()
                    .findFirst()
                    .map(ClassOrInterfaceType::asString)
                    .orElse(null);
        }

        return null;
    }

    private List<String> analyzeExtendedInterfaces(TypeDeclaration<?> declaration) {
        if (declaration instanceof ClassOrInterfaceDeclaration classDeclaration && classDeclaration.isInterface()) {
            return classDeclaration.getExtendedTypes().stream()
                    .map(ClassOrInterfaceType::asString)
                    .toList();
        }

        return List.of();
    }

    private List<String> analyzeImplementedInterfaces(TypeDeclaration<?> declaration) {
        if (declaration instanceof ClassOrInterfaceDeclaration classDeclaration && !classDeclaration.isInterface()) {
            return classDeclaration.getImplementedTypes().stream()
                    .map(ClassOrInterfaceType::asString)
                    .toList();
        }

        if (declaration instanceof EnumDeclaration enumDeclaration) {
            return enumDeclaration.getImplementedTypes().stream()
                    .map(ClassOrInterfaceType::asString)
                    .toList();
        }

        if (declaration instanceof RecordDeclaration recordDeclaration) {
            return recordDeclaration.getImplementedTypes().stream()
                    .map(ClassOrInterfaceType::asString)
                    .toList();
        }

        return List.of();
    }

    private List<AnalyzedParameter> analyzeParameters(NodeWithParameters<?> declaration, SourceIndex sourceIndex) {
        CompilationUnit compilationUnit = ((Node) declaration).findCompilationUnit().orElseThrow(() -> new IllegalStateException("Declaration is not attached to a compilation unit."));

        return declaration.getParameters().stream()
                .map(parameter -> new AnalyzedParameter(
                        parameter.getNameAsString(), parameter.getTypeAsString(),
                        parameter.getAnnotations().stream()
                                .map(Object::toString)
                                .toList(),
                        parameter.getAnnotations().stream()
                                .map(annotation -> this.analyzeAnnotation(annotation, compilationUnit, sourceIndex))
                                .toList()
                )).toList();
    }

    private List<AnalyzedRecordComponent> analyzeRecordComponents(TypeDeclaration<?> declaration, SourceIndex sourceIndex) {
        if (declaration instanceof RecordDeclaration recordDeclaration) {
            CompilationUnit compilationUnit = declaration.findCompilationUnit().orElseThrow(() -> new IllegalStateException("Type declaration is not attached to compilation unit"));

            return recordDeclaration.getParameters().stream().map(parameter -> new AnalyzedRecordComponent(
                    parameter.getNameAsString(), parameter.getTypeAsString(),
                    parameter.getAnnotations().stream().map(Object::toString).toList(),
                    parameter.getAnnotations().stream().map(annotation -> this.analyzeAnnotation(annotation, compilationUnit, sourceIndex)).toList(),
                    this.analyzeSourceLocation(parameter)
            )).toList();
        }

        return List.of();
    }


    private AnalyzedAnnotation analyzeAnnotation(AnnotationExpr annotation, CompilationUnit compilationUnit, SourceIndex sourceIndex) {
        Map<String, String> attributes = new LinkedHashMap<>();

        if (annotation instanceof SingleMemberAnnotationExpr singleMember) {
            String value = this.resolveAnnotationValueSafely(singleMember.getMemberValue(), compilationUnit, sourceIndex);

            attributes.put("value", value);
        }

        if (annotation instanceof NormalAnnotationExpr normalAnnotation) {
            normalAnnotation.getPairs().forEach(pair -> {
                String value = this.resolveAnnotationValueSafely(pair.getValue(), compilationUnit, sourceIndex);

                attributes.put(pair.getNameAsString(), value);
            });
        }

        return new AnalyzedAnnotation(annotation.getNameAsString(), attributes);
    }

    private String resolveAnnotationValueSafely(Expression expression, CompilationUnit compilationUnit, SourceIndex sourceIndex) {
        try {
            return this.resolveAnnotationValue(expression, compilationUnit, new HashSet<>(), sourceIndex);
        } catch (CircularConstantReferenceException exception) {
            return expression.toString();
        }
    }

    private String resolveAnnotationValue(Expression expression, CompilationUnit compilationUnit, Set<String> resolvingConstants, SourceIndex sourceIndex) {
        if (expression.isStringLiteralExpr()) {
            return expression.asStringLiteralExpr().asString();
        }

        if (expression.isBinaryExpr()) {
            BinaryExpr binaryExpr = expression.asBinaryExpr();

            if (binaryExpr.getOperator() == BinaryExpr.Operator.PLUS) {
                return this.resolveAnnotationValue(binaryExpr.getLeft(), compilationUnit, resolvingConstants, sourceIndex)
                        + this.resolveAnnotationValue(binaryExpr.getRight(), compilationUnit, resolvingConstants, sourceIndex);
            }
        }

        if (expression.isFieldAccessExpr()) {
            FieldAccessExpr fieldAccess = expression.asFieldAccessExpr();

            String classReference = fieldAccess.getScope().toString();
            String constantName = fieldAccess.getNameAsString();

            Optional<String> fullyQualifiedClassName = this.resolveImportedClassName(classReference, compilationUnit, sourceIndex);

            if (fullyQualifiedClassName.isEmpty()) {
                return expression.toString();
            }

            if (!sourceIndex.containsClass(fullyQualifiedClassName.get())) {
                return expression.toString();
            }

            String constantReference = fullyQualifiedClassName.get() + "." + constantName;

            if (!resolvingConstants.add(constantReference)) {
                throw new CircularConstantReferenceException("Circular constant reference: " + constantReference);
            }

            try {
                return sourceIndex.findConstantInHierarchy(fullyQualifiedClassName.get(), constantName).map(variable -> {
                    CompilationUnit declaringCompilationUnit = variable.findCompilationUnit().orElse(compilationUnit);

                    return this.resolveAnnotationValue(variable.getInitializer().orElseThrow(), declaringCompilationUnit, resolvingConstants, sourceIndex);
                }).orElse(expression.toString());
            } finally {
                resolvingConstants.remove(constantReference);
            }
        }

        if (expression.isNameExpr()) {
            String constantName = expression.asNameExpr().getNameAsString();

            if (!resolvingConstants.add(constantName)) {
                throw new CircularConstantReferenceException("Circular constant reference: " + constantName);
            }

            try {
                Optional<VariableDeclarator> localConstant = compilationUnit.findAll(VariableDeclarator.class).stream()
                        .filter(variable -> variable.getNameAsString().equals(constantName))
                        .filter(variable -> variable.getInitializer().isPresent())
                        .filter(variable -> variable.getType().isClassOrInterfaceType())
                        .filter(variable -> variable.getType().asString().equals("String"))
                        .filter(variable -> variable.getParentNode()
                                .filter(FieldDeclaration.class::isInstance).map(FieldDeclaration.class::cast)
                                .map(field -> field.isStatic() && field.isFinal())
                                .orElse(false))
                        .findFirst();

                if (localConstant.isPresent()) {
                    VariableDeclarator variable = localConstant.get();

                    return this.resolveAnnotationValue(variable.getInitializer().orElseThrow(), compilationUnit, resolvingConstants, sourceIndex);
                }

                return this.resolveStaticImportedConstant(constantName, compilationUnit, resolvingConstants, sourceIndex).orElse(expression.toString());
            } finally {
                resolvingConstants.remove(constantName);
            }
        }

        return expression.toString();
    }

    private Optional<String> resolveStaticImportedConstant(String constantName, CompilationUnit compilationUnit, Set<String> resolvingConstants, SourceIndex sourceIndex) {
        for (ImportDeclaration importDeclaration : compilationUnit.getImports()) {

            if (!importDeclaration.isStatic()) {
                continue;
            }

            String importedName = importDeclaration.getNameAsString();
            String className;

            if (importDeclaration.isAsterisk()) {
                className = importedName;
            } else {
                int lastDot = importedName.lastIndexOf('.');

                if (lastDot == -1) {
                    continue;
                }

                String importedConstantName = importedName.substring(lastDot + 1);

                if (!importedConstantName.equals(constantName)) {
                    continue;
                }

                className = importedName.substring(0, lastDot);
            }

            String constantReference = className + "." + constantName;

            if (!resolvingConstants.add(constantReference)) {
                continue;
            }

            try {
                Optional<VariableDeclarator> constant = sourceIndex.findConstant(className, constantName);

                if (constant.isPresent()) {
                    VariableDeclarator variable = constant.get();

                    CompilationUnit declaringCompilationUnit = variable.findCompilationUnit().orElse(compilationUnit);

                    return Optional.of(this.resolveAnnotationValue(variable.getInitializer().orElseThrow(), declaringCompilationUnit, resolvingConstants, sourceIndex));
                }
            } finally {
                resolvingConstants.remove(constantReference);
            }
        }

        return Optional.empty();
    }

    private AnalyzedDocumentation analyzeDocumentation(NodeWithJavadoc<?> declaration) {
        return declaration.getJavadoc().map(Javadoc::getDescription)
                .map(description -> description.toText().trim())
                .filter(description -> !description.isBlank())
                .map(AnalyzedDocumentation::new)
                .orElse(null);
    }

    private SourceLocation analyzeSourceLocation(Node node) {
        return node.getRange()
                .map(range -> new SourceLocation(range.begin.line,
                        range.begin.column, range.end.line, range.end.column))
                .orElse(null);
    }

    public Optional<String> resolveImportedClassName(String classReference, CompilationUnit compilationUnit, SourceIndex sourceIndex) {
        if (sourceIndex.containsClass(classReference)) {
            return Optional.of(classReference);
        }

        String[] parts = classReference.split("\\.", 2);
        String firstPart = parts[0];

        Optional<String> explicitImport = compilationUnit.getImports().stream()
                .filter(importDeclaration -> !importDeclaration.isStatic())
                .filter(importDeclaration -> !importDeclaration.isAsterisk())
                .filter(importDeclaration -> importDeclaration.getName().getIdentifier().equals(firstPart))
                .map(NodeWithName::getNameAsString)
                .map(importedClass -> parts.length == 2 ? importedClass + "." + parts[1] : importedClass)
                .filter(sourceIndex::containsClass)
                .findFirst();

        if (explicitImport.isPresent()) {
            return explicitImport;
        }

        String packageName = compilationUnit.getPackageDeclaration().map(NodeWithName::getNameAsString).orElse("");

        String samePackageClass = packageName.isBlank() ? classReference : packageName + "." + classReference;

        if (sourceIndex.containsClass(samePackageClass)) {
            return Optional.of(samePackageClass);
        }

        List<String> wildcardMatches = compilationUnit.getImports().stream()
                .filter(importDeclaration -> !importDeclaration.isStatic())
                .filter(ImportDeclaration::isAsterisk)
                .map(importDeclaration -> importDeclaration.getNameAsString() + "." + firstPart)
                .map(importedClass -> parts.length == 2 ? importedClass + "." + parts[1] : importedClass)
                .filter(sourceIndex::containsClass)
                .toList();

        if (wildcardMatches.size() == 1) {
            return Optional.of(wildcardMatches.getFirst());
        }

        return Optional.empty();
    }
}
