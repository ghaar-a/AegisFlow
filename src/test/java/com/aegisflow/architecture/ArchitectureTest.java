package com.aegisflow.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Enforces the architecture of the production code. Module names and allowed
 * dependencies mirror docs/architecture/overview.md and ADR 0002.
 */
class ArchitectureTest {

    private static final String BASE_PACKAGE = "com.aegisflow";

    private static final JavaClasses PRODUCTION_CLASSES = new ClassFileImporter()
            .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
            .importPackages(BASE_PACKAGE);

    private static final ArchitectureRules RULES =
            new ArchitectureRules(BASE_PACKAGE, allowedModuleDependencies());

    private static Map<String, Set<String>> allowedModuleDependencies() {
        return Map.of(
                "identity", Set.of(),
                "audit", Set.of(),
                "portfolio", Set.of("identity", "audit"),
                "vulnerability", Set.of("portfolio", "identity", "audit"),
                "ingestion", Set.of("portfolio", "vulnerability", "identity", "audit"),
                "risk", Set.of("vulnerability", "portfolio", "identity", "audit"),
                "policy", Set.of("risk", "identity", "audit"),
                "release", Set.of("policy", "portfolio", "identity", "audit"));
    }

    @Test
    void domainMustBeFrameworkFree() {
        RULES.domainMustBeFrameworkFree().check(PRODUCTION_CLASSES);
    }

    @Test
    void domainMustNotDependOnOuterLayers() {
        RULES.domainMustNotDependOnOuterLayers().check(PRODUCTION_CLASSES);
    }

    @Test
    void applicationMustNotDependOnAdaptersOrInfrastructure() {
        RULES.applicationMustNotDependOnAdaptersOrInfrastructure().check(PRODUCTION_CLASSES);
    }

    @Test
    void inboundAdaptersMustNotUseOutboundAdapters() {
        RULES.inboundAdaptersMustNotUseOutboundAdapters().check(PRODUCTION_CLASSES);
    }

    @Test
    void apiMustNotDependOnModuleInternals() {
        RULES.apiMustNotDependOnModuleInternals().forEach(rule -> rule.check(PRODUCTION_CLASSES));
    }

    @Test
    void modulesMustExposeOnlyTheirApi() {
        RULES.modulesMustExposeOnlyTheirApi().forEach(rule -> rule.check(PRODUCTION_CLASSES));
    }

    @Test
    void modulesMustOnlyDependOnAllowedModules() {
        RULES.modulesMustOnlyDependOnAllowedModules().forEach(rule -> rule.check(PRODUCTION_CLASSES));
    }

    @Test
    void modulesMustBeFreeOfCycles() {
        RULES.modulesMustBeFreeOfCycles().check(PRODUCTION_CLASSES);
    }
}