package com.minos.application;

import com.minos.architecture.ArchitectureProjectView;
import com.minos.architecture.ModuleGraphFixture;
import com.minos.domain.InformationNature;
import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.FileActivity;
import com.minos.domain.git.RepositoryView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Git activity of a project folded into its modules, next to their centrality. */
class ProjectHotspotServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T08:00:00Z");
    private static final ActivityQuery QUERY = new ActivityQuery(NOW.minusSeconds(86_400), 100, 50, 2);

    @TempDir
    Path temp;

    private Path workTree;
    private Path projectRoot;
    private boolean historyTruncated;
    private boolean filesTruncated;
    private List<String> gitLimitations = List.of();
    private final List<ActivityQuery> queries = new ArrayList<>();
    private final List<Path> analyzedRoots = new ArrayList<>();

    @BeforeEach
    void theProjectIsTheRootOfItsRepository() throws IOException {
        workTree = Files.createDirectories(temp.resolve("repository")).toRealPath();
        projectRoot = workTree;
    }

    @Test
    void theMostChangedModuleComesFirstWithItsCentrality() throws Exception {
        ProjectHotspotReport report = analyze(ModuleGraphFixture.of("packages/api", "packages/db")
                        .dependencies("packages/api", "packages/db", 2),
                file("packages/api/a.ts", 2, 5), file("packages/api/b.ts", 1, 9));

        assertEquals(List.of(
                new ModuleHotspot("packages/api", "packages/api", 3, 2, NOW.plusSeconds(9), 0, 1, 0,
                        InformationNature.FACTUAL, InformationNature.DERIVED),
                new ModuleHotspot("packages/db", "packages/db", 0, 0, null, 1, 0, 2,
                        InformationNature.FACTUAL, InformationNature.DERIVED)), report.modules());
        assertEquals(new UnassignedActivity(0, 0), report.unassigned());
        assertEquals(ModuleGraphFixture.PROJECT_ID.toString(), report.projectId());
        assertEquals(ModuleGraphFixture.SNAPSHOT_ID, report.snapshotId());
    }

    /** The order is the activity, then the path: the most depended-upon module has no privilege. */
    @Test
    void modulesOfEqualActivityAreOrderedByPathWhateverTheirCentrality() throws Exception {
        ProjectHotspotReport report = analyze(ModuleGraphFixture.of("c", "a", "b").dependency("a", "c"),
                file("b/x.ts", 1, 0));

        assertEquals(List.of("b", "a", "c"), paths(report));
    }

    @Test
    void aFileBelongsToTheDeepestModuleThatContainsIt() throws Exception {
        ProjectHotspotReport report = analyze(ModuleGraphFixture.of("app", "app/plugins/x"),
                file("app/plugins/x/src/a.ts", 4, 0), file("app/plugins/y.ts", 1, 0));

        assertEquals(4, module(report, "app/plugins/x").commitTouches());
        assertEquals(1, module(report, "app").commitTouches());
    }

    @Test
    void aSharedNamePrefixIsNotADirectory() throws Exception {
        ProjectHotspotReport report = analyze(ModuleGraphFixture.of("core", "core-utils"),
                file("core-utils/a.ts", 1, 0), file("core.ts", 1, 0));

        assertEquals(1, module(report, "core-utils").commitTouches());
        assertEquals(0, module(report, "core").commitTouches());
        assertEquals(new UnassignedActivity(1, 1), report.unassigned());
    }

    /** A submodule is one entry named like its directory: a change of the link is not a file of the module. */
    @Test
    void anEntryNamedLikeAModuleIsNotAFileOfThatModule() throws Exception {
        ProjectHotspotReport report = analyze(ModuleGraphFixture.of("libs/shared"), file("libs/shared", 2, 0));

        assertEquals(0, module(report, "libs/shared").commitTouches());
        assertEquals(new UnassignedActivity(2, 1), report.unassigned());
    }

    @Test
    void theRootModuleTakesWhatNoOtherModuleContains() throws Exception {
        ProjectHotspotReport report = analyze(ModuleGraphFixture.of("", "packages/api"),
                file("README.md", 1, 0), file("packages/api/a.ts", 1, 0), file("tools/x/y.sh", 2, 0));

        assertEquals(3, module(report, "").commitTouches());
        assertEquals(1, module(report, "packages/api").commitTouches());
        assertEquals(new UnassignedActivity(0, 0), report.unassigned());
    }

    @Test
    void aFileOutsideEveryModuleIsCountedApartAndTheSumIsKept() throws Exception {
        FileActivity[] files = {file("README.md", 1, 0), file("packages/api/a.ts", 3, 0), file("packages/db/b.ts", 2, 0)};

        ProjectHotspotReport report = analyze(ModuleGraphFixture.of("packages/api", "packages/db"), files);

        assertEquals(new UnassignedActivity(1, 1), report.unassigned());
        assertEquals(6, touches(report));
    }

    /** Git counts from the root of the repository, a module path from the root of the project. */
    @Test
    void aProjectBelowTheRootOfItsRepositoryKeepsItsModules() throws Exception {
        projectRoot = Files.createDirectories(workTree.resolve("services/shop"));
        gitLimitations = List.of("REPOSITORY_ABOVE_PROJECT_ROOT");

        ProjectHotspotReport report = analyze(ModuleGraphFixture.of("", "api"),
                file("services/shop/api/a.ts", 3, 0), file("services/shop/README.md", 1, 0),
                file("services/shop-admin/api/a.ts", 5, 0), file("api/a.ts", 7, 0));

        assertEquals(3, module(report, "api").commitTouches());
        assertEquals(1, module(report, "").commitTouches());
        assertEquals(new UnassignedActivity(12, 2), report.unassigned());
        assertEquals(16, touches(report));
        assertTrue(report.limitations().contains("REPOSITORY_ABOVE_PROJECT_ROOT"), report.limitations().toString());
    }

    /** The configuration of a repository can name another work tree: none of its files is then in the project. */
    @Test
    void aWorkTreeThatDoesNotContainTheProjectGivesItsModulesNothing() throws Exception {
        projectRoot = Files.createDirectories(temp.resolve("elsewhere"));

        ProjectHotspotReport report = analyze(ModuleGraphFixture.of("", "api"), file("api/a.ts", 2, 0));

        assertEquals(new UnassignedActivity(2, 1), report.unassigned());
        assertEquals(0, module(report, "").commitTouches() + module(report, "api").commitTouches());
    }

    @Test
    void aSnapshotThatRecordsNoModuleLeavesTheWholeActivityUnassigned() throws Exception {
        for (ModuleGraphFixture project : List.of(ModuleGraphFixture.withoutModuleAttribution("", "api"),
                ModuleGraphFixture.of())) {
            ProjectHotspotReport report = analyze(project, file("api/a.ts", 2, 0), file("README.md", 1, 0));

            assertEquals(List.of(), report.modules());
            assertEquals(new UnassignedActivity(3, 2), report.unassigned());
            assertTrue(report.limitations().contains("NO_MODULE_IN_SNAPSHOT"), report.limitations().toString());
        }
    }

    @Test
    void theLimitationsOfBothSignalsAreRepeatedAfterTheMeaningOfTheActivity() throws Exception {
        gitLimitations = List.of("SHALLOW_HISTORY", "HISTORY_TRUNCATED");

        ProjectHotspotReport report = analyze(ModuleGraphFixture.of("a", "b").occurrenceReference("a", "b"));

        assertEquals(List.of("ACTIVITY_IS_NOT_ARCHITECTURAL_OR_BUSINESS_IMPORTANCE", "SHALLOW_HISTORY",
                "HISTORY_TRUNCATED", "OCCURRENCE_REFERENCES_NOT_PROJECTED"), report.limitations());
    }

    @Test
    void theTruncationsAreThoseOfTheActivityReport() throws Exception {
        assertFalse(analyze(ModuleGraphFixture.of("a")).historyTruncated());
        assertFalse(analyze(ModuleGraphFixture.of("a")).filesTruncated());

        historyTruncated = true;
        assertTrue(analyze(ModuleGraphFixture.of("a")).historyTruncated());
        assertFalse(analyze(ModuleGraphFixture.of("a")).filesTruncated());

        historyTruncated = false;
        filesTruncated = true;
        assertFalse(analyze(ModuleGraphFixture.of("a")).historyTruncated());
        assertTrue(analyze(ModuleGraphFixture.of("a")).filesTruncated());
    }

    @Test
    void theAddressesOfTheAuthorsAreNeverAskedFor() throws Exception {
        ActivityQuery asking = new ActivityQuery(QUERY.since(), 100, 50, 2, true);

        ProjectHotspotReport report = service(ModuleGraphFixture.of("a")).analyzeHotspots("demo", asking);

        assertEquals(List.of(QUERY), queries);
        assertEquals(QUERY, report.query());
        assertEquals(List.of(projectRoot), analyzedRoots);
    }

    /** No component combines the two signals. */
    @Test
    void aLineHasNoCombinedScore() {
        assertEquals(List.of("module", "relativePath", "commitTouches", "changedFileCount", "lastChangedAt",
                        "incomingModuleCount", "outgoingModuleCount", "incomingDependencyCount", "activityNature",
                        "centralityNature"),
                Arrays.stream(ModuleHotspot.class.getRecordComponents()).map(component -> component.getName()).toList());
    }

    /** The surfaces classify a failure by its type: neither read is wrapped, and a refused project is not analyzed. */
    @Test
    void theFailuresOfBothReadsAreThoseOfTheirPorts() {
        IllegalStateException noSnapshot = new IllegalStateException("project has no active code knowledge snapshot");
        IOException unreadable = new IOException("repository unreadable");

        assertSame(noSnapshot, assertThrows(IllegalStateException.class, () -> new ProjectHotspotService(project -> {
            throw noSnapshot;
        }, git(null)).analyzeHotspots("demo", QUERY)));
        assertEquals(List.of(), queries);
        assertSame(unreadable, assertThrows(IOException.class, () -> new ProjectHotspotService(
                project -> ModuleGraphFixture.of("a").view(projectRoot), git(unreadable)).analyzeHotspots("demo", QUERY)));
    }

    @Test
    void aLineIsNeverNegative() {
        assertThrows(IllegalArgumentException.class, () -> new UnassignedActivity(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> new UnassignedActivity(0, -1));
        assertNull(new ModuleHotspot("a", "a", 0, 0, null, 0, 0, 0,
                InformationNature.FACTUAL, InformationNature.DERIVED).lastChangedAt());
    }

    private ProjectHotspotReport analyze(ModuleGraphFixture project, FileActivity... files) throws Exception {
        return service(project, files).analyzeHotspots("demo", QUERY);
    }

    private ProjectHotspotService service(ModuleGraphFixture project, FileActivity... files) {
        ArchitectureProjectView view = project.view(projectRoot);
        return new ProjectHotspotService(identifier -> view, git(null, files));
    }

    private ProjectGitQuery git(Exception failure, FileActivity... files) {
        return new ProjectGitQuery() {
            @Override
            public RepositoryView inspect(Path root) {
                throw new AssertionError("the activity is enough");
            }

            @Override
            public ActivityReport analyze(Path root, ActivityQuery query) throws Exception {
                analyzedRoots.add(root);
                queries.add(query);
                if (failure != null) throw failure;
                RepositoryView repository = new RepositoryView("repo-1", workTree.toString(), null, "main", "abc", false,
                        false, true, gitLimitations);
                return new ActivityReport(repository, query, 1, historyTruncated, filesTruncated, List.of(),
                        List.of(files), List.of(), gitLimitations);
            }
        };
    }

    private static FileActivity file(String path, int commits, int secondsAfterNow) {
        return new FileActivity(path, commits, 1, NOW.plusSeconds(secondsAfterNow), "abc");
    }

    private static ModuleHotspot module(ProjectHotspotReport report, String path) {
        return report.modules().stream().filter(module -> path.equals(module.relativePath())).findFirst().orElseThrow();
    }

    private static List<String> paths(ProjectHotspotReport report) {
        return report.modules().stream().map(ModuleHotspot::relativePath).toList();
    }

    private static int touches(ProjectHotspotReport report) {
        return report.unassigned().commitTouches()
                + report.modules().stream().mapToInt(ModuleHotspot::commitTouches).sum();
    }
}
