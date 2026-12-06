package io.github.hossensyedriadh.ai_testing_agent.analyzer;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

public class SourceCodeAnalyzerTest {
    private final SourceCodeAnalyzer sourceCodeAnalyzer = new SourceCodeAnalyzer();

    @Test
    void shouldInstantiateAnalyzer() {
        Assertions.assertNotNull(this.sourceCodeAnalyzer);
    }

    @Test
    void shouldResolveConstructorParameterType() {
        String sourceCode = """
                package com.example.account;
                
                class AccountRepository {
                }
                
                class AccountService {
                    AccountService(AccountRepository accountRepository) {
                    }
                }
                """;

        SourceIndex sourceIndex = new SourceIndex();
        sourceIndex.addClass("com.example.account.AccountRepository");
        sourceIndex.addClass("com.example.account.AccountService");

        AnalyzedSourceFile analyzedSourceFile = this.sourceCodeAnalyzer.analyze("AccountService.java", sourceCode, sourceIndex);

        AnalyzedType accountService = analyzedSourceFile.types().stream().filter(type -> type.name().equals("AccountService")).findFirst().orElseThrow();

        AnalyzedConstructor constructor = accountService.constructors().getFirst();

        AnalyzedParameter parameter = constructor.parameters().getFirst();

        Assertions.assertEquals("AccountRepository", parameter.type());
        Assertions.assertEquals("com.example.account.AccountRepository", parameter.resolvedType());
    }

    @Test
    void shouldResolveExplicitlyImportedConstructorParameterType() {
        String sourceCode = """
                package com.example.account;
                
                import com.example.repository.AccountRepository;
                
                class AccountService {
                    AccountService(AccountRepository accountRepository) {
                    }
                }
                """;

        SourceIndex sourceIndex = new SourceIndex();
        sourceIndex.addClass("com.example.repository.AccountRepository");
        sourceIndex.addClass("com.example.account.AccountService");

        AnalyzedSourceFile analyzedSourceFile = this.sourceCodeAnalyzer.analyze("AccountService.java", sourceCode, sourceIndex);

        AnalyzedType accountService = analyzedSourceFile.types().stream().filter(type -> type.name().equals("AccountService")).findFirst().orElseThrow();

        AnalyzedParameter parameter = accountService.constructors().getFirst().parameters().getFirst();

        Assertions.assertEquals("AccountRepository", parameter.type());
        Assertions.assertEquals("com.example.repository.AccountRepository", parameter.resolvedType());
    }

    @Test
    void shouldResolveWildcardImportedConstructorParameterType() {
        String sourceCode = """
                package com.example.account;
                
                import com.example.repository.*;
                
                class AccountService {
                    AccountService(AccountRepository accountRepository) {
                    }
                }
                """;

        SourceIndex sourceIndex = new SourceIndex();
        sourceIndex.addClass("com.example.repository.AccountRepository");
        sourceIndex.addClass("com.example.account.AccountService");

        AnalyzedSourceFile analyzedSourceFile = this.sourceCodeAnalyzer.analyze("AccountService.java", sourceCode, sourceIndex);

        AnalyzedType accountService = analyzedSourceFile.types().stream().filter(type -> type.name().equals("AccountService")).findFirst().orElseThrow();

        AnalyzedParameter parameter = accountService.constructors().getFirst().parameters().getFirst();

        Assertions.assertEquals("com.example.repository.AccountRepository", parameter.resolvedType());
    }


    @Test
    void shouldLeaveResolvedTypeNullWhenClassIsNotIndexed() {
        String sourceCode = """
                package com.example.account;
                
                import org.springframework.web.client.RestTemplate;
                
                class AccountService {
                    AccountService(RestTemplate restTemplate) {
                    }
                }
                """;

        SourceIndex sourceIndex = new SourceIndex();
        sourceIndex.addClass("com.example.account.AccountService");

        AnalyzedSourceFile analyzedSourceFile = this.sourceCodeAnalyzer.analyze("AccountService.java", sourceCode, sourceIndex);

        AnalyzedType accountService = analyzedSourceFile.types().stream().filter(type -> type.name().equals("AccountService")).findFirst().orElseThrow();

        AnalyzedParameter parameter = accountService.constructors().getFirst().parameters().getFirst();

        Assertions.assertEquals("RestTemplate", parameter.type());
        Assertions.assertNull(parameter.resolvedType());
    }

    @Test
    void shouldAnalyzeMultipleConstructorDependencies() {
        String sourceCode = """
                package com.example.account;
                
                import com.example.repository.AccountRepository;
                import com.example.customer.CustomerService;
                import org.springframework.stereotype.Service;
                
                @Service
                public class AccountService {
                    private final AccountRepository accountRepository;
                    private final CustomerService customerService;
                
                    public AccountService(AccountRepository accountRepository, CustomerService customerService) {
                        this.accountRepository = accountRepository;
                        this.customerService = customerService;
                    }
                }
                """;

        SourceIndex sourceIndex = new SourceIndex();
        sourceIndex.addClass("com.example.account.AccountService");
        sourceIndex.addClass("com.example.repository.AccountRepository");
        sourceIndex.addClass("com.example.customer.CustomerService");

        AnalyzedSourceFile analyzedSourceFile = this.sourceCodeAnalyzer.analyze("AccountService.java", sourceCode, sourceIndex);

        AnalyzedType accountService = analyzedSourceFile.types().stream().filter(type -> type.name().equals("AccountService")).findFirst().orElseThrow();

        AnalyzedConstructor constructor = accountService.constructors().getFirst();

        Assertions.assertEquals(2, constructor.parameters().size());

        Assertions.assertEquals("com.example.repository.AccountRepository", constructor.parameters().get(0).resolvedType());

        Assertions.assertEquals("com.example.customer.CustomerService", constructor.parameters().get(1).resolvedType());
    }

    @Test
    void shouldResolveFieldType() {
        String sourceCode = """
                package com.example.account;
                
                import com.example.repository.AccountRepository;
                
                class AccountService {
                    private AccountRepository accountRepository;
                }
                """;

        SourceIndex sourceIndex = new SourceIndex();
        sourceIndex.addClass("com.example.account.AccountService");
        sourceIndex.addClass("com.example.repository.AccountRepository");

        AnalyzedSourceFile analyzedSourceFile = this.sourceCodeAnalyzer.analyze("AccountService.java", sourceCode, sourceIndex);

        AnalyzedType accountService = analyzedSourceFile.types().stream().filter(type -> type.name().equals("AccountService")).findFirst().orElseThrow();

        AnalyzedField field = accountService.fields().getFirst();

        Assertions.assertEquals("AccountRepository", field.type());
        Assertions.assertEquals("com.example.repository.AccountRepository", field.resolvedType());
    }

    @Test
    void shouldAnalyzeAutowiredFieldDependency() {
        String sourceCode = """
                package com.example.account;
                
                import com.example.repository.AccountRepository;
                import org.springframework.beans.factory.annotation.Autowired;
                import org.springframework.stereotype.Service;
                
                @Service
                class AccountService {
                    @Autowired
                    private AccountRepository accountRepository;
                }
                """;

        SourceIndex sourceIndex = new SourceIndex();
        sourceIndex.addClass("com.example.account.AccountService");
        sourceIndex.addClass("com.example.repository.AccountRepository");

        AnalyzedSourceFile analyzedSourceFile = this.sourceCodeAnalyzer.analyze("AccountService.java", sourceCode, sourceIndex);

        AnalyzedType accountService = analyzedSourceFile.types().stream().filter(type -> type.name().equals("AccountService"))
                .findFirst().orElseThrow();

        AnalyzedField field = accountService.fields().getFirst();

        Assertions.assertEquals("com.example.repository.AccountRepository", field.resolvedType());
        Assertions.assertTrue(field.annotations().contains("@Autowired"));
    }

    @Test
    void shouldAnalyzeSetterInjectionDependency() {
        String sourceCode = """
                package com.example.account;
                
                import com.example.repository.AccountRepository;
                import org.springframework.beans.factory.annotation.Autowired;
                import org.springframework.stereotype.Service;
                
                @Service
                class AccountService {
                    private AccountRepository accountRepository;
                
                    @Autowired
                    public void setAccountRepository(AccountRepository accountRepository) {
                        this.accountRepository = accountRepository;
                    }
                }
                """;

        SourceIndex sourceIndex = new SourceIndex();
        sourceIndex.addClass("com.example.account.AccountService");
        sourceIndex.addClass("com.example.repository.AccountRepository");

        AnalyzedSourceFile analyzedSourceFile = sourceCodeAnalyzer.analyze("AccountService.java", sourceCode, sourceIndex);

        AnalyzedType accountService = analyzedSourceFile.types().stream().filter(type -> type.name().equals("AccountService")).findFirst().orElseThrow();

        AnalyzedMethod setter = accountService.methods().stream().filter(method -> method.name().equals("setAccountRepository")).findFirst().orElseThrow();

        Assertions.assertTrue(setter.annotations().contains("@Autowired"));
        Assertions.assertEquals("com.example.repository.AccountRepository", setter.parameters().getFirst().resolvedType());
    }

}
