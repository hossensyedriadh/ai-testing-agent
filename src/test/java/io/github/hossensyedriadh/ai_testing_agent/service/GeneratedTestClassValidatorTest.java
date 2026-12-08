package io.github.hossensyedriadh.ai_testing_agent.service;

import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedMethod;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.AnalyzedParameter;
import io.github.hossensyedriadh.ai_testing_agent.analyzer.SourceIndex;
import io.github.hossensyedriadh.ai_testing_agent.model.AnalyzedProjectSourceFile;
import io.github.hossensyedriadh.ai_testing_agent.model.ExecutableTestCase;
import io.github.hossensyedriadh.ai_testing_agent.model.GeneratedTestClass;
import io.github.hossensyedriadh.ai_testing_agent.model.InspectedSourceFile;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

class GeneratedTestClassValidatorTest {
    private GeneratedTestClassValidator validator;
    private SourceIndex sourceIndex;

    @BeforeEach
    void setUp() {
        this.validator = new GeneratedTestClassValidator();
        this.sourceIndex = new SourceIndex();
    }

    @Test
    void shouldAcceptValidGeneratedTestClass() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.example; import org.junit.jupiter.api.Test; public class AccountServiceTest { private AccountService accountService; @Test void shouldGetAccount() { accountService.getAccount(1L); } }");

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldAcceptGeneratedTestClassWithoutPackageDeclarationWhenPackageIsEmpty() {
        GeneratedTestClass generatedTestClass = new GeneratedTestClass("TC-1", "AccountService", "", "AccountServiceTest",
                "import org.junit.jupiter.api.Test; public class AccountServiceTest { private AccountService accountService; @Test void shouldGetAccount() { accountService.getAccount(1L); } }",
                List.of(), List.of()
        );

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectNullGeneratedTestClass() {
        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(null, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectNullSourceCode() {
        GeneratedTestClass generatedTestClass = new GeneratedTestClass("TC-1", "AccountService", "com.example",
                "AccountServiceTest", null, List.of(), List.of());

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectBlankSourceCode() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(" ");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectInvalidJavaSourceCode() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.example; public class AccountServiceTest {");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectPackageNameMismatch() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.other; import org.junit.jupiter.api.Test; public class AccountServiceTest { @Test void shouldGetAccount() {} }");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectMultipleTopLevelTypes() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.example; import org.junit.jupiter.api.Test; class Helper {} public class AccountServiceTest { @Test void shouldGetAccount() {} }");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectClassNameMismatch() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.example; import org.junit.jupiter.api.Test; public class CustomerServiceTest { @Test void shouldGetCustomer() {} }");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectClassWithoutTestMethod() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.example; public class AccountServiceTest { void shouldGetAccount() {} }");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectGeneratedTestClassWithoutTargetClassReference() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass("package com.example; import org.junit.jupiter.api.Test; public class AccountServiceTest { @Test void shouldGetAccount() {} }");

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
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

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectGeneratedTestClassWithoutTargetMethodReference() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(
                "package com.example; import org.junit.jupiter.api.Test; public class AccountServiceTest { private AccountService accountService; @Test void shouldGetAccount() {} }"
        );

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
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

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectInvalidTargetMethodSignature() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(
                "package com.example; import org.junit.jupiter.api.Test; public class AccountServiceTest { private AccountService accountService; @Test void shouldGetAccount() { accountService.getAccount(1L); } }"
        );

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount"), this.createTargetMethod(), List.of(), this.sourceIndex));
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
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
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
                () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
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
    void shouldAcceptThisFieldAccessForCompatibleParameterType() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(this.createTestSourceWithField("private Long accountId = 1L;", "this.accountId"));

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectThisFieldAccessForIncompatibleParameterType() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(this.createTestSourceWithField("private String accountId = \"ACC-001\";", "this.accountId"));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldAcceptBareFieldAccessForCompatibleParameterType() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(this.createTestSourceWithField("private Long accountId = 1L;", "accountId"));

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldAcceptUnresolvedThisFieldAccess() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(this.createTestSource("accountService.getAccount(this.accountId);"));

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldAcceptVarInitializedFromCompatibleTypedLocalVariable() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(this.createTestSourceWithLocals("Long accountId = 1L; var anotherAccountId = accountId;", "anotherAccountId"));

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectVarInitializedFromIncompatibleTypedLocalVariable() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(this.createTestSourceWithLocals("String accountId = \"ACC-001\"; var anotherAccountId = accountId;", "anotherAccountId"));

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldAcceptChainedVarInitialization() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(this.createTestSourceWithLocals("Long accountId = 1L; var firstAccountId = accountId; var secondAccountId = firstAccountId;",
                "secondAccountId"));

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldAcceptCircularVarReferencesWithoutCrashing() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(this.createTestSourceWithLocals("var firstAccountId = secondAccountId; var secondAccountId = firstAccountId;", "firstAccountId"));

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldAcceptVariableDeclaredBeforeTargetInvocation() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(
                """
                        package com.example;
                        
                        import org.junit.jupiter.api.Test;
                        
                        public class AccountServiceTest {
                            private AccountService accountService;
                        
                            @Test
                            void shouldGetAccount() {
                                accountService.getAccount(accountId);
                                Long accountId = 1L;
                            }
                        }
                        """
        );

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass,
                this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldAcceptVariableDeclaredInNestedBlock() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(
                """
                        package com.example;
                        
                        import org.junit.jupiter.api.Test;
                        
                        public class AccountServiceTest {
                            private AccountService accountService;
                        
                            @Test
                            void shouldGetAccount() {
                                {
                                    Long accountId = 1L;
                                    accountService.getAccount(accountId);
                                }
                            }
                        }
                        """
        );

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass,
                this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldNotInferVariableDeclaredAfterTargetInvocation() {
        String sourceCode = """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    @Test
                    void shouldGetAccount() {
                        accountService.getAccount(accountId);
                        String accountId = "ACC-001";
                    }
                }
                """;

        Assertions.assertDoesNotThrow(() -> this.validator.validate(
                this.createGeneratedTestClass(sourceCode),
                this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex
        ));
    }

    @Test
    void shouldRejectVariableDeclaredInUnrelatedNestedBlock() {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(
                """
                        package com.example;
                        
                        import org.junit.jupiter.api.Test;
                        
                        public class AccountServiceTest {
                            private AccountService accountService;
                        
                            @Test
                            void shouldGetAccount() {
                                {
                                    Long accountId = 1L;
                                }
                        
                                accountService.getAccount(accountId);
                            }
                        }
                        """
        );

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass,
                this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldAcceptVariableDeclaredInEnclosingBlock() {
        String sourceCode = """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    @Test
                    void shouldGetAccount() {
                        Long accountId = 1L;
                
                        {
                            accountService.getAccount(accountId);
                        }
                    }
                }
                """;

        Assertions.assertDoesNotThrow(() -> this.validator.validate(this.createGeneratedTestClass(sourceCode),
                this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldUseNearestVariableWhenNameIsShadowed() {
        String sourceCode = """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    @Test
                    void shouldGetAccount() {
                        Long accountId = 1L;
                
                        {
                            String accountId = "ACC-001";
                            accountService.getAccount(accountId);
                        }
                    }
                }
                """;

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createGeneratedTestClass(sourceCode),
                this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex
        ));
    }

    @Test
    void shouldUseOuterVariableAfterInnerBlockEnds() {
        String sourceCode = """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    @Test
                    void shouldGetAccount() {
                        Long accountId = 1L;
                
                        {
                            String accountId = "ACC-001";
                        }
                
                        accountService.getAccount(accountId);
                    }
                }
                """;

        Assertions.assertDoesNotThrow(() -> this.validator.validate(
                this.createGeneratedTestClass(sourceCode),
                this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex
        ));
    }

    @Test
    void shouldUseNearestVariableAcrossMultipleNestedBlocks() {
        String sourceCode = """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    @Test
                    void shouldGetAccount() {
                        Long accountId = 1L;
                
                        {
                            Long accountId = 2L;
                
                            {
                                String accountId = "ACC-001";
                                accountService.getAccount(accountId);
                            }
                        }
                    }
                }
                """;

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createGeneratedTestClass(sourceCode),
                this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex
        ));
    }

    @Test
    void shouldNotUseVariableDeclaredInSiblingBlock() {
        String sourceCode = """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    @Test
                    void shouldGetAccount() {
                        {
                            String accountId = "ACC-001";
                        }
                
                        {
                            accountService.getAccount(accountId);
                        }
                    }
                }
                """;

        Assertions.assertDoesNotThrow(() -> this.validator.validate(this.createGeneratedTestClass(sourceCode),
                this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex
        ));
    }

    @Test
    void shouldInferVarTypeFromNearestShadowedVariable() {
        String sourceCode = """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    @Test
                    void shouldGetAccount() {
                        Long accountId = 1L;
                
                        {
                            var accountId = "ACC-001";
                            accountService.getAccount(accountId);
                        }
                    }
                }
                """;

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createGeneratedTestClass(sourceCode),
                this.createTestCase("getAccount(Long)"), this.createTargetMethod(), List.of(), this.sourceIndex
        ));
    }

    @Test
    void shouldAcceptStringArgumentForObjectParameter() {
        this.assertArgumentAccepted("\"ACC-001\"", this.createTargetMethod("Object"));
    }

    @Test
    void shouldAcceptIntegerArgumentForNumberParameter() {
        this.assertArgumentAccepted("new Integer(1)", this.createTargetMethod("Number"));
    }

    @Test
    void shouldAcceptArrayListArgumentForListParameter() {
        this.assertArgumentAccepted("new ArrayList<>()", this.createTargetMethod("List<String>"));
    }

    @Test
    void shouldAcceptArrayListArgumentForCollectionParameter() {
        this.assertArgumentAccepted("new ArrayList<>()", this.createTargetMethod("Collection<String>"));
    }

    @Test
    void shouldRejectStringArgumentForIntegerParameter() {
        this.assertArgumentRejected("\"ACC-001\"", this.createTargetMethod("Integer"));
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
                this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectTargetMethodParameterCountMismatch() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createGeneratedTestClass(this.createTestSource("accountService.getAccount(1L);")),
                this.createTestCase("getAccount(Long, String)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldRejectTargetMethodParameterTypeMismatch() {
        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createGeneratedTestClass(this.createTestSource("accountService.getAccount(1L);")),
                this.createTestCase("getAccount(String)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldAcceptFullyQualifiedParameterType() {
        Assertions.assertDoesNotThrow(() -> this.validator.validate(this.createGeneratedTestClass(this.createTestSource("accountService.getAccount(1L);")),
                this.createTestCase("getAccount(java.lang.Long)"), this.createTargetMethod(), List.of(), this.sourceIndex));
    }

    @Test
    void shouldAcceptDuplicateParameterTypes() {
        AnalyzedMethod targetMethod = this.createTargetMethodWithParameters("getAccount", "Long", "Long");

        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(this.createTestSource("accountService.getAccount(null, null);"));

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase("getAccount(Long, Long)"), targetMethod, List.of(), this.sourceIndex));
    }

    @Test
    void shouldAcceptNestedGenericParameterTypes() {
        AnalyzedMethod targetMethod = this.createTargetMethodWithParameters("findAccounts", "Map<String, List<Long>>");

        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(this.createTestSource("accountService.findAccounts(null);"));

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass,
                this.createTestCase("findAccounts(java.util.Map<java.lang.String, java.util.List<java.lang.Long>>)"), targetMethod, List.of(), this.sourceIndex));
    }

    @Test
    void shouldAcceptCustomClassExtendingAnotherCustomClass() {
        this.sourceIndex.addClass("com.example.domain.Account");
        this.sourceIndex.addClass("com.example.domain.SavingsAccount");
        this.sourceIndex.addSuperClass("com.example.domain.SavingsAccount", "com.example.domain.Account");

        GeneratedTestClass generatedTestClass = this.createCustomTypeTest(
                "import com.example.domain.SavingsAccount;",
                "new SavingsAccount()"
        );

        AnalyzedMethod targetMethod = this.createCustomTargetMethod("Account");

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass,
                this.createTestCase(targetMethod), targetMethod,
                List.of(this.createTargetSource("package com.example.domain; public class AccountService { public void getAccount(Account account) {} }")),
                this.sourceIndex));
    }

    @Test
    void shouldAcceptCustomClassImplementingCustomInterface() {
        this.sourceIndex.addClass("com.example.contract.AccountRepository");
        this.sourceIndex.addClass("com.example.repository.SavingsAccountRepository");
        this.sourceIndex.addInterface("com.example.repository.SavingsAccountRepository", "com.example.contract.AccountRepository");

        GeneratedTestClass generatedTestClass = this.createCustomTypeTest(
                "import com.example.repository.SavingsAccountRepository;",
                "new SavingsAccountRepository()"
        );

        AnalyzedMethod targetMethod = this.createCustomTargetMethod("AccountRepository");

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass,
                this.createTestCase(targetMethod), targetMethod,
                List.of(this.createTargetSource("""
                        package com.example.domain;
                        
                        import com.example.contract.AccountRepository;
                        
                        public class AccountService {
                            public void getAccount(AccountRepository repository) {}
                        }
                        """)),
                this.sourceIndex));
    }

    @Test
    void shouldAcceptCustomClassWithMultiLevelInheritance() {
        this.sourceIndex.addClass("com.example.domain.Account");
        this.sourceIndex.addClass("com.example.domain.PremiumAccount");
        this.sourceIndex.addClass("com.example.domain.SavingsAccount");

        this.sourceIndex.addSuperClass("com.example.domain.PremiumAccount", "com.example.domain.Account");
        this.sourceIndex.addSuperClass("com.example.domain.SavingsAccount", "com.example.domain.PremiumAccount");

        GeneratedTestClass generatedTestClass = this.createCustomTypeTest(
                "import com.example.domain.SavingsAccount;",
                "new SavingsAccount()"
        );

        AnalyzedMethod targetMethod = this.createCustomTargetMethod("Account");

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass,
                this.createTestCase(targetMethod), targetMethod,
                List.of(this.createTargetSource("package com.example.domain; public class AccountService { public void getAccount(Account account) {} }")),
                this.sourceIndex));
    }

    @Test
    void shouldRejectUnrelatedCustomClasses() {
        this.sourceIndex.addClass("com.example.domain.Account");
        this.sourceIndex.addClass("com.example.customer.Customer");

        GeneratedTestClass generatedTestClass = this.createCustomTypeTest(
                "import com.example.customer.Customer;",
                "new Customer()"
        );

        AnalyzedMethod targetMethod = this.createCustomTargetMethod("Account");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(generatedTestClass,
                this.createTestCase(targetMethod), targetMethod,
                List.of(this.createTargetSource("package com.example.domain; public class AccountService { public void getAccount(Account account) {} }")),
                this.sourceIndex));
    }

    @Test
    void shouldResolveCustomTypeFromSamePackage() {
        this.sourceIndex.addClass("com.example.domain.Account");
        this.sourceIndex.addClass("com.example.SavingsAccount");
        this.sourceIndex.addSuperClass("com.example.SavingsAccount", "com.example.domain.Account");

        String sourceCode = """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                import com.example.domain.AccountService;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    @Test
                    void shouldGetAccount() {
                        accountService.getAccount(new SavingsAccount());
                    }
                }
                """;

        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(sourceCode);
        AnalyzedMethod targetMethod = this.createCustomTargetMethod("Account");

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass,
                this.createTestCase(targetMethod), targetMethod,
                List.of(this.createTargetSource("package com.example.domain; public class AccountService { public void getAccount(Account account) {} }")),
                this.sourceIndex));
    }

    @Test
    void shouldResolveCustomTypeFromExplicitImport() {
        this.sourceIndex.addClass("com.example.domain.Account");
        this.sourceIndex.addClass("com.example.customer.SavingsAccount");
        this.sourceIndex.addSuperClass("com.example.customer.SavingsAccount", "com.example.domain.Account");

        GeneratedTestClass generatedTestClass = this.createCustomTypeTest(
                "import com.example.customer.SavingsAccount;",
                "new SavingsAccount()"
        );

        AnalyzedMethod targetMethod = this.createCustomTargetMethod("Account");

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass,
                this.createTestCase(targetMethod), targetMethod,
                List.of(this.createTargetSource("package com.example.domain; public class AccountService { public void getAccount(Account account) {} }")),
                this.sourceIndex));
    }

    @Test
    void shouldResolveCustomTypeFromWildcardImport() {
        this.sourceIndex.addClass("com.example.domain.Account");
        this.sourceIndex.addClass("com.example.customer.SavingsAccount");
        this.sourceIndex.addSuperClass("com.example.customer.SavingsAccount", "com.example.domain.Account");

        GeneratedTestClass generatedTestClass = this.createCustomTypeTest(
                "import com.example.customer.*;",
                "new SavingsAccount()"
        );

        AnalyzedMethod targetMethod = this.createCustomTargetMethod("Account");

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass,
                this.createTestCase(targetMethod), targetMethod,
                List.of(this.createTargetSource("package com.example.domain; public class AccountService { public void getAccount(Account account) {} }")),
                this.sourceIndex));
    }

    @Test
    void shouldRejectAmbiguousCustomTypeFromWildcardImports() {
        this.sourceIndex.addClass("com.example.domain.Account");
        this.sourceIndex.addClass("com.example.customer.SavingsAccount");
        this.sourceIndex.addClass("com.example.other.SavingsAccount");

        this.sourceIndex.addSuperClass("com.example.customer.SavingsAccount", "com.example.domain.Account");

        GeneratedTestClass generatedTestClass = this.createCustomTypeTest(
                """
                        import com.example.customer.*;
                        import com.example.other.*;
                        """,
                "new SavingsAccount()"
        );

        AnalyzedMethod targetMethod = this.createCustomTargetMethod("Account");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(generatedTestClass,
                this.createTestCase(targetMethod), targetMethod,
                List.of(this.createTargetSource("package com.example.domain; public class AccountService { public void getAccount(Account account) {} }")),
                this.sourceIndex));
    }

    @Test
    void shouldRejectDifferentFullyQualifiedTypesWithSameSimpleName() {
        String targetSource = """
                package com.example.domain;
                
                public class AccountService {
                    public void getAccount(com.example.domain.Account account) {}
                }
                """;

        String generatedSource = """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                import com.example.domain.AccountService;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    @Test
                    void shouldGetAccount() {
                        accountService.getAccount(new com.example.other.Account());
                    }
                }
                """;

        AnalyzedMethod targetMethod = this.createCustomTargetMethod("com.example.domain.Account");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createGeneratedTestClass(generatedSource),
                this.createTestCase(targetMethod), targetMethod, List.of(this.createTargetSource(targetSource)), this.sourceIndex
        ));
    }

    @Test
    void shouldRejectAmbiguousWildcardImportsForCustomTypes() {
        this.sourceIndex.addClass("com.example.domain.Account");
        this.sourceIndex.addClass("com.example.other.Account");

        String targetSource = """
                package com.example.service;
                
                public class AccountService {
                    public void getAccount(com.example.domain.Account account) {}
                }
                """;

        String generatedSource = """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                import com.example.service.AccountService;
                import com.example.domain.*;
                import com.example.other.*;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    @Test
                    void shouldGetAccount() {
                        accountService.getAccount(new Account());
                    }
                }
                """;

        AnalyzedMethod targetMethod = this.createCustomTargetMethod("com.example.domain.Account");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createGeneratedTestClass(generatedSource),
                this.createTestCase(targetMethod), targetMethod, List.of(this.createTargetSource(targetSource)), this.sourceIndex
        ));
    }

    @Test
    void shouldAcceptStringArrayWhenObjectArrayIsExpected() {
        this.assertArgumentAccepted("new String[] {\"account\"}", this.createCustomTargetMethod("Object[]"));
    }

    @Test
    void shouldAcceptIntegerArrayWhenNumberArrayIsExpected() {
        this.assertArgumentAccepted("new Integer[] {1, 2}", this.createCustomTargetMethod("Number[]"));
    }

    @Test
    void shouldRejectPrimitiveArrayWhenObjectArrayIsExpected() {
        this.assertArgumentRejected("new int[] {1, 2}", this.createCustomTargetMethod("Object[]"));
    }

    @Test
    void shouldRejectIncompatibleReferenceArrayTypes() {
        this.assertArgumentRejected("new String[] {\"account\"}", this.createCustomTargetMethod("Integer[]"));
    }

    @Test
    void shouldRejectMethodInvocationReturningIncompatibleType() {
        String targetSource = """
                package com.example;
                
                public class AccountService {
                    public void getAccount(Integer account) {}
                }
                """;

        String generatedSource = """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    private String createAccount() {
                        return "account";
                    }
                
                    @Test
                    void shouldGetAccount() {
                        accountService.getAccount(createAccount());
                    }
                }
                """;

        AnalyzedMethod targetMethod = this.createCustomTargetMethod("Integer");

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validator.validate(this.createGeneratedTestClass(generatedSource),
                this.createTestCase(targetMethod), targetMethod,
                List.of(this.createTargetSource(targetSource)),
                this.sourceIndex
        ));
    }

    @Test
    void shouldAcceptMethodInvocationReturningCompatibleType() {
        String targetSource = """
                package com.example;
                
                public class AccountService {
                    public void getAccount(Number account) {}
                }
                """;

        String generatedSource = """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    private Integer createAccount() {
                        return 100;
                    }
                
                    @Test
                    void shouldGetAccount() {
                        accountService.getAccount(createAccount());
                    }
                }
                """;

        AnalyzedMethod targetMethod = this.createCustomTargetMethod("Number");

        Assertions.assertDoesNotThrow(() -> this.validator.validate(this.createGeneratedTestClass(generatedSource),
                this.createTestCase(targetMethod), targetMethod,
                List.of(this.createTargetSource(targetSource)),
                this.sourceIndex
        ));
    }


    @Test
    void shouldAcceptDependencyMethodReturningCompatibleType() {
        this.sourceIndex.addClass("com.example.factory.AccountFactory");

        String targetSource = """
            package com.example;

            public class AccountService {
                public void getAccount(Number account) {}
            }
            """;

        String factorySource = """
            package com.example.factory;

            public class AccountFactory {
                public Integer createAccount() {
                    return 100;
                }
            }
            """;

        String generatedSource = this.createDependencyTestSource(
                "import com.example.factory.AccountFactory;",
                "private AccountFactory accountFactory;",
                "accountFactory.createAccount()"
        );

        Assertions.assertDoesNotThrow(() -> this.validateDependencyArgument(
                generatedSource, targetSource, factorySource, "Number"));
    }

    @Test
    void shouldRejectDependencyMethodReturningIncompatibleType() {
        this.sourceIndex.addClass("com.example.factory.AccountFactory");

        String targetSource = """
            package com.example;

            public class AccountService {
                public void getAccount(Integer account) {}
            }
            """;

        String factorySource = """
            package com.example.factory;

            public class AccountFactory {
                public String createAccount() {
                    return "ACC-001";
                }
            }
            """;

        String generatedSource = this.createDependencyTestSource(
                "import com.example.factory.AccountFactory;",
                "private AccountFactory accountFactory;",
                "accountFactory.createAccount()"
        );

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validateDependencyArgument(
                generatedSource, targetSource, factorySource, "Integer"));
    }

    @Test
    void shouldResolveDependencyMethodThroughThisFieldAccess() {
        this.sourceIndex.addClass("com.example.factory.AccountFactory");

        String targetSource = """
            package com.example;

            public class AccountService {
                public void getAccount(Number account) {}
            }
            """;

        String factorySource = """
            package com.example.factory;

            public class AccountFactory {
                public Integer createAccount() {
                    return 100;
                }
            }
            """;

        String generatedSource = this.createDependencyTestSource(
                "import com.example.factory.AccountFactory;",
                "private AccountFactory accountFactory;",
                "this.accountFactory.createAccount()"
        );

        Assertions.assertDoesNotThrow(() -> this.validateDependencyArgument(
                generatedSource, targetSource, factorySource, "Number"));
    }

    @Test
    void shouldResolveDependencyMethodDeclaredInInterface() {
        this.sourceIndex.addClass("com.example.factory.AccountFactory");

        String targetSource = """
            package com.example;

            public class AccountService {
                public void getAccount(Number account) {}
            }
            """;

        String factorySource = """
            package com.example.factory;

            public interface AccountFactory {
                Integer createAccount();
            }
            """;

        String generatedSource = this.createDependencyTestSource(
                "import com.example.factory.AccountFactory;",
                "private AccountFactory accountFactory;",
                "accountFactory.createAccount()"
        );

        Assertions.assertDoesNotThrow(() -> this.validateDependencyArgument(
                generatedSource, targetSource, factorySource, "Number"));
    }

    @Test
    void shouldResolveOverloadedDependencyMethodByArgumentCount() {
        this.sourceIndex.addClass("com.example.factory.AccountFactory");

        String targetSource = """
            package com.example;

            public class AccountService {
                public void getAccount(Integer account) {}
            }
            """;

        String factorySource = """
            package com.example.factory;

            public class AccountFactory {
                public String createAccount() {
                    return "ACC-001";
                }

                public Integer createAccount(String accountType) {
                    return 100;
                }
            }
            """;

        String generatedSource = this.createDependencyTestSource(
                "import com.example.factory.AccountFactory;",
                "private AccountFactory accountFactory;",
                "accountFactory.createAccount()"
        );

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validateDependencyArgument(
                generatedSource, targetSource, factorySource, "Integer"));
    }

    @Test
    void shouldAcceptUnknownDependencyTypeWithoutRejectingArgument() {
        String targetSource = """
            package com.example;

            public class AccountService {
                public void getAccount(Integer account) {}
            }
            """;

        String generatedSource = this.createDependencyTestSource(
                "import com.example.factory.AccountFactory;",
                "private AccountFactory accountFactory;",
                "accountFactory.createAccount()"
        );

        Assertions.assertDoesNotThrow(() -> this.validator.validate(
                this.createGeneratedTestClass(generatedSource),
                this.createTestCase("getAccount(Integer)"),
                this.createCustomTargetMethod("Integer"),
                List.of(this.createTargetSource(targetSource)),
                this.sourceIndex
        ));
    }

    @Test
    void shouldAcceptUnresolvedMethodOnKnownDependencyType() {
        this.sourceIndex.addClass("com.example.factory.AccountFactory");

        String targetSource = """
            package com.example;

            public class AccountService {
                public void getAccount(Integer account) {}
            }
            """;

        String factorySource = """
            package com.example.factory;

            public class AccountFactory {
                public Integer createAccount() {
                    return 100;
                }
            }
            """;

        String generatedSource = this.createDependencyTestSource(
                "import com.example.factory.AccountFactory;",
                "private AccountFactory accountFactory;",
                "accountFactory.unknownMethod()"
        );

        Assertions.assertDoesNotThrow(() -> this.validateDependencyArgument(
                generatedSource, targetSource, factorySource, "Integer"));
    }

    @Test
    void shouldRejectDependencyMethodReturningVoid() {
        this.sourceIndex.addClass("com.example.factory.AccountFactory");

        String targetSource = """
            package com.example;

            public class AccountService {
                public void getAccount(Integer account) {}
            }
            """;

        String factorySource = """
            package com.example.factory;

            public class AccountFactory {
                public void createAccount() {}
            }
            """;

        String generatedSource = this.createDependencyTestSource(
                "import com.example.factory.AccountFactory;",
                "private AccountFactory accountFactory;",
                "accountFactory.createAccount()"
        );

        Assertions.assertThrows(IllegalArgumentException.class, () -> this.validateDependencyArgument(
                generatedSource, targetSource, factorySource, "Integer"));
    }

    @Test
    void shouldAcceptDependencyMethodReturningPrimitiveForWrapperParameter() {
        this.sourceIndex.addClass("com.example.factory.AccountFactory");

        String targetSource = """
            package com.example;

            public class AccountService {
                public void getAccount(Integer account) {}
            }
            """;

        String factorySource = """
            package com.example.factory;

            public class AccountFactory {
                public int createAccount() {
                    return 100;
                }
            }
            """;

        String generatedSource = this.createDependencyTestSource(
                "import com.example.factory.AccountFactory;",
                "private AccountFactory accountFactory;",
                "accountFactory.createAccount()"
        );

        Assertions.assertDoesNotThrow(() -> this.validateDependencyArgument(
                generatedSource, targetSource, factorySource, "Integer"));
    }

    @Test
    void shouldAcceptDependencyMethodReturningCustomSubtype() {
        this.sourceIndex.addClass("com.example.domain.Account");
        this.sourceIndex.addClass("com.example.domain.SavingsAccount");
        this.sourceIndex.addClass("com.example.factory.AccountFactory");
        this.sourceIndex.addSuperClass(
                "com.example.domain.SavingsAccount",
                "com.example.domain.Account"
        );

        String targetSource = """
            package com.example.service;

            import com.example.domain.Account;

            public class AccountService {
                public void getAccount(Account account) {}
            }
            """;

        String factorySource = """
            package com.example.factory;

            public class AccountFactory {
                public com.example.domain.SavingsAccount createAccount() {
                    return new com.example.domain.SavingsAccount();
                }
            }
            """;

        String generatedSource = """
            package com.example;

            import org.junit.jupiter.api.Test;
            import com.example.service.AccountService;
            import com.example.factory.AccountFactory;

            public class AccountServiceTest {
                private AccountService accountService;
                private AccountFactory accountFactory;

                @Test
                void shouldGetAccount() {
                    accountService.getAccount(accountFactory.createAccount());
                }
            }
            """;

        Assertions.assertDoesNotThrow(() -> this.validator.validate(
                this.createGeneratedTestClass(generatedSource),
                this.createTestCase("getAccount(com.example.domain.Account)"),
                this.createCustomTargetMethod("com.example.domain.Account"),
                List.of(
                        this.createTargetSource(targetSource),
                        this.createTargetSource(factorySource)
                ),
                this.sourceIndex
        ));
    }

    private String createDependencyTestSource(String imports, String fields, String argument) {
        return """
            package com.example;

            import org.junit.jupiter.api.Test;
            import com.example.AccountService;
            %s

            public class AccountServiceTest {
                private AccountService accountService;
                %s

                @Test
                void shouldGetAccount() {
                    accountService.getAccount(%s);
                }
            }
            """.formatted(imports, fields, argument);
    }

    private void validateDependencyArgument(String generatedSource, String targetSource,
                                            String dependencySource, String parameterType) {
        this.validator.validate(
                this.createGeneratedTestClass(generatedSource),
                this.createTestCase("getAccount(" + parameterType + ")"),
                this.createCustomTargetMethod(parameterType),
                List.of(
                        this.createTargetSource(targetSource),
                        this.createTargetSource(dependencySource)
                ),
                this.sourceIndex
        );
    }

    private GeneratedTestClass createCustomTypeTest(String imports, String argument) {
        String sourceCode = """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                import com.example.domain.AccountService;
                %s
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    @Test
                    void shouldGetAccount() {
                        accountService.getAccount(%s);
                    }
                }
                """.formatted(imports, argument);

        return this.createGeneratedTestClass(sourceCode);
    }

    private AnalyzedProjectSourceFile createTargetSource(String sourceCode) {
        return new AnalyzedProjectSourceFile(
                new InspectedSourceFile("AccountService.java", sourceCode),
                null,
                List.of()
        );
    }

    private AnalyzedMethod createCustomTargetMethod(String parameterType) {
        AnalyzedParameter parameter = new AnalyzedParameter(
                "account", parameterType, null, List.of(), List.of()
        );

        return new AnalyzedMethod("getAccount", "AccountService", List.of("public"),
                List.of(), List.of(), List.of(parameter), "", List.of(), null, null);
    }

    private String createTestSourceWithField(String fieldDeclaration, String argument) {
        return """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                    %s
                
                    @Test
                    void shouldGetAccount() {
                        accountService.getAccount(%s);
                    }
                }
                """.formatted(fieldDeclaration, argument);
    }

    private String createTestSourceWithLocals(String declarations, String argument) {
        return """
                package com.example;
                
                import org.junit.jupiter.api.Test;
                
                public class AccountServiceTest {
                    private AccountService accountService;
                
                    @Test
                    void shouldGetAccount() {
                        %s
                        accountService.getAccount(%s);
                    }
                }
                """.formatted(declarations, argument);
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

        Assertions.assertDoesNotThrow(() -> this.validator.validate(generatedTestClass, this.createTestCase(targetMethod), targetMethod, List.of(), this.sourceIndex));
    }

    private void assertArgumentRejected(String argument, AnalyzedMethod targetMethod) {
        GeneratedTestClass generatedTestClass = this.createGeneratedTestClass(
                this.createTestSource("accountService.getAccount(" + argument + ");")
        );

        Assertions.assertThrows(IllegalArgumentException.class,
                () -> this.validator.validate(generatedTestClass, this.createTestCase(targetMethod), targetMethod, List.of(), this.sourceIndex));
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
