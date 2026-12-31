package com.minos.application;

import com.minos.application.HealthSection.Available;
import com.minos.application.HealthSection.Unavailable;
import com.minos.application.HealthSection.UnavailableReason;
import com.minos.application.ProjectHealthReport.ActivityHealth;
import com.minos.application.ProjectHealthReport.ArchitectureHealth;
import com.minos.application.ProjectHealthReport.FreshnessHealth;
import com.minos.application.SnapshotFreshness.Compared;
import com.minos.application.SnapshotFreshness.Unknown;
import com.minos.application.SnapshotFreshness.UnknownReason;
import com.minos.architecture.ArchitectureCheckReport;
import com.minos.architecture.ArchitectureProjectView;
import com.minos.architecture.ArchitectureRuleChecker;
import com.minos.architecture.ArchitectureRules;
import com.minos.architecture.ArchitectureViolation;
import com.minos.architecture.ArchitectureViolation.Type;
import com.minos.architecture.ProjectArchitectureViewQuery;
import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.NotAGitRepositoryException;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Puts existing facts on one page and derives nothing from them. The cycles, the rules and the share of the activity
 * come from a single read of the active snapshot, so they cannot be about two of them.
 */
public final class ProjectHealthService implements ProjectHealthQuery {

    /** Most modules the page lists; {@code hotspots} gives them all. */
    public static final int MAX_MODULES = 10;

    /** The limitations of the Git reader that tell files left out while neither truncation flag is raised. */
    private static final Set<String> ACTIVITY_LEFT_OUT =
            Set.of("DIFF_SCAN_TRUNCATED", "PATHS_TRUNCATED", "FILE_TRACKING_TRUNCATED");

    /** Compares the tree of a project with its active snapshot. */
    @FunctionalInterface
    interface FreshnessRead {
        SnapshotFreshness of(String projectIdentifier) throws IOException;
    }

    /** The identifier of the active snapshot, without its content. */
    @FunctionalInterface
    interface ActiveSnapshotRead {
        Optional<String> of(UUID projectId) throws IOException;
    }

    private final ProjectArchitectureViewQuery architecture;
    private final ProjectGitQuery git;
    private final FreshnessRead freshness;
    private final ActiveSnapshotRead activeSnapshot;
    private final Clock clock;
    private final ArchitectureRuleChecker ruleChecker = new ArchitectureRuleChecker();

    ProjectHealthService(ProjectArchitectureViewQuery architecture, ProjectGitQuery git, FreshnessRead freshness,
                         ActiveSnapshotRead activeSnapshot, Clock clock) {
        this.architecture = Objects.requireNonNull(architecture, "architecture");
        this.git = Objects.requireNonNull(git, "git");
        this.freshness = Objects.requireNonNull(freshness, "freshness");
        this.activeSnapshot = Objects.requireNonNull(activeSnapshot, "activeSnapshot");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    @Override
    public ProjectHealthReport health(String projectIdentifier, HealthRequest request) throws IOException {
        ArchitectureProjectView project = architecture.getArchitectureProjectView(projectIdentifier);
        String projectId = project.architecture().projectId();
        String snapshotId = project.architecture().snapshotId();
        // The rules come first: a rule that names an unknown module fails before the history is read.
        HealthSection<ArchitectureHealth> graph = architecture(project, request.rules());
        return new ProjectHealthReport(projectId, snapshotId, graph, activity(project, request.days()),
                request.freshness() ? freshness(projectId, snapshotId) : new Unavailable<>(UnavailableReason.NOT_REQUESTED));
    }

    private HealthSection<ArchitectureHealth> architecture(ArchitectureProjectView project, ArchitectureRules rules) {
        if (!project.recordsModules()) {
            return new Unavailable<>(UnavailableReason.NO_MODULE_IN_SNAPSHOT);
        }
        ArchitectureCheckReport checked = ruleChecker.check(project.architecture().overview(),
                project.architecture().dependencies(), new ArchitectureRules(rules.forbidden(), true));
        return new Available<>(new ArchitectureHealth(
                ofType(checked, Type.MODULE_CYCLE),
                rules.forbidden().size(),
                ofType(checked, Type.FORBIDDEN_DEPENDENCY),
                checked.unassignedDependencyCount()), checked.limitations());
    }

    private static List<ArchitectureViolation> ofType(ArchitectureCheckReport checked, Type type) {
        return checked.violations().stream().filter(violation -> violation.type() == type).toList();
    }

    private HealthSection<ActivityHealth> activity(ArchitectureProjectView project, int days) throws IOException {
        ActivityQuery query = new ActivityQuery(clock.instant().minus(Duration.ofDays(days)),
                GitActivityLimits.DEFAULT_COMMITS, GitActivityLimits.DEFAULT_FILES, GitActivityLimits.DEFAULT_ZONE_DEPTH);
        ActivityReport read;
        try {
            read = git.analyze(project.projectRoot(), query);
        } catch (NotAGitRepositoryException outside) {
            return new Unavailable<>(UnavailableReason.NOT_A_GIT_REPOSITORY);
        } catch (Exception refused) {
            // The Git port propagates every failure of its library unchanged: none of them may fail the other sections.
            // The reason is the whole answer; hotspots fails with the cause.
            return new Unavailable<>(UnavailableReason.GIT_ACTIVITY_REFUSED);
        }
        // Outside the block above: a failure of this step is one of MINOS, not a refusal of the repository.
        ProjectHotspotReport report = ProjectHotspotService.distribute(project, query, read);
        List<ModuleHotspot> changed =
                report.modules().stream().filter(module -> module.commitTouches() > 0).toList();
        boolean activityLeftOut = report.historyTruncated() || report.filesTruncated()
                || report.limitations().stream().anyMatch(ACTIVITY_LEFT_OUT::contains);
        return new Available<>(new ActivityHealth(days, report.historyTruncated(), report.filesTruncated(),
                report.modules().size(), changed.size(), activityLeftOut, changed.stream().limit(MAX_MODULES).toList(),
                report.unassigned()), report.limitations());
    }

    private HealthSection<FreshnessHealth> freshness(String projectId, String snapshotId) throws IOException {
        SnapshotFreshness answer;
        try {
            answer = freshness.of(projectId);
        } catch (ProjectTreeUnreadableException unreadable) {
            return new Unavailable<>(whileActive(projectId, snapshotId, UnavailableReason.PROJECT_TREE_UNREADABLE));
        }
        return switch (answer) {
            case Compared compared when compared.snapshotId().equals(snapshotId) -> new Available<>(
                    new FreshnessHealth(snapshotId, compared.stale(), compared.addedCount(), compared.modifiedCount(),
                            compared.removedCount()), compared.limitations());
            case Compared other -> new Unavailable<>(UnavailableReason.SNAPSHOT_CHANGED);
            case Unknown unknown -> new Unavailable<>(whileActive(projectId, snapshotId, reason(unknown.reason())));
        };
    }

    /** A missing freshness names no snapshot: its reason is about this one only if it still is the active one. */
    private UnavailableReason whileActive(String projectId, String snapshotId, UnavailableReason reason)
            throws IOException {
        return activeSnapshot.of(UUID.fromString(projectId)).filter(snapshotId::equals).isPresent()
                ? reason : UnavailableReason.SNAPSHOT_CHANGED;
    }

    private static UnavailableReason reason(UnknownReason unknown) {
        return switch (unknown) {
            case NO_ACTIVE_SNAPSHOT -> UnavailableReason.NO_ACTIVE_SNAPSHOT;
            case NO_FINGERPRINT_BASELINE -> UnavailableReason.NO_FINGERPRINT_BASELINE;
            case FINGERPRINT_BASELINE_UNREADABLE -> UnavailableReason.FINGERPRINT_BASELINE_UNREADABLE;
            case PROJECT_ROOT_UNAVAILABLE -> UnavailableReason.PROJECT_ROOT_UNAVAILABLE;
        };
    }
}
