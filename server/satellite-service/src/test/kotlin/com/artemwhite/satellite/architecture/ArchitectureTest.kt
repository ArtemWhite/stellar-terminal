package com.artemwhite.satellite.architecture

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.junit.AnalyzeClasses
import com.tngtech.archunit.junit.ArchTest
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices

@AnalyzeClasses(packages = ["com.artemwhite.satellite"], importOptions = [ImportOption.DoNotIncludeTests::class])
class ArchitectureTest {

    @ArchTest
    fun layersAreFreeOfCycles(classes: JavaClasses) {
        slices()
            .matching("com.artemwhite.satellite.(*)..")
            .should().beFreeOfCycles()
            .check(classes)
    }

    @ArchTest
    fun domainDoesNotDependOnApplicationOrAdapters(classes: JavaClasses) {
        noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat().resideInAnyPackage("..application..", "..adapter..")
            .check(classes)
    }

    @ArchTest
    fun domainDoesNotDependOnFrameworks(classes: JavaClasses) {
        noClasses()
            .that().resideInAPackage("..domain..")
            .should().dependOnClassesThat()
            .resideInAnyPackage(
                "org.springframework..",
                "jakarta..",
                "javax..",
                "org.hibernate..",
                "io.grpc..",
                "org.slf4j..",
            )
            .check(classes)
    }

    @ArchTest
    fun applicationDoesNotDependOnAdapters(classes: JavaClasses) {
        noClasses()
            .that().resideInAPackage("..application..")
            .should().dependOnClassesThat().resideInAnyPackage("..adapter..")
            .check(classes)
    }
}
