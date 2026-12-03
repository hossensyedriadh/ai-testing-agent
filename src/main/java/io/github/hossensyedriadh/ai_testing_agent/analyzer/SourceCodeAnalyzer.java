
package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.expr.AnnotationExpr;
import com.github.javaparser.ast.expr.NormalAnnotationExpr;
import com.github.javaparser.ast.expr.SingleMemberAnnotationExpr;
import com.github.javaparser.ast.nodeTypes.NodeWithJavadoc;
import com.github.javaparser.ast.nodeTypes.NodeWithName;
import com.github.javaparser.ast.nodeTypes.NodeWithParameters;
import com.github.javaparser.ast.nodeTypes.NodeWithSimpleName;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.javadoc.Javadoc;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class SourceCodeAnalyzer {
    public AnalyzedSourceFile analyze(String filePath, String sourceCode) {
        CompilationUnit compilationUnit = StaticJavaParser.parse(sourceCode);

        String packageName = compilationUnit.getPackageDeclaration().map(NodeWithName::getNameAsString)
                .orElse("");

        List<AnalyzedType> types = compilationUnit.findAll(TypeDeclaration.class).stream()
                .map(this::analyzeType)
                .toList();

        return new AnalyzedSourceFile(filePath, packageName, types);
    }

    private AnalyzedType analyzeType(TypeDeclaration<?> declaration) {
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
                                field.getAnnotations().stream().map(this::analyzeAnnotation).toList(),
                                this.analyzeSourceLocation(field))
                        )).toList();

        List<AnalyzedMethod> methods = declaration.getMethods().stream().map(method -> new AnalyzedMethod(
                method.getNameAsString(),
                method.getTypeAsString(),
                method.getModifiers().stream().map(modifier -> modifier.getKeyword().asString()).toList(),
                method.getAnnotations().stream().map(Object::toString).toList(),
                method.getAnnotations().stream().map(this::analyzeAnnotation).toList(),
                this.analyzeParameters(method),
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
                        constructor.getAnnotations().stream().map(this::analyzeAnnotation).toList(),
                        this.analyzeParameters(constructor),
                        this.analyzeSourceLocation(constructor)
                )).toList();

        List<AnalyzedRecordComponent> components = this.analyzeRecordComponents(declaration);

        List<AnalyzedAnnotation> annotations = declaration.getAnnotations().stream().map(this::analyzeAnnotation)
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

    private List<AnalyzedParameter> analyzeParameters(NodeWithParameters<?> declaration) {
        return declaration.getParameters().stream()
                .map(parameter -> new AnalyzedParameter(
                        parameter.getNameAsString(), parameter.getTypeAsString(),
                        parameter.getAnnotations().stream()
                                .map(Object::toString)
                                .toList(),
                        parameter.getAnnotations().stream()
                                .map(this::analyzeAnnotation)
                                .toList()
                )).toList();
    }

    private List<AnalyzedRecordComponent> analyzeRecordComponents(TypeDeclaration<?> declaration) {
        if (declaration instanceof RecordDeclaration recordDeclaration) {
            return recordDeclaration.getParameters().stream().map(parameter -> new AnalyzedRecordComponent(
                    parameter.getNameAsString(), parameter.getTypeAsString(),
                    parameter.getAnnotations().stream().map(Object::toString).toList(),
                    parameter.getAnnotations().stream().map(this::analyzeAnnotation).toList(),
                    this.analyzeSourceLocation(parameter)
            )).toList();
        }

        return List.of();
    }

    private AnalyzedAnnotation analyzeAnnotation(AnnotationExpr annotation) {
        Map<String, String> attributes = new LinkedHashMap<>();

        if (annotation instanceof SingleMemberAnnotationExpr singleMember) {
            attributes.put("value", singleMember.getMemberValue().toString());
        }

        if (annotation instanceof NormalAnnotationExpr normalAnnotation) {
            normalAnnotation.getPairs().forEach(pair ->
                    attributes.put(pair.getNameAsString(), pair.getValue().toString())
            );
        }

        return new AnalyzedAnnotation(annotation.getNameAsString(), attributes);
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
}
