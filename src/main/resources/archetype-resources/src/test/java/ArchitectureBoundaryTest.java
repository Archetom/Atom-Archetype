package ${package};

import ${package}.platform.domain.AggregateRoot;
import ${package}.platform.domain.TenantId;
import ${package}.platform.persistence.TenantJdbcSupport;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.Location;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Agent-Native bytecode architecture guardrails with actionable self-healing error messages.
 *
 * <p>Replaces defensive 11-module physical Maven splits with fast bytecode verification of:
 * <ol>
 *   <li>Framework-free {@code domain} and {@code platform.contract} packages &amp; immutable aggregate state.</li>
 *   <li>Inward-only dependencies ({@code adapter -> app -> domain}) and cross-feature encapsulation.</li>
 *   <li>Controller boundary enforcement (must delegate to {@code app} use cases).</li>
 *   <li>Mandatory {@link TenantId} parameters on every feature repository/query method and no raw JDBC bypass.</li>
 *   <li>Package-private encapsulation on feature adapters and zero Lombok / MapStruct / {@code ThreadLocal} usage.</li>
 * </ol></p>
 */
class ArchitectureBoundaryTest {

    static final String ROOT_PACKAGE = "${package}";
    private static final String FEATURES_PREFIX = ROOT_PACKAGE + ".features.";

    private static final List<String> DOMAIN_FORBIDDEN_PREFIXES = List.of(
            ROOT_PACKAGE + ".platform.contract.",
            ROOT_PACKAGE + ".platform.security.",
            ROOT_PACKAGE + ".platform.usecase.",
            ROOT_PACKAGE + ".platform.persistence.",
            ROOT_PACKAGE + ".platform.cache.",
            ROOT_PACKAGE + ".platform.web.",
            "org.springframework.",
            "java.sql.",
            "javax.sql.",
            "jakarta.persistence.",
            "javax.persistence.",
            "jakarta.servlet.",
            "javax.servlet.",
            "jakarta.validation.",
            "java.net.http.",
            "org.apache.hc.",
            "okhttp3.",
            "io.lettuce.",
            "redis.clients.",
            "org.redisson.",
            "tools.jackson.",
            "com.fasterxml.jackson.");

    private static final List<String> CONTRACT_FORBIDDEN_PREFIXES = List.of(
            ROOT_PACKAGE + ".features.",
            ROOT_PACKAGE + ".platform.security.",
            ROOT_PACKAGE + ".platform.usecase.",
            ROOT_PACKAGE + ".platform.persistence.",
            ROOT_PACKAGE + ".platform.cache.",
            ROOT_PACKAGE + ".platform.web.",
            "org.springframework.",
            "java.sql.",
            "javax.sql.",
            "jakarta.servlet.");

    private static final List<String> APP_FORBIDDEN_PREFIXES = List.of(
            ROOT_PACKAGE + ".platform.persistence.",
            ROOT_PACKAGE + ".platform.web.",
            "org.springframework.jdbc.",
            "org.springframework.data.",
            "org.springframework.web.",
            "java.sql.",
            "javax.sql.",
            "jakarta.servlet.",
            "io.lettuce.");

    private static final Set<String> RAW_JDBC_TYPES = Set.of(
            "org.springframework.jdbc.core.simple.JdbcClient",
            "org.springframework.jdbc.core.JdbcTemplate",
            "org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate",
            "javax.sql.DataSource");

    private static final List<String> PROHIBITED_MAGIC_PREFIXES = List.of(
            "lombok.",
            "org.mapstruct.");

    private static final Set<String> PROHIBITED_THREAD_LOCALS = Set.of(
            "java.lang.ThreadLocal",
            "java.lang.InheritableThreadLocal");

    @Test
    void compiledArchitectureRespectsBoundaries() {
        JavaClasses classes = new ClassFileImporter()
                .withImportOption(ArchitectureBoundaryTest::isProductionLocation)
                .importPackages(ROOT_PACKAGE);
        List<String> violations = new ArrayList<>();

        assertLayerPresent(classes, ".platform.domain", violations);
        assertLayerPresent(classes, ".platform.contract", violations);
        assertLayerPresent(classes, ".platform.security", violations);
        assertLayerPresent(classes, ".platform.usecase", violations);
        assertLayerPresent(classes, ".platform.persistence", violations);
        assertLayerPresent(classes, ".platform.web", violations);

        for (JavaClass source : classes) {
            inspectMagicAndThreadLocals(source, violations);
            inspectDependencies(source, violations);
            inspectAggregateMutators(source, violations);
            inspectAdapterVisibility(source, violations);
            inspectTenantScopedPersistence(source, violations);
        }

        assertTrue(violations.isEmpty(), () -> "Architecture boundary violations:\n"
                + String.join("\n", violations));
    }

    static boolean isProductionLocation(Location location) {
        String uri = location.asURI().toString();
        return location.isJar() || uri.lastIndexOf("/target/test-classes/") < 0
                || uri.lastIndexOf("/target/classes/") > uri.lastIndexOf("/target/test-classes/");
    }

    static void inspectMagicAndThreadLocals(JavaClass source, List<String> violations) {
        source.getDirectDependenciesFromSelf().forEach(dependency -> {
            String target = dependency.getTargetClass().getName();
            if (PROHIBITED_MAGIC_PREFIXES.stream().anyMatch(target::startsWith)) {
                violations.add("Black-box codegen dependency: " + source.getName() + " -> " + target
                        + ". Fix: Use Java 27 records, standard constructors, and explicit static mapper methods instead of Lombok or MapStruct.");
            }
            if (PROHIBITED_THREAD_LOCALS.contains(target)) {
                violations.add("Implicit ThreadLocal state: " + source.getName() + " -> " + target
                        + ". Fix: Pass AuthenticatedCaller and TenantId explicitly through method parameters instead of ThreadLocal.");
            }
        });
    }

    static void inspectDependencies(JavaClass source, List<String> violations) {
        String pkg = source.getPackageName();
        boolean isDomain = inPackage(pkg, ROOT_PACKAGE + ".platform.domain") || isFeatureSubpackage(pkg, "domain");
        boolean isContract = inPackage(pkg, ROOT_PACKAGE + ".platform.contract");
        boolean isFeatureApp = isFeatureSubpackage(pkg, "app");
        String sourceFeature = extractFeatureName(pkg);

        source.getDirectDependenciesFromSelf().forEach(dependency -> {
            JavaClass targetClass = dependency.getTargetClass();
            String target = targetClass.getName();
            String targetPkg = targetClass.getPackageName();

            if (isDomain) {
                if (DOMAIN_FORBIDDEN_PREFIXES.stream().anyMatch(target::startsWith)
                        || isFeatureSubpackage(targetPkg, "app")
                        || isFeatureSubpackage(targetPkg, "adapter")) {
                    violations.add("Domain purity violation: " + source.getName() + " -> " + target
                            + ". Fix: Keep domain pure Java 27 with zero Spring/JDBC/HTTP/app/adapter imports.");
                }
            }

            if (isContract && CONTRACT_FORBIDDEN_PREFIXES.stream().anyMatch(target::startsWith)) {
                violations.add("Contract purity violation: " + source.getName() + " -> " + target
                        + ". Fix: Keep platform.contract framework-neutral and independent of features or adapters.");
            }

            if (isFeatureApp) {
                if (APP_FORBIDDEN_PREFIXES.stream().anyMatch(target::startsWith)
                        || isFeatureSubpackage(targetPkg, "adapter")) {
                    violations.add("Application layer leak: " + source.getName() + " -> " + target
                            + ". Fix: Define an interface port in domain or app and implement it inside features."
                            + sourceFeature + ".adapter.");
                }
            }

            // Cross-feature isolation: feature A cannot couple to feature B's adapter or internal domain repositories.
            String targetFeature = extractFeatureName(targetPkg);
            if (sourceFeature != null && targetFeature != null && !sourceFeature.equals(targetFeature)) {
                if (isFeatureSubpackage(targetPkg, "adapter")
                        || (isFeatureSubpackage(targetPkg, "domain") && targetClass.getSimpleName().endsWith("Repository"))) {
                    violations.add("Cross-feature encapsulation violation: " + source.getName() + " -> " + target
                            + ". Fix: Feature '" + sourceFeature + "' must not access internal adapters or repositories of feature '"
                            + targetFeature + "'; collaborate via features." + targetFeature + ".app contracts or domain events.");
                }
            }

            // Feature code must use TenantJdbcSupport rather than raw JdbcClient/JdbcTemplate/DataSource.
            if (sourceFeature != null && RAW_JDBC_TYPES.contains(target)) {
                violations.add("Unscoped JDBC access: " + source.getName() + " -> " + target
                        + ". Fix: Inject TenantJdbcSupport from platform.persistence so every SQL statement binds TenantId.");
            }

            // Controllers must delegate to app use cases rather than touching domain aggregates/repositories or persistence.
            if (isController(source)
                    && (isFeatureSubpackage(targetPkg, "domain")
                    || inPackage(targetPkg, ROOT_PACKAGE + ".platform.persistence")
                    || target.startsWith("org.springframework.jdbc.")
                    || target.startsWith("java.sql."))) {
                violations.add("REST controller bypasses use-case boundary: " + source.getName() + " -> " + target
                        + ". Fix: Inject a @Service use-case class from features.<feature>.app and pass @CurrentCaller AuthenticatedCaller.");
            }
        });
    }

    static void inspectAggregateMutators(JavaClass source, List<String> violations) {
        if (!source.isAssignableTo(AggregateRoot.class) && !isFeatureSubpackage(source.getPackageName(), "domain")) {
            return;
        }
        if (source.isRecord() || source.isEnum() || source.isInterface()) {
            return;
        }
        source.getAllMethods().stream()
                .filter(method -> !method.getOwner().getName().equals(Object.class.getName()))
                .filter(method -> !method.getOwner().getName().startsWith("java.lang."))
                .filter(method -> method.getModifiers().contains(JavaModifier.PUBLIC))
                .filter(method -> method.getName().matches("set[A-Z].*"))
                .forEach(method -> violations.add("Domain entity exposes public setter: " + method.getFullName()
                        + ". Fix: Replace setters with intention-revealing domain methods and restore DB state via reconstitute(Snapshot)."));
    }

    static void inspectAdapterVisibility(JavaClass source, List<String> violations) {
        if (!isFeatureSubpackage(source.getPackageName(), "adapter")
                || source.getSimpleName().equals("package-info")
                || source.isNestedClass()
                || source.isAnonymousClass()
                || source.getModifiers().contains(JavaModifier.SYNTHETIC)) {
            return;
        }
        if (source.getModifiers().contains(JavaModifier.PUBLIC)) {
            violations.add("Public feature adapter: " + source.getName()
                    + ". Fix: Remove the 'public' modifier so adapter implementations stay package-private inside "
                    + source.getPackageName() + ".");
        }
    }

    static void inspectTenantScopedPersistence(JavaClass source, List<String> violations) {
        String pkg = source.getPackageName();
        if (extractFeatureName(pkg) == null) {
            return;
        }
        boolean isRepositoryPort = source.isInterface()
                && source.getSimpleName().endsWith("Repository")
                && (isFeatureSubpackage(pkg, "domain") || isFeatureSubpackage(pkg, "app"));
        boolean isRepositoryAdapter = !source.isInterface()
                && isFeatureSubpackage(pkg, "adapter")
                && (source.isAnnotatedWith("org.springframework.stereotype.Repository")
                || source.getDirectDependenciesFromSelf().stream()
                .anyMatch(dep -> dep.getTargetClass().getName().equals(TenantJdbcSupport.class.getName())));

        if (!isRepositoryPort && !isRepositoryAdapter) {
            return;
        }

        for (JavaMethod method : source.getMethods()) {
            if (method.getModifiers().contains(JavaModifier.PRIVATE)
                    || method.getModifiers().contains(JavaModifier.STATIC)
                    || method.getModifiers().contains(JavaModifier.SYNTHETIC)
                    || method.getModifiers().contains(JavaModifier.BRIDGE)) {
                continue;
            }
            boolean hasTenantId = method.getRawParameterTypes().stream()
                    .anyMatch(param -> param.getName().equals(TenantId.class.getName()));
            if (!hasTenantId) {
                violations.add("Repository method missing TenantId scope: " + method.getFullName()
                        + ". Fix: Add TenantId as an explicit parameter and filter your SQL query/update with tenant_id = :tenantId.");
            }
        }
    }

    private static boolean isController(JavaClass source) {
        return source.isAnnotatedWith("org.springframework.stereotype.Controller")
                || source.isMetaAnnotatedWith("org.springframework.stereotype.Controller");
    }

    private static boolean inPackage(String actual, String expected) {
        return actual.equals(expected) || actual.startsWith(expected + ".");
    }

    private static String extractFeatureName(String packageName) {
        if (!packageName.startsWith(FEATURES_PREFIX)) {
            return null;
        }
        String remainder = packageName.substring(FEATURES_PREFIX.length());
        int dot = remainder.indexOf('.');
        return dot < 0 ? remainder : remainder.substring(0, dot);
    }

    private static boolean isFeatureSubpackage(String packageName, String layer) {
        String feature = extractFeatureName(packageName);
        if (feature == null || feature.isEmpty()) {
            return false;
        }
        String layerRoot = FEATURES_PREFIX + feature + "." + layer;
        return inPackage(packageName, layerRoot);
    }

    private static void assertLayerPresent(JavaClasses classes, String packageSuffix, List<String> violations) {
        String expected = ROOT_PACKAGE + packageSuffix;
        boolean present = classes.stream()
                .anyMatch(javaClass -> inPackage(javaClass.getPackageName(), expected));
        if (!present) {
            violations.add("No compiled classes found for required platform package " + expected);
        }
    }
}
