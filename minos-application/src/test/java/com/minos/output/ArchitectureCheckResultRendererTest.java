package com.minos.output;

import com.minos.architecture.ArchitectureCheckReport;
import com.minos.architecture.ArchitectureViolation;
import com.minos.architecture.ArchitectureViolation.Type;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArchitectureCheckResultRendererTest {

    private static final ArchitectureCheckReport BROKEN = report(3,
            new ArchitectureViolation(Type.FORBIDDEN_DEPENDENCY, List.of("packages/api", ""), 7, List.of("r1", "r2")),
            new ArchitectureViolation(Type.MODULE_CYCLE, List.of("a", "b", "c"), 3, List.of("r3")));

    @Test
    void theJsonCarriesEachViolationThenWhatTheGraphDoesNotSee() {
        assertEquals("{\"projectId\":\"p-1\",\"snapshotId\":\"s-1\",\"rulesChecked\":3,\"violations\":["
                        + "{\"type\":\"FORBIDDEN_DEPENDENCY\",\"modules\":[\"packages/api\",\"\"],\"dependencyCount\":7,"
                        + "\"sampleDependencyIds\":[\"r1\",\"r2\"]},"
                        + "{\"type\":\"MODULE_CYCLE\",\"modules\":[\"a\",\"b\",\"c\"],\"dependencyCount\":3,"
                        + "\"sampleDependencyIds\":[\"r3\"]}],\"unassignedDependencyCount\":2,\"limitations\":[\"L1\"],"
                        + "\"verdict\":\"VIOLATIONS\"}",
                ArchitectureCheckResultRenderer.render(BROKEN, SymbolOutputFormat.JSON));
    }

    @Test
    void theTextNamesEachRuleAndEndsWithTheVerdict() {
        assertEquals("""
                project: p-1
                snapshot: s-1
                rulesChecked: 3
                violations: 2
                - FORBIDDEN_DEPENDENCY "packages/api" -> "" dependencies=7 samples=[r1, r2]
                - MODULE_CYCLE "a", "b", "c" dependencies=3 samples=[r3]
                unassignedDependencies: 2
                limitations: [L1]
                verdict: VIOLATIONS""", ArchitectureCheckResultRenderer.render(BROKEN, SymbolOutputFormat.TEXT));
    }

    @Test
    void theVerdictWithoutAViolationIsAnObservationAndSaysWhenNothingWasChecked() {
        assertTrue(ArchitectureCheckResultRenderer.render(report(1), SymbolOutputFormat.TEXT)
                .endsWith("\nverdict: NO_VIOLATION_OBSERVED"));
        assertTrue(ArchitectureCheckResultRenderer.render(report(0), SymbolOutputFormat.TEXT)
                .endsWith("\nverdict: NO_VIOLATION_OBSERVED (no rule checked)"));
        String json = ArchitectureCheckResultRenderer.render(report(0), SymbolOutputFormat.JSON);
        assertTrue(json.contains("\"rulesChecked\":0"), json);
        assertTrue(json.endsWith("\"verdict\":\"NO_VIOLATION_OBSERVED\"}"), json);
    }

    /** The values of a published enumeration are part of the contract. */
    @Test
    void thePublishedConstantsAreStable() {
        assertEquals(List.of("FORBIDDEN_DEPENDENCY", "MODULE_CYCLE"), Arrays.stream(Type.values()).map(Enum::name).toList());
        assertEquals(List.of("VIOLATIONS", "NO_VIOLATION_OBSERVED"),
                Arrays.stream(ArchitectureCheckReport.Verdict.values()).map(Enum::name).toList());
    }

    /** A module path comes from the analysed repository: data, never structure nor a terminal command. */
    @Test
    void aModulePathStaysData() {
        ArchitectureCheckReport hostile = report(1, new ArchitectureViolation(Type.FORBIDDEN_DEPENDENCY,
                List.of("a\u001b[2J\nverdict: NO_VIOLATION_OBSERVED", "b\u202e"), 1, List.of("r1")));

        String text = ArchitectureCheckResultRenderer.render(hostile, SymbolOutputFormat.TEXT);

        assertFalse(text.contains("\u001b") || text.contains("\u202e"), text);
        assertEquals(List.of("verdict: VIOLATIONS"), text.lines().filter(line -> line.startsWith("verdict:")).toList());
    }

    private static ArchitectureCheckReport report(int rulesChecked, ArchitectureViolation... violations) {
        return new ArchitectureCheckReport("p-1", "s-1", rulesChecked, List.of(violations), 2, List.of("L1"));
    }
}
