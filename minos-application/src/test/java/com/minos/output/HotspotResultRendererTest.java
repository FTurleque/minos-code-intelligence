package com.minos.output;

import com.minos.application.ModuleHotspot;
import com.minos.application.ProjectHotspotReport;
import com.minos.application.UnassignedActivity;
import com.minos.domain.InformationNature;
import com.minos.domain.git.ActivityQuery;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class HotspotResultRendererTest {

    private static final Instant SINCE = Instant.parse("2026-12-01T00:00:00Z");
    private static final String MEANING = "ACTIVITY_IS_NOT_ARCHITECTURAL_OR_BUSINESS_IMPORTANCE";

    @Test
    void theJsonCarriesBothSignalsWithTheirNature() {
        assertEquals("{\"projectId\":\"p-1\",\"snapshotId\":\"s-1\","
                        + "\"query\":{\"since\":\"2026-12-01T00:00:00Z\",\"maxCommits\":10,\"maxFiles\":20},"
                        + "\"historyTruncated\":true,\"filesTruncated\":false,\"modules\":["
                        + "{\"module\":\"api\",\"relativePath\":\"packages/api\",\"commitTouches\":3,\"changedFileCount\":2,"
                        + "\"lastChangedAt\":\"2026-12-02T00:00:00Z\",\"incomingModuleCount\":1,\"outgoingModuleCount\":4,"
                        + "\"incomingDependencyCount\":7,\"activityNature\":\"FACTUAL\",\"centralityNature\":\"DERIVED\"},"
                        + "{\"module\":\"demo\",\"relativePath\":\"\",\"commitTouches\":0,\"changedFileCount\":0,"
                        + "\"lastChangedAt\":null,\"incomingModuleCount\":0,\"outgoingModuleCount\":0,"
                        + "\"incomingDependencyCount\":0,\"activityNature\":\"FACTUAL\",\"centralityNature\":\"DERIVED\"}],"
                        + "\"unassigned\":{\"commitTouches\":5,\"changedFileCount\":1},\"limitations\":[\"" + MEANING + "\"]}",
                HotspotResultRenderer.render(report(true, false, "packages/api"), SymbolOutputFormat.JSON));
    }

    @Test
    void theTextKeepsTheSignalsApartAndSaysWhatTheActivityIsNot() {
        assertEquals("""
                project: p-1
                snapshot: s-1
                since: 2026-12-01T00:00:00Z
                historyTruncated: false
                filesTruncated: false
                modules: 2
                - "packages/api" activity(FACTUAL): commitTouches=3 changedFiles=2 lastChangedAt=2026-12-02T00:00:00Z \
                | centrality(DERIVED): incomingModules=1 outgoingModules=4 incomingDependencies=7
                - "" activity(FACTUAL): commitTouches=0 changedFiles=0 lastChangedAt=- \
                | centrality(DERIVED): incomingModules=0 outgoingModules=0 incomingDependencies=0
                unassigned: commitTouches=5 changedFiles=1
                limitations: [ACTIVITY_IS_NOT_ARCHITECTURAL_OR_BUSINESS_IMPORTANCE]
                note: activity is factual and is not architectural or business importance""",
                HotspotResultRenderer.render(report(false, false, "packages/api"), SymbolOutputFormat.TEXT));
    }

    @Test
    void aTruncationSaysThatTheCountsAreLowerBounds() {
        List<String> lines = HotspotResultRenderer.render(report(true, true, "a"), SymbolOutputFormat.TEXT).lines().toList();

        assertEquals("historyTruncated: true (the counts are lower bounds)", lines.get(3));
        assertEquals("filesTruncated: true (the counts are lower bounds)", lines.get(4));
    }

    /** A module path comes from the analysed repository: data, never structure nor a terminal command. */
    @Test
    void aModulePathStaysData() {
        String text = HotspotResultRenderer.render(
                report(false, false, "a\u001b[2J\nunassigned: commitTouches=0\u202e"), SymbolOutputFormat.TEXT);

        assertFalse(text.contains("\u001b") || text.contains("\u202e"), text);
        assertEquals(1, text.lines().filter(line -> line.startsWith("unassigned:")).count(), text);
    }

    private static ProjectHotspotReport report(boolean historyTruncated, boolean filesTruncated, String path) {
        return new ProjectHotspotReport("p-1", "s-1", new ActivityQuery(SINCE, 10, 20, 2), historyTruncated, filesTruncated,
                List.of(new ModuleHotspot("api", path, 3, 2, Instant.parse("2026-12-02T00:00:00Z"), 1, 4, 7,
                                InformationNature.FACTUAL, InformationNature.DERIVED),
                        new ModuleHotspot("demo", "", 0, 0, null, 0, 0, 0,
                                InformationNature.FACTUAL, InformationNature.DERIVED)),
                new UnassignedActivity(5, 1), List.of(MEANING));
    }
}
