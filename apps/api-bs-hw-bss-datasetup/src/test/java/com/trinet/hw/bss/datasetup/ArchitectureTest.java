package com.trinet.hw.bss.datasetup;

import static com.tngtech.archunit.core.domain.JavaClass.Predicates.resideInAPackage;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.fields;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.trinet.hw.bss.datasetup.service.impl.ValidationServiceImpl;
import com.trinet.hw.bss.datasetup.service.support.BuiltInRules;
import com.trinet.hw.bss.datasetup.service.support.RuleContext;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.RestController;

/**
 * coding-standards.md rules A1, A2, A5, J1, J4 and the package layout (decision D-21), checked on every build.
 * The call chain is controller → service interface → *ServiceImpl → DAO interface → *DaoImpl → repository.
 */
class ArchitectureTest {

    private static final String BASE = "com.trinet.hw.bss.datasetup";
    private static JavaClasses classes;

    @BeforeAll
    static void importClasses() {
        classes = new ClassFileImporter().withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS).importPackages(BASE);
    }

    // ---------- controllers ----------

    @Test
    void controllersOnlyCallServiceInterfaces() {
        noClasses().that().resideInAPackage("..controller..")
                .should().dependOnClassesThat().resideInAnyPackage(BASE + ".dao..", "..repository..", "..service.impl..", "..service.support..",
                        "org.springframework.jdbc..")
                .because("A2: a controller translates HTTP and calls a service interface")
                .check(classes);
    }

    @Test
    void controllersLiveInControllerPackage() {
        classes().that().areAnnotatedWith(RestController.class).should().resideInAPackage(BASE + ".controller").check(classes);
    }

    // ---------- services ----------

    @Test
    void servicesAreInterfacesWithImplementations() {
        classes().that().areAnnotatedWith(Service.class)
                .should().resideInAPackage(BASE + ".service.impl").andShould().haveSimpleNameEndingWith("ServiceImpl")
                .because("a service is an interface in service/ implemented in service/impl/")
                .check(classes);
    }

    @Test
    void callersUseServiceInterfaces() {
        noClasses().that().resideOutsideOfPackage("..service.impl..").and().resideOutsideOfPackage(BASE)
                .should().dependOnClassesThat().resideInAPackage("..service.impl..")
                .because("callers depend on the service interface, never on its implementation")
                .check(classes);
    }

    @Test
    void servicesReachDataOnlyThroughDaos() {
        noClasses().that().resideInAPackage("..service..")
                .should().dependOnClassesThat().resideInAPackage("..repository..")
                .orShould().dependOnClassesThat().areAssignableTo(EntityManager.class)
                .because("A2: a service calls DAO interfaces, never a repository or the EntityManager")
                .check(classes);
    }

    @Test
    void onlyTheValidationEngineRunsSqlInServices() {
        noClasses().that().resideInAPackage("..service..")
                .and().doNotBelongToAnyOf(ValidationServiceImpl.class, BuiltInRules.class, RuleContext.class)
                .should().dependOnClassesThat().resideInAPackage("org.springframework.jdbc..")
                .because("A2: only the validation engine runs SQL itself (rule SQL); every other service uses a DAO")
                .check(classes);
    }

    // ---------- DAOs ----------

    @Test
    void daoPackageHoldsOnlyInterfaces() {
        classes().that().resideInAPackage(BASE + ".dao").should().beInterfaces().andShould().haveSimpleNameEndingWith("Dao")
                .because("A1: dao/ holds one interface per aggregate")
                .check(classes);
    }

    @Test
    void daoImplementationsImplementADaoInterface() {
        classes().that().resideInAPackage(BASE + ".dao.impl")
                .should().haveSimpleNameEndingWith("DaoImpl").andShould().implement(resideInAPackage(BASE + ".dao"))
                .because("A1: dao/impl/ holds the *DaoImpl of a dao/ interface")
                .check(classes);
    }

    @Test
    void daosAreCalledOnlyByServices() {
        classes().that().resideInAPackage(BASE + ".dao..")
                .should().onlyHaveDependentClassesThat().resideInAnyPackage("..service.impl..", "..service.support..", BASE + ".dao..")
                .because("A2: services are the only callers of DAOs")
                .check(classes);
    }

    @Test
    void callersUseDaoInterfaces() {
        noClasses().that().resideOutsideOfPackage(BASE + ".dao.impl..")
                .should().dependOnClassesThat().resideInAPackage(BASE + ".dao.impl..")
                .because("A2: callers depend on the DAO interface, never on its implementation")
                .check(classes);
    }

    // ---------- repositories ----------

    @Test
    void repositoriesLiveInRepositoryPackage() {
        classes().that().areAnnotatedWith(Repository.class).should().resideInAPackage(BASE + ".repository").check(classes);
    }

    @Test
    void repositoriesAreCalledOnlyByDaoImplementations() {
        classes().that().resideInAPackage("..repository..")
                .should().onlyHaveDependentClassesThat().resideInAnyPackage(BASE + ".dao.impl..", "..repository..")
                .because("A2: only *DaoImpl classes call repositories")
                .check(classes);
    }

    // ---------- schedulers ----------

    @Test
    void schedulersCallServiceInterfacesOnly() {
        noClasses().that().resideInAPackage("..scheduler..")
                .should().dependOnClassesThat().resideInAnyPackage(BASE + ".dao..", "..repository..", "..service.impl..", "org.springframework.jdbc..")
                .because("A2: scheduled and start-up jobs start a use case through a service interface")
                .check(classes);
    }

    // ---------- cross-cutting ----------

    @Test
    void transactionsOnlyOnServices() {
        classes().that().resideOutsideOfPackage("..service.impl..")
                .should().notBeAnnotatedWith(Transactional.class)
                .because("J4: transactions belong to service methods")
                .check(classes);
        methods().that().areDeclaredInClassesThat().resideOutsideOfPackage("..service.impl..")
                .should().notBeAnnotatedWith(Transactional.class)
                .because("J4: transactions belong to service methods (never controllers, schedulers, DAOs or repositories)")
                .check(classes);
    }

    @Test
    void constructorInjectionOnly() {
        fields().should().notBeAnnotatedWith(Autowired.class).because("J1: constructor injection only").check(classes);
    }

    @Test
    void lowerLayersDoNotCallUpwards() {
        noClasses().that().resideInAnyPackage(BASE + ".dao..", "..repository..", "..entity..", "..model..", "..dto..", "..util..", "..helper..",
                        "..client..")
                .should().dependOnClassesThat().resideInAnyPackage("..controller..", "..service..", "..scheduler..")
                .check(classes);
    }

    @Test
    void noPackageCycles() {
        slices().matching(BASE + ".(*)..").should().beFreeOfCycles().because("A5: packages must be changeable independently").check(classes);
    }
}
