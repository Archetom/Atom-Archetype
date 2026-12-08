package ${package};

import ${package}.features.archfixture.adapter.PublicAdapterFixture;
import ${package}.features.archfixture.domain.DomainRuleFixtures;
import ${package}.features.otherfeature.app.CrossFeatureLeakFixture;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.Location;
import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies that {@link ArchitectureBoundaryTest} rejects defects and emits actionable {@code Fix:} guidance.
 */
class ArchitectureBoundaryRulesTest {

    @Test
    void excludesTestFixturesButKeepsProductionInsideTheArchetypeHarness() {
        String project = "file:/repo/target/test-classes/projects/basic/project/generated-app/";
        assertTrue(ArchitectureBoundaryTest.isProductionLocation(Location.of(URI.create(
                project + "target/classes/example/platform/domain/TenantId.class"))));
        assertFalse(ArchitectureBoundaryTest.isProductionLocation(Location.of(URI.create(
                project + "target/test-classes/example/Fixture.class"))));
    }

    @Test
    void rejectsFrameworkImportsThreadLocalsAndPublicSettersInDomain() {
        assertViolation(
                cls -> ArchitectureBoundaryTest.inspectDependencies(cls, new ArrayList<>()),
                DomainRuleFixtures.HttpInDomain.class,
                "Domain purity violation",
                "Fix:");
        assertViolation(
                cls -> ArchitectureBoundaryTest.inspectDependencies(cls, new ArrayList<>()),
                DomainRuleFixtures.SqlInDomain.class,
                "Domain purity violation",
                "Fix:");
        assertViolation(
                cls -> ArchitectureBoundaryTest.inspectMagicAndThreadLocals(cls, new ArrayList<>()),
                DomainRuleFixtures.ThreadLocalInDomain.class,
                "Implicit ThreadLocal state",
                "Fix:");

        List<String> setterViolations = new ArrayList<>();
        ArchitectureBoundaryTest.inspectAggregateMutators(
                importClass(DomainRuleFixtures.MutableSetterAggregate.class), setterViolations);
        assertTrue(setterViolations.stream().anyMatch(m -> m.contains("setState") && m.contains("Fix:")),
                setterViolations::toString);

        List<String> cleanViolations = new ArrayList<>();
        ArchitectureBoundaryTest.inspectAggregateMutators(
                importClass(DomainRuleFixtures.CleanBusinessAggregate.class), cleanViolations);
        assertTrue(cleanViolations.isEmpty(), cleanViolations::toString);
    }

    @Test
    void enforcesTenantIdOnRepositoryPortsAndAdapters() {
        List<String> unscopedPort = new ArrayList<>();
        ArchitectureBoundaryTest.inspectTenantScopedPersistence(
                importClass(DomainRuleFixtures.UnscopedRepository.class), unscopedPort);
        assertTrue(unscopedPort.stream().anyMatch(m -> m.contains("findByEmail") && m.contains("Fix:")),
                unscopedPort::toString);

        List<String> scopedPort = new ArrayList<>();
        ArchitectureBoundaryTest.inspectTenantScopedPersistence(
                importClass(DomainRuleFixtures.ScopedRepository.class), scopedPort);
        assertTrue(scopedPort.isEmpty(), scopedPort::toString);

        JavaClassesWithInner inner = importWithInners(PublicAdapterFixture.class);
        List<String> unscopedAdapter = new ArrayList<>();
        ArchitectureBoundaryTest.inspectTenantScopedPersistence(
                inner.bySimpleName("UnscopedJdbcRepository"), unscopedAdapter);
        assertTrue(unscopedAdapter.stream().anyMatch(m -> m.contains("findAllWithoutTenant") && m.contains("Fix:")),
                unscopedAdapter::toString);
    }

    @Test
    void enforcesAdapterVisibilityControllerBoundariesRawJdbcAndCrossFeatureIsolation() {
        List<String> publicAdapter = new ArrayList<>();
        ArchitectureBoundaryTest.inspectAdapterVisibility(importClass(PublicAdapterFixture.class), publicAdapter);
        assertTrue(publicAdapter.stream().anyMatch(m -> m.contains("Public feature adapter") && m.contains("Fix:")),
                publicAdapter::toString);

        JavaClassesWithInner inner = importWithInners(PublicAdapterFixture.class);
        List<String> controllerBypass = new ArrayList<>();
        ArchitectureBoundaryTest.inspectDependencies(inner.bySimpleName("BypassingController"), controllerBypass);
        assertTrue(controllerBypass.stream().anyMatch(m -> m.contains("REST controller bypasses") && m.contains("Fix:")),
                controllerBypass::toString);

        List<String> rawJdbc = new ArrayList<>();
        ArchitectureBoundaryTest.inspectDependencies(inner.bySimpleName("RawJdbcAdapter"), rawJdbc);
        assertTrue(rawJdbc.stream().anyMatch(m -> m.contains("Unscoped JDBC access") && m.contains("Fix:")),
                rawJdbc::toString);

        List<String> crossFeature = new ArrayList<>();
        ArchitectureBoundaryTest.inspectDependencies(importClass(CrossFeatureLeakFixture.class), crossFeature);
        assertTrue(crossFeature.stream().anyMatch(m -> m.contains("Cross-feature encapsulation violation") && m.contains("Fix:")),
                crossFeature::toString);
    }

    @FunctionalInterface
    private interface Inspector {
        void run(JavaClass cls, List<String> violations);
    }

    private static void assertViolation(
            java.util.function.Consumer<JavaClass> unused,
            Class<?> fixture,
            String expectedPhrase,
            String expectedFixPrefix
    ) {
        JavaClass imported = importClass(fixture);
        List<String> violations = new ArrayList<>();
        ArchitectureBoundaryTest.inspectDependencies(imported, violations);
        ArchitectureBoundaryTest.inspectMagicAndThreadLocals(imported, violations);
        assertTrue(violations.stream().anyMatch(
                m -> m.contains(expectedPhrase) && m.contains(expectedFixPrefix)), violations::toString);
    }

    private static JavaClass importClass(Class<?> fixture) {
        return new ClassFileImporter().importClasses(fixture).get(fixture);
    }

    private record JavaClassesWithInner(com.tngtech.archunit.core.domain.JavaClasses classes) {
        JavaClass bySimpleName(String simpleName) {
            return classes.stream()
                    .filter(c -> c.getSimpleName().equals(simpleName))
                    .findFirst()
                    .orElseThrow();
        }
    }

    private static JavaClassesWithInner importWithInners(Class<?> outer) {
        List<Class<?>> all = new ArrayList<>();
        all.add(outer);
        all.addAll(List.of(outer.getDeclaredClasses()));
        return new JavaClassesWithInner(new ClassFileImporter().importClasses(all));
    }
}
