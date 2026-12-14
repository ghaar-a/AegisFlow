package com.aegisflow.architecture;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.aegisflow.architecture.fixtures.valid.alpha.application.AlphaService;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Tests the architecture rules themselves: valid fixtures must pass, and each rule
 * must report the fixture that was written to violate it.
 */
class ArchitectureRulesTest {

    private static final String VALID_BASE = "com.aegisflow.architecture.fixtures.valid";
    private static final String INVALID_BASE = "com.aegisflow.architecture.fixtures.invalid";

    private static final JavaClasses VALID = new ClassFileImporter().importPackages(VALID_BASE);
    private static final JavaClasses INVALID = new ClassFileImporter().importPackages(INVALID_BASE);

    private final ArchitectureRules validRules = new ArchitectureRules(
            VALID_BASE,
            Map.of("alpha", Set.of(), "beta", Set.of("alpha")));

    private final ArchitectureRules invalidRules = new ArchitectureRules(
            INVALID_BASE,
            Map.of("alpha", Set.of(), "beta", Set.of("alpha"), "gamma", Set.of()));

    @Test
    void validStructurePassesAllRules() {
        assertTrue(VALID.contain(AlphaService.class), "valid fixtures were not imported");
        validRules.all().forEach(rule -> rule.check(VALID));
    }

    @Test
    void reportsFrameworkDependencyInDomain() {
        assertViolation(List.of(invalidRules.domainMustBeFrameworkFree()), "SpringInDomain");
    }

    @Test
    void reportsDomainDependingOnOuterLayers() {
        assertViolation(List.of(invalidRules.domainMustNotDependOnOuterLayers()), "DomainUsingApplication");
    }

    @Test
    void reportsApplicationDependingOnAdapters() {
        assertViolation(
                List.of(invalidRules.applicationMustNotDependOnAdaptersOrInfrastructure()),
                "ApplicationUsingAdapter");
    }

    @Test
    void reportsInboundAdapterUsingOutboundAdapter() {
        assertViolation(
                List.of(invalidRules.inboundAdaptersMustNotUseOutboundAdapters()),
                "InboundUsingOutbound");
    }

    @Test
    void reportsApiDependingOnItsOwnInternals() {
        assertViolation(invalidRules.apiMustNotDependOnModuleInternals(), "AlphaApi");
    }

    @Test
    void reportsAccessToAnotherModulesInternals() {
        assertViolation(invalidRules.modulesMustExposeOnlyTheirApi(), "BetaUsesAlphaInternals");
    }

    @Test
    void reportsDependencyOnDisallowedModule() {
        assertViolation(invalidRules.modulesMustOnlyDependOnAllowedModules(), "GammaUsesBetaApi");
    }

    @Test
    void reportsCyclesBetweenModules() {
        assertViolation(List.of(invalidRules.modulesMustBeFreeOfCycles()), "AlphaApi");
    }

    private static void assertViolation(List<ArchRule> rules, String expectedClassName) {
        List<String> messages = rules.stream()
                .map(ArchitectureRulesTest::violationMessage)
                .toList();

        boolean detected = messages.stream().anyMatch(message -> message.contains(expectedClassName));
        String lineSeparator = System.lineSeparator();

        assertTrue(detected, () -> "expected a violation mentioning " + expectedClassName
                + lineSeparator + describeFixture(expectedClassName)
                + lineSeparator + "rule results (empty text means the rule passed, i.e. no violation found):"
                + lineSeparator + String.join(lineSeparator + "---" + lineSeparator, messages));
    }

    private static String violationMessage(ArchRule rule) {
        try {
            rule.check(INVALID);
            return "";
        } catch (AssertionError error) {
            return String.valueOf(error.getMessage());
        }
    }

    private static String describeFixture(String simpleName) {
        StringBuilder description = new StringBuilder();

        for (JavaClass javaClass : INVALID) {
            if (javaClass.getSimpleName().equals(simpleName)) {
                description.append("fixture ").append(javaClass.getName())
                        .append(" (package ").append(javaClass.getPackageName())
                        .append(") dependencies as seen by ArchUnit:");

                javaClass.getDirectDependenciesFromSelf()
                        .forEach(dependency -> description.append(System.lineSeparator())
                                .append("  - ").append(dependency.getDescription()));
            }
        }

        if (description.length() == 0) {
            return "fixture " + simpleName + " was NOT imported by ArchUnit";
        }

        return description.toString();
    }
}