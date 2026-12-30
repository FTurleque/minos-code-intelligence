package com.minos.application;

import com.minos.application.HealthSection.Available;
import com.minos.application.HealthSection.Unavailable;
import com.minos.application.HealthSection.UnavailableReason;
import com.minos.application.ProjectHealthQuery.HealthRequest;
import com.minos.application.ProjectHealthReport.ActivityHealth;
import com.minos.application.ProjectHealthReport.ArchitectureHealth;
import com.minos.application.ProjectHealthReport.FreshnessHealth;
import com.minos.application.SnapshotFreshness.Compared;
import com.minos.application.SnapshotFreshness.Unknown;
import com.minos.application.SnapshotFreshness.UnknownReason;
import com.minos.architecture.ArchitectureRules;
import com.minos.architecture.ArchitectureRules.ForbiddenDependency;
import com.minos.architecture.ArchitectureRulesException;
import com.minos.architecture.ArchitectureViolation;
import com.minos.architecture.ArchitectureViolation.Type;
import com.minos.architecture.ModuleGraphFixture;
import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.FileActivity;
import com.minos.domain.git.NotAGitRepositoryException;
import com.minos.domain.git.RepositoryView;
import com.minos.domain.git.UnsupportedObjectFormatException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** One page over a project: each section has its facts or the reason why it has none. */
class ProjectHealthServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-26T08:00:00Z");
    private static final String SNAPSHOT = ModuleGraphFixture.SNAPSHOT_ID;
    private static final ArchitectureRules NO_RULES = new ArchitectureRules(List.of(), false);

    @TempDir
    Path temp;

    private Path projectRoot;
    private String workTree;
    private int architectureReads;
    private int freshnessReads;
    private Exception gitFailure;
    private boolean historyTruncated;
    private boolean filesTruncated;
    private List<String> gitLimitations = List.of();
    private SnapshotFreshness freshness = new Compared(SNAPSHOT, 0, 0, 0, false, List.of(), false);
    private IOException freshnessFailure;
    private Optional<String> activeSnapshot = Optional.of(SNAPSHOT);
    private final List<ActivityQuery> gitQueries = new ArrayList<>();

    @BeforeEach
    void aProject() throws IOException {
        projectRoot = Files.createDirectories(temp.resolve("repository")).toRealPath();
        workTree = projectRoot.toString();
    }

    @Test
    void aCycleIsFoundWithoutAnyRuleNextToTheActivityOfItsModules() throws Exception {
        ProjectHealthReport report = health(ModuleGraphFixture.of("a", "b").dependencies("a", "b", 2).dependency("b", "a"),
                NO_RULES, file("a/x.ts", 1), file("b/y.ts", 2));

        assertEquals(ModuleGraphFixture.PROJECT_ID.toString(), report.projectId());
        assertEquals(SNAPSHOT, report.snapshotId());
        ArchitectureHealth architecture = value(report.architecture());
        ArchitectureViolation cycle = architecture.cycles().getFirst();
        assertEquals(1, architecture.cycles().size());
        assertEquals(Type.MODULE_CYCLE, cycle.type());
        assertEquals(List.of("a", "b"), cycle.modules());
        assertEquals(3, cycle.dependencyCount());
        assertEquals(0, architecture.forbiddenRulesChecked());
        assertEquals(List.of(), architecture.forbiddenDependencies());
        assertEquals(List.of("b", "a"), paths(value(report.activity())));
        assertEquals(1, architectureReads);
    }

    /** The three facts come from one read; asking for no cycle in the rules file changes nothing. */
    @Test
    void aBrokenRuleIsApartFromTheCyclesWhateverTheRulesSayOfThem() throws Exception {
        ForbiddenDependency broken = new ForbiddenDependency("a", "b");
        ForbiddenDependency kept = new ForbiddenDependency("c", "a");
        for (boolean acyclic : new boolean[]{true, false}) {
            architectureReads = 0;
            ArchitectureHealth architecture = value(health(ModuleGraphFixture.of("a", "b", "c")
                            .dependency("a", "b").dependency("b", "a").unassignedDependency("a"),
                    new ArchitectureRules(List.of(broken, kept), acyclic)).architecture());

            assertEquals(2, architecture.forbiddenRulesChecked());
            assertEquals(1, architecture.forbiddenDependencies().size());
            assertEquals(Type.FORBIDDEN_DEPENDENCY, architecture.forbiddenDependencies().getFirst().type());
            assertEquals(List.of("a", "b"), architecture.forbiddenDependencies().getFirst().modules());
            assertEquals(List.of(List.of("a", "b")),
                    architecture.cycles().stream().map(ArchitectureViolation::modules).toList());
            assertEquals(1, architecture.unassignedDependencyCount());
            assertEquals(1, architectureReads);
        }
    }

    @Test
    void withoutRuleNorCycleTheLimitationsOfTheGraphRemain() throws Exception {
        ProjectHealthReport report =
                health(ModuleGraphFixture.of("a", "b").dependency("a", "b").occurrenceReference("a", "b"), NO_RULES);

        Available<ArchitectureHealth> architecture = available(report.architecture());
        assertEquals(new ArchitectureHealth(List.of(), 0, List.of(), 0), architecture.value());
        assertEquals(List.of("OCCURRENCE_REFERENCES_NOT_PROJECTED"), architecture.limitations());
    }

    /** A rule that names an unknown module is a mistake of the operator: no section, and the history is not read. */
    @Test
    void aRuleOnAnUnknownModuleFailsBeforeTheHistoryIsRead() {
        ArchitectureRules rules = new ArchitectureRules(List.of(new ForbiddenDependency("a", "nowhere")), false);

        assertThrows(ArchitectureRulesException.class, () -> health(ModuleGraphFixture.of("a"), rules));
        assertEquals(List.of(), gitQueries);
    }

    @Test
    void aSnapshotWithoutModuleHasNoArchitectureAndItsActivityIsOutsideEveryModule() throws Exception {
        ArchitectureRules rules = new ArchitectureRules(List.of(new ForbiddenDependency("a", "nowhere")), false);

        ProjectHealthReport report =
                health(ModuleGraphFixture.withoutModuleAttribution("a", "b"), rules, file("a/x.ts", 2), file("c", 1));

        assertEquals(UnavailableReason.NO_MODULE_IN_SNAPSHOT, reason(report.architecture()));
        Available<ActivityHealth> activity = available(report.activity());
        assertEquals(new ActivityHealth(30, false, false, 0, 0, false, List.of(), new UnassignedActivity(3, 2)),
                activity.value());
        assertTrue(activity.limitations().contains("NO_MODULE_IN_SNAPSHOT"), activity.limitations().toString());
    }

    @Test
    void aProjectOutsideGitKeepsItsCycles() throws Exception {
        gitFailure = new NotAGitRepositoryException("repository");

        ProjectHealthReport report = health(cycle(), NO_RULES);

        assertEquals(UnavailableReason.NOT_A_GIT_REPOSITORY, reason(report.activity()));
        assertEquals(1, value(report.architecture()).cycles().size());
    }

    /** The reason is the only thing the report says of a repository that Git or MINOS refuses to read. */
    @Test
    void aRefusedRepositoryKeepsItsCyclesAndSaysOnlyWhy() throws Exception {
        for (Exception refused : List.of(new IOException("The Git repository is owned by 'someone'"),
                UnsupportedObjectFormatException.sha256(), new IllegalArgumentException("another argument error"),
                new IllegalStateException("unexpected"), new Exception("a checked failure of the Git library"))) {
            gitFailure = refused;

            ProjectHealthReport report = health(cycle(), NO_RULES);

            assertEquals(new Unavailable<ActivityHealth>(UnavailableReason.GIT_ACTIVITY_REFUSED), report.activity());
            assertEquals(1, value(report.architecture()).cycles().size());
        }
    }

    /** What MINOS does with an activity it was given is not a refusal of Git: a defect there fails the report. */
    @Test
    void aFailureAfterTheReadOfTheHistoryIsNotARefusedRepository() {
        workTree = "\0";

        assertThrows(InvalidPathException.class, () -> health(cycle(), NO_RULES, file("a/x.ts", 1)));
    }

    @Test
    void theTenMostChangedModulesAreListedAndTheOthersAreCounted() throws Exception {
        for (int changed : new int[]{9, 10, 11}) {
            String[] modules = IntStream.rangeClosed(1, 12).mapToObj("m%02d"::formatted).toArray(String[]::new);
            FileActivity[] files = IntStream.rangeClosed(1, changed)
                    .mapToObj(index -> file("m%02d/x.ts".formatted(index), index)).toArray(FileActivity[]::new);

            ActivityHealth activity = value(health(ModuleGraphFixture.of(modules), NO_RULES, files).activity());

            assertEquals(12, activity.moduleCount());
            assertEquals(changed, activity.changedModuleCount());
            assertEquals(IntStream.iterate(changed, index -> index - 1).limit(Math.min(changed, 10))
                    .mapToObj("m%02d"::formatted).toList(), paths(activity));
        }
    }

    @Test
    void aModuleWithoutCommitIsCountedAndNotListed() throws Exception {
        ActivityHealth activity =
                value(health(ModuleGraphFixture.of("a", "b"), NO_RULES, file("b/x.ts", 1), file("README.md", 1)).activity());

        assertEquals(List.of("b"), paths(activity));
        assertEquals(2, activity.moduleCount());
        assertEquals(1, activity.changedModuleCount());
        assertEquals(new UnassignedActivity(1, 1), activity.unassigned());
    }

    @Test
    void theWindowIsInDaysTheOtherBoundsAreTheDefaultsAndNoAuthorIsAskedFor() throws Exception {
        for (int days : new int[]{1, GitActivityLimits.MAX_DAYS}) {
            gitQueries.clear();
            ProjectHealthReport report = service(ModuleGraphFixture.of("a"))
                    .health("demo", new HealthRequest(NO_RULES, days, false));

            assertEquals(days, value(report.activity()).days());
            assertEquals(List.of(new ActivityQuery(NOW.minus(Duration.ofDays(days)), GitActivityLimits.DEFAULT_COMMITS,
                    GitActivityLimits.DEFAULT_FILES, GitActivityLimits.DEFAULT_ZONE_DEPTH)), gitQueries);
        }
        assertThrows(IllegalArgumentException.class, () -> new HealthRequest(NO_RULES, 0, false));
        assertThrows(IllegalArgumentException.class,
                () -> new HealthRequest(NO_RULES, GitActivityLimits.MAX_DAYS + 1, false));
    }

    @Test
    void theTruncationsAndTheLimitationsAreThoseOfTheHistory() throws Exception {
        gitLimitations = List.of("SHALLOW_HISTORY");
        for (boolean history : new boolean[]{true, false}) {
            historyTruncated = history;
            filesTruncated = !history;

            Available<ActivityHealth> activity =
                    available(health(ModuleGraphFixture.of("a"), NO_RULES).activity());

            assertEquals(history, activity.value().historyTruncated());
            assertEquals(!history, activity.value().filesTruncated());
            assertEquals(List.of("ACTIVITY_IS_NOT_ARCHITECTURAL_OR_BUSINESS_IMPORTANCE", "SHALLOW_HISTORY"),
                    activity.limitations());
        }
    }

    /** The files left out may be all those of a module, which is then in no list and no count. */
    @Test
    void theNumberOfChangedModulesIsALowerBoundWhenSomeActivityWasLeftOut() throws Exception {
        assertFalse(changedModuleCountIsLowerBound());

        historyTruncated = true;
        assertTrue(changedModuleCountIsLowerBound());

        historyTruncated = false;
        filesTruncated = true;
        assertTrue(changedModuleCountIsLowerBound());

        filesTruncated = false;
        for (String leftOut : List.of("DIFF_SCAN_TRUNCATED", "PATHS_TRUNCATED", "FILE_TRACKING_TRUNCATED")) {
            gitLimitations = List.of("COMMIT_TEXT_TRUNCATED", leftOut);
            assertTrue(changedModuleCountIsLowerBound(), leftOut);
        }
        gitLimitations = List.of("COMMIT_TEXT_TRUNCATED");
        assertFalse(changedModuleCountIsLowerBound());
    }

    @Test
    void theTreeIsNotReadUnlessTheFreshnessIsAskedFor() throws Exception {
        assertEquals(UnavailableReason.NOT_REQUESTED, reason(health(cycle(), NO_RULES).freshness()));
        assertEquals(0, freshnessReads);
    }

    @Test
    void theFreshnessIsThatOfTheSnapshotOfTheReport() throws Exception {
        freshness = new Compared(SNAPSHOT, 1, 2, 3, false, List.of("a/x.ts"), true);

        Available<FreshnessHealth> stale = available(withFreshness().freshness());

        assertEquals(new FreshnessHealth(SNAPSHOT, true, 1, 2, 3), stale.value());
        assertEquals(freshness.limitations(), stale.limitations());
        assertEquals(1, freshnessReads);

        freshness = new Compared(SNAPSHOT, 0, 0, 0, false, List.of(), false);
        assertEquals(new FreshnessHealth(SNAPSHOT, false, 0, 0, 0), value(withFreshness().freshness()));
    }

    @Test
    void aSnapshotPromotedBetweenTheTwoReadsIsNeverComparedInTheNameOfTheReport() throws Exception {
        freshness = new Compared("snapshot-newer", 0, 0, 0, false, List.of(), false);
        activeSnapshot = Optional.of("snapshot-newer");

        ProjectHealthReport report = withFreshness();

        assertEquals(SNAPSHOT, report.snapshotId());
        assertEquals(new Unavailable<FreshnessHealth>(UnavailableReason.SNAPSHOT_CHANGED), report.freshness());
    }

    /** An unknown freshness names no snapshot: the reason is that of the report only while its snapshot is active. */
    @Test
    void anUnknownFreshnessKeepsItsReasonOnlyForTheSnapshotOfTheReport() throws Exception {
        for (UnknownReason unknown : UnknownReason.values()) {
            freshness = new Unknown(unknown);

            activeSnapshot = Optional.of(SNAPSHOT);
            assertEquals(unknown.name(), reason(withFreshness().freshness()).name());

            for (Optional<String> other : List.of(Optional.of("snapshot-newer"), Optional.<String>empty())) {
                activeSnapshot = other;
                assertEquals(UnavailableReason.SNAPSHOT_CHANGED, reason(withFreshness().freshness()));
            }
        }
    }

    /** The files of the project are not the storage of MINOS: only the section that needs them is missing. */
    @Test
    void anUnreadableTreeLeavesTheOtherSections() throws Exception {
        freshnessFailure = new ProjectTreeUnreadableException(new IOException("locked " + projectRoot));

        ProjectHealthReport report = withFreshness();

        assertEquals(new Unavailable<FreshnessHealth>(UnavailableReason.PROJECT_TREE_UNREADABLE), report.freshness());
        assertEquals(1, value(report.architecture()).cycles().size());
        available(report.activity());

        activeSnapshot = Optional.of("snapshot-newer");
        assertEquals(UnavailableReason.SNAPSHOT_CHANGED, reason(withFreshness().freshness()));
    }

    @Test
    void theFailuresOfTheProjectAndOfTheStorageFailTheReport() {
        IllegalStateException noSnapshot = new IllegalStateException("project has no active code knowledge snapshot");
        IOException storage = new IOException("storage unreadable");

        assertSame(noSnapshot, assertThrows(IllegalStateException.class, () -> new ProjectHealthService(project -> {
            throw noSnapshot;
        }, git(), project -> freshness, project -> activeSnapshot, clock())
                .health("demo", new HealthRequest(NO_RULES, 30, true))));
        assertEquals(List.of(), gitQueries);
        assertSame(storage, assertThrows(IOException.class, () -> new ProjectHealthService(
                project -> cycle().view(projectRoot), git(), project -> {
            throw storage;
        }, project -> activeSnapshot, clock())
                .health("demo", new HealthRequest(NO_RULES, 30, true))));
    }

    private static ModuleGraphFixture cycle() {
        return ModuleGraphFixture.of("a", "b").dependency("a", "b").dependency("b", "a");
    }

    private ProjectHealthReport health(ModuleGraphFixture project, ArchitectureRules rules, FileActivity... files)
            throws Exception {
        return service(project, files).health("demo", new HealthRequest(rules, 30, false));
    }

    private boolean changedModuleCountIsLowerBound() throws Exception {
        return value(health(ModuleGraphFixture.of("a"), NO_RULES, file("a/x.ts", 1)).activity())
                .changedModuleCountIsLowerBound();
    }

    private ProjectHealthReport withFreshness() throws Exception {
        return service(cycle()).health("demo", new HealthRequest(NO_RULES, 30, true));
    }

    private ProjectHealthService service(ModuleGraphFixture project, FileActivity... files) {
        return new ProjectHealthService(identifier -> {
            assertEquals("demo", identifier);
            architectureReads++;
            return project.view(projectRoot);
        }, git(files), identifier -> {
            assertEquals(ModuleGraphFixture.PROJECT_ID.toString(), identifier);
            freshnessReads++;
            if (freshnessFailure != null) throw freshnessFailure;
            return freshness;
        }, identifier -> {
            assertEquals(UUID.fromString(ModuleGraphFixture.PROJECT_ID.toString()), identifier);
            return activeSnapshot;
        }, clock());
    }

    private static Clock clock() {
        return Clock.fixed(NOW, ZoneOffset.UTC);
    }

    private ProjectGitQuery git(FileActivity... files) {
        return new ProjectGitQuery() {
            @Override
            public RepositoryView inspect(Path root) {
                throw new AssertionError("the activity is enough");
            }

            @Override
            public ActivityReport analyze(Path root, ActivityQuery query) throws Exception {
                assertEquals(projectRoot, root);
                gitQueries.add(query);
                if (gitFailure != null) throw gitFailure;
                RepositoryView repository = new RepositoryView("repo-1", workTree, null, "main", "abc",
                        false, false, true, gitLimitations);
                return new ActivityReport(repository, query, 1, historyTruncated, filesTruncated, List.of(),
                        List.of(files), List.of(), gitLimitations);
            }
        };
    }

    private static FileActivity file(String path, int commits) {
        return new FileActivity(path, commits, 1, NOW, "abc");
    }

    private static List<String> paths(ActivityHealth activity) {
        return activity.modules().stream().map(ModuleHotspot::relativePath).toList();
    }

    private static <T> Available<T> available(HealthSection<T> section) {
        return switch (section) {
            case Available<T> available -> available;
            case Unavailable<T> unavailable -> throw new AssertionError(unavailable.reason());
        };
    }

    private static <T> T value(HealthSection<T> section) {
        return available(section).value();
    }

    private static <T> UnavailableReason reason(HealthSection<T> section) {
        return switch (section) {
            case Available<T> available -> throw new AssertionError(available.value());
            case Unavailable<T> unavailable -> unavailable.reason();
        };
    }
}
