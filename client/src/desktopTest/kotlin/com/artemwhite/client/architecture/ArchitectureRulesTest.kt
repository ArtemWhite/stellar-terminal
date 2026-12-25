package com.artemwhite.client.architecture

import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.core.importer.Location
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Архитектурная защита модуля (ArchUnit, анализ байткода главного набора исходников).
 *
 * Два уровня защиты гексагональной архитектуры:
 *  1. циклы между пакетами верхнего уровня `com.artemwhite.client` отсутствуют;
 *  2. зависимости уважают границы слоёв (domain -> application -> adapters/platform -> di).
 *
 * Composition root `di` — корень графа: ему разрешено ссылаться на `core`, `adapters`
 * и `platform`, а обратных ссылок на него нет.
 */
class ArchitectureRulesTest {

    private val importedClasses: JavaClasses =
        ClassFileImporter()
            .withImportOption(ExcludeTestClasses)
            .importPackages(
                "com.artemwhite.client.core",
                "com.artemwhite.client.adapters",
                "com.artemwhite.client.platform",
                "com.artemwhite.client.di",
            )

    @Test
    fun layerPackagesAreFreeOfCycles() {
        assertTrue(importedClasses.size > 0, "ArchUnit импортировал 0 классов — classpath недоступен")

        SlicesRuleDefinition.slices()
            .matching("com.artemwhite.client.(*)..")
            .should().beFreeOfCycles()
            .check(importedClasses)
    }

    @Test
    fun coreDoesNotDependOnOuterLayers() {
        noClasses().that().resideInAPackage("com.artemwhite.client.core..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "com.artemwhite.client.adapters..",
                "com.artemwhite.client.platform..",
                "com.artemwhite.client.di..",
            )
            .check(importedClasses)
    }

    @Test
    fun domainDoesNotDependOnApplication() {
        noClasses().that().resideInAPackage("com.artemwhite.client.core.domain..")
            .should().dependOnClassesThat().resideInAPackage("com.artemwhite.client.core.application..")
            .check(importedClasses)
    }

    @Test
    fun drivingDoesNotDependOnDrivenOrInfrastructure() {
        noClasses().that().resideInAPackage("com.artemwhite.client.adapters.driving..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "com.artemwhite.client.adapters.driven..",
                "com.artemwhite.client.platform..",
                "com.artemwhite.client.di..",
            )
            .check(importedClasses)
    }

    @Test
    fun drivenDoesNotDependOnDrivingOrComposition() {
        noClasses().that().resideInAPackage("com.artemwhite.client.adapters.driven..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "com.artemwhite.client.adapters.driving..",
                "com.artemwhite.client.platform..",
                "com.artemwhite.client.di..",
            )
            .check(importedClasses)
    }

    @Test
    fun platformDependsOnlyOnCore() {
        noClasses().that().resideInAPackage("com.artemwhite.client.platform..")
            .should().dependOnClassesThat().resideInAnyPackage(
                "com.artemwhite.client.adapters..",
                "com.artemwhite.client.di..",
            )
            .check(importedClasses)
    }

    /** Исключает тестовые классы (`build/classes/kotlin/desktop/test/`), чтобы не
     *  создавать ложных циклов через общий тестовый хелпер (testutil -> adapters, adapters.*Test -> testutil). */
    private object ExcludeTestClasses : ImportOption {
        override fun includes(location: Location): Boolean =
            !location.contains("/desktop/test/")
    }
}
