
package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import com.github.javaparser.ast.body.VariableDeclarator;

import java.util.*;

public class SourceIndex {
    private final Set<String> classes = new HashSet<>();
    private final Map<String, String> superClasses = new HashMap<>();
    private final Map<String, Set<String>> interfaces = new HashMap<>();

    private final Map<String, Map<String, VariableDeclarator>> constants = new HashMap<>();

    public void addClass(String fullyQualifiedClassName) {
        this.classes.add(fullyQualifiedClassName);
    }

    public boolean containsClass(String fullyQualifiedClassName) {
        return this.classes.contains(fullyQualifiedClassName);
    }

    public void addConstant(String fullyQualifiedClassName, VariableDeclarator variable) {
        this.addClass(fullyQualifiedClassName);

        this.constants.computeIfAbsent(fullyQualifiedClassName, _ -> new HashMap<>()).putIfAbsent(variable.getNameAsString(), variable);
    }

    public Optional<VariableDeclarator> findConstant(String fullyQualifiedClassName, String constantName) {
        return Optional.ofNullable(this.constants.getOrDefault(fullyQualifiedClassName, Map.of()).get(constantName));
    }

    public void addSuperClass(String fullyQualifiedClassName, String superClassName) {
        this.superClasses.put(fullyQualifiedClassName, superClassName);
    }

    public Optional<String> findSuperClass(String fullyQualifiedClassName) {
        return Optional.ofNullable(this.superClasses.get(fullyQualifiedClassName));
    }

    public Optional<VariableDeclarator> findConstantInHierarchy(
            String fullyQualifiedClassName,
            String constantName
    ) {
        return this.findConstantInHierarchy(
                fullyQualifiedClassName,
                constantName,
                new HashSet<>()
        );
    }

    private Optional<VariableDeclarator> findConstantInHierarchy(String fullyQualifiedClassName, String constantName, Set<String> visitedClasses) {
        if (!visitedClasses.add(fullyQualifiedClassName)) {
            return Optional.empty();
        }

        Optional<VariableDeclarator> constant = this.findConstant(fullyQualifiedClassName, constantName);

        if (constant.isPresent()) {
            return constant;
        }

        Optional<VariableDeclarator> superClassConstant = this.findSuperClass(fullyQualifiedClassName).flatMap(superClass -> this.findConstantInHierarchy(superClass, constantName, visitedClasses));

        if (superClassConstant.isPresent()) {
            return superClassConstant;
        }

        List<VariableDeclarator> interfaceConstants = new ArrayList<>();

        for (String interfaceName : this.findInterfaces(fullyQualifiedClassName)) {
            this.findConstantInHierarchy(interfaceName, constantName, new HashSet<>(visitedClasses)).ifPresent(interfaceConstants::add);
        }

        if (interfaceConstants.size() == 1) {
            return Optional.of(interfaceConstants.getFirst());
        }

        return Optional.empty();
    }

    public void addInterface(String fullyQualifiedClassName, String interfaceName) {
        this.interfaces
                .computeIfAbsent(fullyQualifiedClassName, _ -> new HashSet<>())
                .add(interfaceName);
    }

    public Set<String> findInterfaces(String fullyQualifiedClassName) {
        return this.interfaces.getOrDefault(fullyQualifiedClassName, Set.of());
    }

    public boolean isAssignableTo(String actualType, String expectedType) {
        return this.isAssignableTo(actualType, expectedType, new HashSet<>());
    }

    private boolean isAssignableTo(String actualType, String expectedType, Set<String> visitedTypes) {
        if (actualType.equals(expectedType)) {
            return true;
        }

        if (!visitedTypes.add(actualType)) {
            return false;
        }

        Optional<String> superClass = this.findSuperClass(actualType);

        if (superClass.isPresent() && this.isAssignableTo(superClass.get(), expectedType, visitedTypes)) {
            return true;
        }

        for (String interfaceName : this.findInterfaces(actualType)) {
            if (this.isAssignableTo(interfaceName, expectedType, visitedTypes)) {
                return true;
            }
        }

        return false;
    }

    public Set<String> findClassesBySimpleName(String simpleName) {
        Set<String> matchingClasses = new HashSet<>();

        for (String fullyQualifiedClassName : this.classes) {
            if (fullyQualifiedClassName.substring(fullyQualifiedClassName.lastIndexOf('.') + 1).equals(simpleName)) {
                matchingClasses.add(fullyQualifiedClassName);
            }
        }

        return matchingClasses;
    }
}
