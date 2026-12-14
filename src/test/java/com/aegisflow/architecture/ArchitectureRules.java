package com.aegisflow.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.lang.ArchRule;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Architecture rules for the modular monolith, parameterized by base package and by the
 * allowed module dependency matrix so they can be exercised against both the production
 * code and test fixtures.
 *
 * <p>Convention per module: {@code api}, {@code domain}, {@code application} and
 * {@code adapter.in.*} / {@code adapter.out.*}. Other modules may only use {@code api}.
 */
final class ArchitectureRules {

    private static final String[] FORBIDDEN_IN_DOMAIN = {
            "org.springframework..",
            "jakarta..",
            "org.hibernate..",
            "com.fasterxml.jackson..",
            "tools.jackson.."
    };

    private static final String[] FORBIDDEN_IN_APPLICATION = {
            "jakarta.persistence..",
            "jakarta.servlet..",
            "org.hibernate..",
            "org.springframework.data..",
            "org.springframework.web.."
    };

    private final String basePackage;
    private final Map<String, Set<String>> allowedDependencies;

    ArchitectureRules(String basePackage, Map<String, Set<String>> allowedDependencies) {
        this.basePackage = basePackage;
        this.allowedDependencies = Map.copyOf(allowedDependencies);
    }

    List<ArchRule> all() {
        List<ArchRule> rules = new ArrayList<>();
        rules.add(domainMustBeFrameworkFree());
        rules.add(domainMustNotDependOnOuterLayers());
        rules.add(applicationMustNotDependOnAdaptersOrInfrastructure());
        rules.add(inboundAdaptersMustNotUseOutboundAdapters());
        rules.addAll(apiMustNotDependOnModuleInternals());
        rules.addAll(modulesMustExposeOnlyTheirApi());
        rules.addAll(modulesMustOnlyDependOnAllowedModules());
        rules.add(modulesMustBeFreeOfCycles());
        return List.copyOf(rules);
    }

    ArchRule domainMustBeFrameworkFree() {
        return noClasses()
                .that().resideInAPackage(basePackage + "..domain..")
                .should().dependOnClassesThat().resideInAnyPackage(FORBIDDEN_IN_DOMAIN)
                .because("the domain must not depend on Spring, JPA, Hibernate, Jakarta or JSON libraries")
                .allowEmptyShould(true);
    }

    ArchRule domainMustNotDependOnOuterLayers() {
        return noClasses()
                .that().resideInAPackage(basePackage + "..domain..")
                .should().dependOnClassesThat().resideInAnyPackage(
                        basePackage + "..application..",
                        basePackage + "..adapter..")
                .because("dependencies point inwards: domain knows nothing about application or adapters")
                .allowEmptyShould(true);
    }

    ArchRule applicationMustNotDependOnAdaptersOrInfrastructure() {
        return noClasses()
                .that().resideInAPackage(basePackage + "..application..")
                .should().dependOnClassesThat().resideInAnyPackage(forbiddenInApplication())
                .because("use cases depend on ports, never on adapters, persistence or web frameworks")
                .allowEmptyShould(true);
    }

    ArchRule inboundAdaptersMustNotUseOutboundAdapters() {
        return noClasses()
                .that().resideInAPackage(basePackage + "..adapter.in..")
                .should().dependOnClassesThat().resideInAPackage(basePackage + "..adapter.out..")
                .because("controllers must go through use cases, not straight to persistence or integrations")
                .allowEmptyShould(true);
    }

    List<ArchRule> apiMustNotDependOnModuleInternals() {
        List<ArchRule> rules = new ArrayList<>();

        for (String module : allowedDependencies.keySet()) {
            String modulePackage = modulePackage(module);

            rules.add(noClasses()
                    .that().resideInAPackage(modulePackage + ".api..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            modulePackage + ".domain..",
                            modulePackage + ".application..",
                            modulePackage + ".adapter..")
                    .because("module '" + module
                            + "' public api must not expose internal implementation types")
                    .allowEmptyShould(true));
        }

        return List.copyOf(rules);
    }

    List<ArchRule> modulesMustExposeOnlyTheirApi() {
        List<ArchRule> rules = new ArrayList<>();

        for (String module : allowedDependencies.keySet()) {
            String modulePackage = modulePackage(module);

            rules.add(noClasses()
                    .that().resideOutsideOfPackage(modulePackage + "..")
                    .should().dependOnClassesThat().resideInAnyPackage(
                            modulePackage + ".domain..",
                            modulePackage + ".application..",
                            modulePackage + ".adapter..")
                    .because("module '" + module + "' may only be used by others through its api package")
                    .allowEmptyShould(true));
        }

        return List.copyOf(rules);
    }

    List<ArchRule> modulesMustOnlyDependOnAllowedModules() {
        List<ArchRule> rules = new ArrayList<>();

        for (Map.Entry<String, Set<String>> entry : allowedDependencies.entrySet()) {
            String module = entry.getKey();

            String[] forbiddenPackages = allowedDependencies.keySet().stream()
                    .filter(other -> !other.equals(module))
                    .filter(other -> !entry.getValue().contains(other))
                    .map(other -> modulePackage(other) + "..")
                    .toArray(String[]::new);

            if (forbiddenPackages.length == 0) {
                continue;
            }

            rules.add(noClasses()
                    .that().resideInAPackage(modulePackage(module) + "..")
                    .should().dependOnClassesThat().resideInAnyPackage(forbiddenPackages)
                    .because("module '" + module + "' is only allowed to depend on " + entry.getValue())
                    .allowEmptyShould(true));
        }

        return List.copyOf(rules);
    }

    ArchRule modulesMustBeFreeOfCycles() {
        return slices()
                .matching(basePackage + ".(*)..")
                .should().beFreeOfCycles()
                .allowEmptyShould(true);
    }

    private String[] forbiddenInApplication() {
        String[] packages = new String[FORBIDDEN_IN_APPLICATION.length + 1];
        packages[0] = basePackage + "..adapter..";
        System.arraycopy(FORBIDDEN_IN_APPLICATION, 0, packages, 1, FORBIDDEN_IN_APPLICATION.length);
        return packages;
    }

    private String modulePackage(String module) {
        return basePackage + "." + module;
    }
}