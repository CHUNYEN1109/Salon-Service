package com.salon.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import org.springframework.data.repository.Repository;
import org.springframework.web.bind.annotation.RestController;

@AnalyzeClasses(packages = "com.salon", importOptions = ImportOption.DoNotIncludeTests.class)
class LayeringRulesTest {

    /** Controllers go through services; they never talk to repositories directly. */
    @ArchTest
    static final ArchRule controllersDoNotUseRepositories = noClasses()
        .that().areAnnotatedWith(RestController.class)
        .should().dependOnClassesThat().areAssignableTo(Repository.class)
        .allowEmptyShould(true);

    /** API boundary returns DTOs, not JPA entities. */
    @ArchTest
    static final ArchRule controllersDoNotExposeEntities = noClasses()
        .that().areAnnotatedWith(RestController.class)
        .should().dependOnClassesThat().areAnnotatedWith(jakarta.persistence.Entity.class)
        .allowEmptyShould(true);
}
