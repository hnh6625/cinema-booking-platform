package com.hnh6625.cinema.architecture;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;
import jakarta.persistence.Entity;

import java.util.Arrays;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

@AnalyzeClasses(packages = "com.hnh6625.cinema", importOptions = ImportOption.DoNotIncludeTests.class)
public class ArchitectureTest {
    private static final String BASE = "com.hnh6625.cinema.";

    // rule 1: no cycles between modules
    @ArchTest
    static final ArchRule modulesAreFreeOfCycles = slices()
            .matching("com.hnh6625.cinema.(*)..")
            .should().beFreeOfCycles();

    // rule 2: each module depends only on modules allowed in architecture.md
    @ArchTest
    static final ArchRule commonDependsOnNoModule =
            moduleMayNotDependOn("common", "auth", "movie", "cinema", "showtime", "reservation");
    @ArchTest
    static final ArchRule authDependsOnlyOnCommon =
            moduleMayNotDependOn("auth", "movie", "cinema", "showtime", "reservation");

    @ArchTest
    static final ArchRule movieDependsOnlyOnCommon =
            moduleMayNotDependOn("movie", "auth", "cinema", "showtime", "reservation");

    @ArchTest
    static final ArchRule cinemaDependsOnlyOnCommon =
            moduleMayNotDependOn("cinema", "auth", "movie", "showtime", "reservation");

    @ArchTest
    static final ArchRule reservationDependsOnlyOnCommon =
            moduleMayNotDependOn("reservation", "auth", "movie", "cinema", "showtime");

    @ArchTest
    static final ArchRule showtimeDoesNotDependOnAuth =
            moduleMayNotDependOn("showtime", "auth");

    // rule 3: other modules may use only service, dto and exception of a module
    @ArchTest
    static final ArchRule authInternalsAreHidden = otherModulesMayNotUseInternalsOf("auth");

    @ArchTest
    static final ArchRule movieInternalsAreHidden = otherModulesMayNotUseInternalsOf("movie");

    @ArchTest
    static final ArchRule cinemaInternalsAreHidden = otherModulesMayNotUseInternalsOf("cinema");

    @ArchTest
    static final ArchRule showtimeInternalsAreHidden = otherModulesMayNotUseInternalsOf("showtime");

    @ArchTest
    static final ArchRule reservationInternalsAreHidden = otherModulesMayNotUseInternalsOf("reservation");

    // rule 4: controllers talk to services, not to repositories
    @ArchTest
    static final ArchRule controllersDoNotUseRepositories = noClasses()
            .that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().resideInAPackage("..repository..");

    // rule 5: controllers never touch JPA entities
    @ArchTest
    static final ArchRule controllersDoNotUseEntities = noClasses()
            .that().resideInAPackage("..controller..")
            .should().dependOnClassesThat().areAnnotatedWith(Entity.class);


    private static ArchRule moduleMayNotDependOn(String module, String... forbiddenModules) {
        String[] forbiddenPackages = Arrays.stream(forbiddenModules)
                .map(forbidden -> BASE + forbidden + "..")
                .toArray(String[]::new);
        return noClasses()
                .that().resideInAPackage(BASE + module + "..")
                .should().dependOnClassesThat().resideInAnyPackage(forbiddenPackages);
    }

    private static ArchRule otherModulesMayNotUseInternalsOf(String module) {
        String root = BASE + module;
        return noClasses()
                .that().resideOutsideOfPackage(root + "..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        root + ".entity..", root + ".repository", root + ".controller..");
    }
}
