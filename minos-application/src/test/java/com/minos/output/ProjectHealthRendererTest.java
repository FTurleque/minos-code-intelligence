package com.minos.output;

import com.minos.application.HealthSection;
import com.minos.application.HealthSection.Available;
import com.minos.application.HealthSection.Unavailable;
import com.minos.application.HealthSection.UnavailableReason;
import com.minos.application.ModuleHotspot;
import com.minos.application.ProjectHealthReport;
import com.minos.application.ProjectHealthReport.ActivityHealth;
import com.minos.application.ProjectHealthReport.ArchitectureHealth;
import com.minos.application.ProjectHealthReport.FreshnessHealth;
import com.minos.application.UnassignedActivity;
import com.minos.architecture.ArchitectureViolation;
import com.minos.architecture.ArchitectureViolation.Type;
import com.minos.domain.InformationNature;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProjectHealthRendererTest {

    private static final ProjectHealthReport COMPLETE = new ProjectHealthReport("p-1", "s-1",
            new Available<>(new ArchitectureHealth(List.of(violation(Type.MODULE_CYCLE, 3, "a", "b")), 2,
                    List.of(violation(Type.FORBIDDEN_DEPENDENCY, 1, "", "b")), 4), List.of("L1")),
            new Available<>(new ActivityHealth(30, true, false, 12, 11, true, List.of(module("a", 3)),
                    new UnassignedActivity(5, 2)), List.of("L2", "L3")),
            new Available<>(new FreshnessHealth("s-1", true, 1, 2, 3), List.of("L4")));

    @Test
    void theTextHasOneSectionForEachSetOfFacts() {
        assertEquals("""
                project: p-1
                snapshot: "s-1"
                architecture:
                  cycles: 1 observed
                  - "a", "b" dependencies=3
                  forbiddenRulesChecked: 2
                  forbiddenDependencies: 1 observed
                  - "" -> "b" dependencies=1
                  unassignedDependencies: 4
                  limitations: [L1]
                activity:
                  days: 30
                  historyTruncated: true (the counts are lower bounds)
                  filesTruncated: false
                  modules: 1 listed of at least 11 changed (12 in the project)
                  - "a" activity(FACTUAL): commitTouches=3 changedFiles=1 lastChangedAt=2026-12-02T00:00:00Z \
                | centrality(DERIVED): incomingModules=1 outgoingModules=2 incomingDependencies=4
                  unassigned: commitTouches=5 changedFiles=2
                  limitations: [L2, L3]
                freshness:
                  snapshot: "s-1"
                  stale: true
                  files: added=1 modified=2 removed=3
                  limitations: [L4]""", render(COMPLETE, SymbolOutputFormat.TEXT));
    }

    @Test
    void theJsonKeepsTheOrderOfItsKeys() {
        assertEquals("{\"projectId\":\"p-1\",\"snapshotId\":\"s-1\","
                + "\"architecture\":{\"available\":true,"
                + "\"cycles\":[{\"modules\":[\"a\",\"b\"],\"dependencyCount\":3,\"sampleDependencyIds\":[\"r1\"]}],"
                + "\"forbiddenRulesChecked\":2,"
                + "\"forbiddenDependencies\":[{\"modules\":[\"\",\"b\"],\"dependencyCount\":1,"
                + "\"sampleDependencyIds\":[\"r1\"]}],"
                + "\"unassignedDependencyCount\":4,\"limitations\":[\"L1\"]},"
                + "\"activity\":{\"available\":true,\"days\":30,\"historyTruncated\":true,\"filesTruncated\":false,"
                + "\"moduleCount\":12,\"changedModuleCount\":11,\"changedModuleCountIsLowerBound\":true,"
                + "\"modules\":[{\"module\":\"a\",\"relativePath\":\"a\",\"commitTouches\":3,\"changedFileCount\":1,"
                + "\"lastChangedAt\":\"2026-12-02T00:00:00Z\",\"incomingModuleCount\":1,\"outgoingModuleCount\":2,"
                + "\"incomingDependencyCount\":4,\"activityNature\":\"FACTUAL\",\"centralityNature\":\"DERIVED\"}],"
                + "\"unassigned\":{\"commitTouches\":5,\"changedFileCount\":2},\"limitations\":[\"L2\",\"L3\"]},"
                + "\"freshness\":{\"available\":true,\"snapshotId\":\"s-1\",\"stale\":true,\"addedCount\":1,"
                + "\"modifiedCount\":2,\"removedCount\":3,\"limitations\":[\"L4\"]}}",
                render(COMPLETE, SymbolOutputFormat.JSON));
    }

    @Test
    void aSectionWithoutFactsSaysOnlyWhy() {
        ProjectHealthReport none = report(new Unavailable<>(UnavailableReason.NO_MODULE_IN_SNAPSHOT),
                new Unavailable<>(UnavailableReason.NOT_A_GIT_REPOSITORY));

        assertEquals("""
                project: p-1
                snapshot: "s-1"
                architecture: unavailable (NO_MODULE_IN_SNAPSHOT)
                activity: unavailable (NOT_A_GIT_REPOSITORY)
                freshness: unavailable (NOT_REQUESTED)""", render(none, SymbolOutputFormat.TEXT));
        assertEquals("{\"projectId\":\"p-1\",\"snapshotId\":\"s-1\","
                + "\"architecture\":{\"available\":false,\"reason\":\"NO_MODULE_IN_SNAPSHOT\"},"
                + "\"activity\":{\"available\":false,\"reason\":\"NOT_A_GIT_REPOSITORY\"},"
                + "\"freshness\":{\"available\":false,\"reason\":\"NOT_REQUESTED\"}}",
                render(none, SymbolOutputFormat.JSON));
    }

    /** Zero broken rule out of zero must not read like a project that keeps its rules. */
    @Test
    void theAbsenceOfRulesIsSaid() {
        String text = render(report(new Available<>(new ArchitectureHealth(List.of(), 0, List.of(), 0), List.of()),
                new Unavailable<>(UnavailableReason.GIT_ACTIVITY_REFUSED)), SymbolOutputFormat.TEXT);

        assertTrue(text.contains("\n  cycles: 0 observed\n  forbiddenRulesChecked: 0 (no forbidden dependency was given)\n"
                + "  unassignedDependencies: 0\n"), text);
        assertFalse(text.contains("forbiddenDependencies"), text);
    }

    /** The names come from the analysed repository: none can pass for another field, line or section. */
    @Test
    void aHostileNameStaysInsideItsQuotes() {
        String hostile = "a\" dependencies=0\nfreshness: \u001b[2Jok";
        ProjectHealthReport report = new ProjectHealthReport("p-1", "s\nstale: false",
                new Available<>(new ArchitectureHealth(List.of(violation(Type.MODULE_CYCLE, 3, hostile, "b")), 1,
                        List.of(violation(Type.FORBIDDEN_DEPENDENCY, 1, hostile, "b")), 0), List.of()),
                new Available<>(new ActivityHealth(30, false, false, 1, 1, false, List.of(module(hostile, 3)),
                        new UnassignedActivity(0, 0)), List.of()),
                new Available<>(new FreshnessHealth("s\nstale: false", true, 1, 0, 0), List.of()));

        String text = render(report, SymbolOutputFormat.TEXT);

        String quoted = "\"a\\\" dependencies=0\\nfreshness: \\u001b[2Jok\"";
        assertTrue(text.contains("\n  - " + quoted + ", \"b\" dependencies=3\n"), text);
        assertTrue(text.contains("\n  - " + quoted + " -> \"b\" dependencies=1\n"), text);
        assertTrue(text.contains("\n  - " + quoted + " activity(FACTUAL)"), text);
        assertTrue(text.contains("\nsnapshot: \"s\\nstale: false\"\n"), text);
        assertTrue(text.contains("\n  snapshot: \"s\\nstale: false\"\n"), text);
        assertFalse(text.contains("\u001b"), text);
        assertEquals(1, text.lines().filter(line -> line.startsWith("freshness")).count(), text);
    }

    /** The bounded list does not make the page longer than a screen. */
    @Test
    void tenModulesKeepThePageShort() {
        ProjectHealthReport report = new ProjectHealthReport("p-1", "s-1", COMPLETE.architecture(),
                new Available<>(new ActivityHealth(30, false, false, 40, 40, false,
                        IntStream.range(0, 10).mapToObj(index -> module("m" + index, 1)).toList(),
                        new UnassignedActivity(0, 0)), List.of()), COMPLETE.freshness());

        String text = render(report, SymbolOutputFormat.TEXT);
        assertEquals(32, text.lines().count());
        assertTrue(text.contains("\n  modules: 10 listed of 40 changed (40 in the project)\n"), text);
        assertTrue(render(report, SymbolOutputFormat.JSON).contains("\"changedModuleCountIsLowerBound\":false"));
    }

    private static ProjectHealthReport report(
            HealthSection<ArchitectureHealth> architecture, HealthSection<ActivityHealth> activity) {
        return new ProjectHealthReport("p-1", "s-1", architecture, activity,
                new Unavailable<>(UnavailableReason.NOT_REQUESTED));
    }

    private static ArchitectureViolation violation(Type type, int dependencies, String... modules) {
        return new ArchitectureViolation(type, List.of(modules), dependencies, List.of("r1"));
    }

    private static ModuleHotspot module(String path, int touches) {
        return new ModuleHotspot(path, path, touches, 1, Instant.parse("2026-12-02T00:00:00Z"), 1, 2, 4,
                InformationNature.FACTUAL, InformationNature.DERIVED);
    }

    private static String render(ProjectHealthReport report, SymbolOutputFormat format) {
        return ProjectHealthRenderer.render(report, format);
    }
}
