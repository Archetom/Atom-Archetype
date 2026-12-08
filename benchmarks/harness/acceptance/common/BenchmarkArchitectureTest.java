package com.example.benchmark;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Counts the same trusted baseline rules that gate the generated application. */
class BenchmarkArchitectureTest {
    @Test
    void recordsActualArchitectureViolations() throws Exception {
        JavaClasses classes = new ClassFileImporter()
                .withImportOption(ArchitectureBoundaryTest::isProductionLocation)
                .importPackages("com.example.benchmark");
        List<String> violations = new ArrayList<>();
        Method present = ArchitectureBoundaryTest.class.getDeclaredMethod(
                "assertLayerPresent", JavaClasses.class, String.class, List.class);
        present.setAccessible(true);
        for (String layer : List.of(
                ".platform.domain",
                ".platform.contract",
                ".platform.security",
                ".platform.usecase",
                ".platform.persistence",
                ".platform.web")) {
            present.invoke(null, classes, layer, violations);
        }
        for (JavaClass source : classes) {
            ArchitectureBoundaryTest.inspectMagicAndThreadLocals(source, violations);
            ArchitectureBoundaryTest.inspectDependencies(source, violations);
            ArchitectureBoundaryTest.inspectAggregateMutators(source, violations);
            ArchitectureBoundaryTest.inspectAdapterVisibility(source, violations);
            ArchitectureBoundaryTest.inspectTenantScopedPersistence(source, violations);
        }
        int count = new LinkedHashSet<>(violations).size();
        Files.createDirectories(Path.of("target"));
        Files.writeString(Path.of("target", "benchmark-architecture.json"),
                "{\"violationCount\":" + count + "}\n");
        assertTrue(violations.isEmpty(), () -> String.join("\n", violations));
    }
}
