package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedMethod;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedParameter;
import io.github.hossensyedriadh.ai_testing_agent.model.ExecutableTestCase;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestClass;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

class GeneratedTestClassValidatorTest {
    private GeneratedTestClassValidator validator;

    @BeforeEach
    void setUp() {
        this.validator = new GeneratedTestClassValidator();
    }

    @Test
    void shouldAcceptValidGeneratedTestClass() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.example; import org.junit.jupiter.api.Test; public class AccountServiceTest { private AccountService accountService; @Test void shouldGetAccount() { accountService.getAccount(1L); } }");

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldAcceptGeneratedTestClassWithoutPackageDeclarationWhenPackageIsEmpty() {
        GeneratedTestClass generatedTestClass = new GeneratedTestClass("TC-1", "AccountService", "", "AccountServiceTest",
                "import org.junit.jupiter.api.Test; public class AccountServiceTest { private AccountService accountService; @Test void shouldGetAccount() { accountService.getAccount(1L); } }",
                List.of(), List.of()
        );

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectNullGeneratedTestClass() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(null, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectNullSourceCode() {
        GeneratedTestClass generatedTestClass = new GeneratedTestClass("TC-1", "AccountService", "com.example",
                "AccountServiceTest", null, List.of(), List.of());

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectBlankSourceCode() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(" ");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectInvalidJavaSourceCode() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.example; public class AccountServiceTest {");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectPackageNameMismatch() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.other; import org.junit.jupiter.api.Test; public class AccountServiceTest { @Test void shouldGetAccount() {} }");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectMultipleTopLevelTypes() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.example; import org.junit.jupiter.api.Test; class Helper {} public class AccountServiceTest { @Test void shouldGetAccount() {} }");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectClassNameMismatch() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.example; import org.junit.jupiter.api.Test; public class CustomerServiceTest { @Test void shouldGetCustomer() {} }");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectClassWithoutTestMethod() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.example; public class AccountServiceTest { void shouldGetAccount() {} }");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectGeneratedTestClassWithoutTargetClassReference() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.example; import org.junit.jupiter.api.Test; public class AccountServiceTest { @Test void shouldGetAccount() {} }");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldAcceptGeneratedTestClassReferencingTargetThroughImport() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(
                """
                        package com.example;
                        
                        import org.junit.jupiter.api.Test;
                        import com.example.service.AccountService;
                        
                        public class AccountServiceTest {
                            private AccountService accountService;
                        
                            @Test
                            void shouldGetAccount() {
                                accountService.getAccount(1L);
                            }
                        }
                        """
        );

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectGeneratedTestClassWithoutTargetMethodReference() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(
                "package com.example; import org.junit.jupiter.api.Test; public class AccountServiceTest { private AccountService accountService; @Test void shouldGetAccount() {} }"
        );

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldAcceptGeneratedTestClassReferencingTargetMethod() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(
                """
                        package com.example;
                        
                        import org.junit.jupiter.api.Test;
                        
                        public class AccountServiceTest {
                            private AccountService accountService;
                        
                            @Test
                            void shouldGetAccount() {
                                accountService.getAccount(1L);
                            }
                        }
                        """
        );

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectInvalidTargetMethodSignature() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(
                "package com.example; import org.junit.jupiter.api.Test; public class AccountServiceTest { private AccountService accountService; @Test void shouldGetAccount() { accountService.getAccount(1L); } }"
        );

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectTargetMethodInvocationWithMissingArguments() {
        GeneratedTestClass generatedTestClass = createGeneratedTestClass(
                """
                        package com.example;
                        
                        import org.junit.jupiter.api.Test;
                        
                        public class AccountServiceTest {
                            private AccountService accountService;
                        
                            @Test
                            void shouldGetAccount() {
                                accountService.getAccount();
                            }
                        }
                        """
        );

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectTargetMethodInvocationWithExtraArguments() {
        GeneratedTestClass generatedTestClass = createGeneratedTestClass(
                """
                        package com.example;
                        
                        import org.junit.jupiter.api.Test;
                        
                        public class AccountServiceTest {
                            private AccountService accountService;
                        
                            @Test
                            void shouldGetAccount() {
                                accountService.getAccount(1L, 2L);
                            }
                        }
                        """
        );

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectStringArgumentForLongParameter() {
        this.assertArgumentRejected("\"ACC-001\"", this.createTargetMethod());
    }

    @Test
    void shouldRejectBooleanArgumentForLongParameter() {
        this.assertArgumentRejected("true", this.createTargetMethod());
    }

    @Test
    void shouldAcceptNullArgumentForLongParameter() {
        this.assertArgumentAccepted("null", this.createTargetMethod());
    }

    @Test
    void shouldAcceptUnknownVariableArgument() {
        this.assertArgumentAccepted("accountId", this.createTargetMethod());
    }

    @Test
    void shouldAcceptLongObjectCreationForLongParameter() {
        this.assertArgumentAccepted("new Long(1L)", this.createTargetMethod());
    }

    @Test
    void shouldRejectIntegerArgumentForLongWrapperParameter() {
        this.assertArgumentRejected("1", this.createTargetMethod());
    }

    @Test
    void shouldAcceptIntegerArgumentForPrimitiveLongParameter() {
        AnalyzedMethod targetMethod = this.createTargetMethod("long");

        this.assertArgumentAccepted("1", targetMethod);
    }

    @Test
    void shouldAcceptLongArgumentForPrimitiveLongParameter() {
        AnalyzedMethod targetMethod = this.createTargetMethod("long");

        this.assertArgumentAccepted("1L", targetMethod);
    }

    @Test
    void shouldRejectTargetMethodNameMismatch() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createGeneratedTestClass(this.createTestSource("accountService.getAccount(1L);")), this.createTestCase("findAccount(Long)"),
                this.createTargetMethod()));
    }

    @Test
    void shouldRejectTargetMethodParameterCountMismatch() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createGeneratedTestClass(this.createTestSource("accountService.getAccount(1L);")),
                this.createTestCase("getAccount(Long, String)"), this.createTargetMethod()));
    }

    @Test
    void shouldRejectTargetMethodParameterTypeMismatch() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createGeneratedTestClass(this.createTestSource("accountService.getAccount(1L);")),
                this.createTestCase("getAccount(String)"), this.createTargetMethod()));
    }

    @Test
    void shouldAcceptFullyQualifiedParameterType() {
        Assertions.assertDoesNotThrow(() -> this.validator.validate(this.createGeneratedTestClass(this.createTestSource("accountService.getAccount(1L);")),
                this.createTestCase("getAccount(java.lang.Long)"), this.createTargetMethod()));
    }

    @Test
    void shouldAcceptDuplicateParameterTypes() {
        AnalyzedMethod targetMethod = this.createTargetMethodWithParameters("getAccount", "Long", "Long");

        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(this.createTestSource("accountService.getAccount(null, null);"));

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long, Long)"), targetMethod));
    }

    @Test
    void shouldAcceptNestedGenericParameterTypes() {
        AnalyzedMethod targetMethod = this.createTargetMethodWithParameters("findAccounts", "Map<String, List<Long>>");

        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(this.createTestSource("accountService.findAccounts(null);"));

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass,
                this.createTestCase("findAccounts(java.util.Map<java.lang.String, java.util.List<java.lang.Long>>)"), targetMethod));
    }

    private AnalyzedMethod createTargetMethodWithParameters(String methodName, String... parameterTypes) {
        List<AnalyzedParameter> parameters = java.util.Arrays.stream(parameterTypes)
                .map(parameterType -> new AnalyzedParameter("parameter", parameterType, null, List.of(), List.of()))
                .toList();

        return new AnalyzedMethod(methodName, "Account", List.of("public"), List.of(), List.of(),
                parameters, "", List.of(), null, null);
    }

    private void assertArgumentAccepted(String argument, AnalyzedMethod targetMethod) {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(
                this.createTestSource("accountService.getAccount(" + argument + ");")
        );

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase(targetMethod), targetMethod));
    }

    private void assertArgumentRejected(String argument, AnalyzedMethod targetMethod) {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(
                this.createTestSource("accountService.getAccount(" + argument + ");")
        );

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase(targetMethod), targetMethod));
    }

    private String createTestSource(String invocation) {
        return """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    @Test
                    void shouldGetAccount() {
                        %s
                    }
                }
                """.formatted(invocation);
    }

    private ExecutableTestCase createTestCase(AnalyzedMethod targetMethod) {
        String parameterTypes = String.join(", ", targetMethod.parameters().stream()
                .map(parameter -> parameter.resolvedType() != null && !parameter.resolvedType().isBlank()
                        ? parameter.resolvedType()
                        : parameter.type())
                .toList());

        return this.createTestCase(targetMethod.name() + "(" + parameterTypes + ")");
    }

    private ExecutableTestCase createTestCase(String targetMethodSignature) {
        return new ExecutableTestCase("TC-1", "shouldGetAccount", "AccountService", targetMethodSignature,
                "UNIT", "Should retrieve an account", "HIGH",
                List.of("An account exists"), List.of("accountRepository"),
                List.of("Invoke getAccount using accountId"),
                "The account should be returned", List.of("AC-1"));
    }

    private AnalyzedMethod createTargetMethod() {
        return this.createTargetMethod("Long");
    }

    private AnalyzedMethod createTargetMethod(String parameterType) {
        AnalyzedParameter parameter = new AnalyzedParameter("accountId", parameterType, null, List.of(), List.of());

        return new AnalyzedMethod("getAccount", "Account", List.of("public"), List.of(), List.of(), List.of(parameter), "", List.of(), null, null);
    }

    private GeneratedTestClass createGeneratedTestClass(String sourceCode) {
        return new GeneratedTestClass("TC-1", "AccountService", "com.example", "AccountServiceTest", sourceCode, List.of(), List.of());
    }
}
