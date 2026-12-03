package by.imsha.architecture;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.mapstruct.Mapper;
import org.springframework.stereotype.Controller;
import org.springframework.stereotype.Service;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.assertj.core.api.Assertions.assertThat;

class PackageBoundariesTest {
    private static JavaClasses production;

    @BeforeAll
    static void importProductionClasses() {
        production = new ClassFileImporter().withImportOption(new ImportOption.DoNotIncludeTests())
                .importPackages("by.imsha");
    }

    @Test
    void importsProductionClassesFromTheServerAndItsModules() {
        assertThat(production).extracting(JavaClass::getName).contains(
                "by.imsha.features.city.management.v2.controller.CityController",
                "by.imsha.features.parish.relevance.v2.controller.ParishRelevanceController",
                "by.imsha.features.auth.passwordless.StartHandler",
                "by.imsha.domain.city.service.CityDomainService",
                "by.imsha.infrastructure.persistence.city.entity.City",
                "by.imsha.infrastructure.persistence.city.repository.CityRepository",
                "by.imsha.mass.scheduling.application.ScheduleConflict",
                "by.imsha.meilisearch.model.SearchRecord",
                "by.imsha.meilisearch.reader.DefaultMeilisearchReader");
    }

    @Test
    void versionedAdaptersUseGeneratedControllersAndDedicatedPackages() {
        var versioned = production.stream()
                .filter(type -> type.getPackageName().matches("by[.]imsha[.]features[.].*[.]v2([.].*)?"))
                .toList();

        assertThat(versioned).filteredOn(type -> type.getSimpleName().equals("FeatureMetadata"))
                .isNotEmpty()
                .allSatisfy(type -> assertThat(type.getPackageName()).endsWith(".v2"));
        assertThat(versioned).filteredOn(type -> type.isAnnotatedWith(Controller.class))
                .isNotEmpty()
                .allSatisfy(type -> {
                    assertThat(type.getPackageName()).endsWith(".v2.controller");
                    assertThat(type.getRawSuperclass()).hasValueSatisfying(parent ->
                            assertThat(parent.getPackageName()).startsWith("api_specification.").endsWith(".v2.server.api"));
                });
        assertThat(versioned).filteredOn(type -> type.isAnnotatedWith(Service.class))
                .isNotEmpty()
                .allSatisfy(type -> assertThat(type.getPackageName()).endsWith(".v2.service"));
        assertThat(versioned).filteredOn(type -> type.isAnnotatedWith(Mapper.class))
                .isNotEmpty()
                .allSatisfy(type -> assertThat(type.getPackageName()).endsWith(".v2.mapper"));
    }

    @Test
    void fusionauthProtocolStaysAtTheIntegrationBoundary() {
        noClasses().that().resideOutsideOfPackage("by.imsha.infrastructure.external.fusionauth..")
                .should().dependOnClassesThat().resideInAPackage("api_specification.by.imsha.common.fusionauth..")
                .check(production);
    }

    @Test
    void featuresReachStorageThroughDomainServices() {
        noClasses().that().resideInAPackage("by.imsha.features..")
                .or().resideInAPackage("by.imsha.rest..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        "by.imsha..repository..", "by.imsha.infrastructure.persistence..service..",
                        "org.springframework.data.mongodb..", "org.springframework.data.repository..", "com.mongodb..")
                .check(production);
    }

    @Test
    void persistenceServicesDoNotDependOnDomainServicesOrFeatures() {
        noClasses().that().resideInAPackage("by.imsha.infrastructure.persistence..service..")
                .should().dependOnClassesThat().resideInAnyPackage("by.imsha.domain..service..", "by.imsha.features..")
                .check(production);
    }

    @Test
    void schedulingApplicationDependsOnlyOnCalendarLogicAndJava() {
        classes().that().resideInAPackage("by.imsha.mass.scheduling.application..")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", "by.imsha.mass.scheduling..")
                .check(production);
    }

    @Test
    void calendarDomainEncapsulatesIcal4jInScheduleRule() {
        String domain = "by.imsha.mass.scheduling.domain..";
        classes().that().resideInAPackage(domain).and().haveSimpleName("ScheduleRule")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", domain, "net.fortuna.ical4j..")
                .check(production);
        classes().that().resideInAPackage(domain).and().doNotHaveSimpleName("ScheduleRule")
                .should().onlyDependOnClassesThat().resideInAnyPackage("java..", domain)
                .check(production);
    }
}
