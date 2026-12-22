package dev.gdprexport.export.architecture;

import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

@AnalyzeClasses(packages = "dev.gdprexport.export")
class ArchitectureTest {

    private static final String[] OUTSIDE_THE_DOMAIN = {
            "..infra..", "org.springframework..", "org.jobrunr..", "com.fasterxml..", "java.sql..", "javax.sql.."
    };

    @ArchTest
    static final ArchRule domainDependsOnNothingOutsideTheCore = noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage(OUTSIDE_THE_DOMAIN);

    @ArchTest
    static final ArchRule portsDependOnNothingOutsideTheCore = noClasses()
            .that().resideInAPackage("..port..")
            .should().dependOnClassesThat().resideInAnyPackage(OUTSIDE_THE_DOMAIN);

    @ArchTest
    static final ArchRule useCasesDoNotKnowTheOutgoingPorts = noClasses()
            .that().resideInAPackage("..port.in..")
            .should().dependOnClassesThat().resideInAPackage("..port.out..");
}
