package com.minos.application;

import com.minos.architecture.ArchitectureIntelligenceView;
import com.minos.architecture.ArchitectureModule;
import com.minos.architecture.ArchitectureModuleCentrality;
import com.minos.architecture.ArchitectureProjectView;
import com.minos.architecture.ProjectArchitectureViewQuery;
import com.minos.domain.InformationNature;
import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.FileActivity;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * Folds the files of a Git activity report into the modules of the architecture view. It composes two existing reads
 * and derives nothing from them: no score, no rank.
 */
public final class ProjectHotspotService implements ProjectHotspotQuery {

    static final String ACTIVITY_IS_NOT_IMPORTANCE = "ACTIVITY_IS_NOT_ARCHITECTURAL_OR_BUSINESS_IMPORTANCE";
    static final String NO_MODULE_IN_SNAPSHOT = "NO_MODULE_IN_SNAPSHOT";
    private static final String SEPARATOR = "/";
    private static final Comparator<ModuleHotspot> MOST_CHANGED_FIRST = Comparator
            .comparingInt(ModuleHotspot::commitTouches).reversed().thenComparing(ModuleHotspot::relativePath);

    private final ProjectArchitectureViewQuery architecture;
    private final ProjectGitQuery git;

    public ProjectHotspotService(ProjectArchitectureViewQuery architecture, ProjectGitQuery git) {
        this.architecture = Objects.requireNonNull(architecture, "architecture");
        this.git = Objects.requireNonNull(git, "git");
    }

    @Override
    public ProjectHotspotReport analyzeHotspots(String projectIdentifier, ActivityQuery query) throws Exception {
        ActivityQuery anonymous =
                new ActivityQuery(query.since(), query.maxCommits(), query.maxFiles(), query.zoneDepth());
        ArchitectureProjectView project = architecture.getArchitectureProjectView(projectIdentifier);
        return distribute(project, anonymous, git.analyze(project.projectRoot(), anonymous));
    }

    /**
     * Gives the files of an activity already read to the modules of a view already read, for a caller that shares that
     * view with other facts.
     *
     * @throws IOException when the root of the project can no longer be resolved
     */
    static ProjectHotspotReport distribute(
            ArchitectureProjectView project, ActivityQuery query, ActivityReport activity) throws IOException {
        ArchitectureIntelligenceView view = project.architecture();
        List<ArchitectureModule> modules = project.recordsModules() ? view.overview().modules() : List.of();
        Map<String, Count> counts = new TreeMap<>();
        modules.forEach(module -> counts.put(module.relativePath(), new Count()));
        Count unassigned = new Count();
        Optional<String> prefix = projectPrefix(project.projectRoot(), Path.of(activity.repository().workTree()));
        for (FileActivity file : activity.files()) {
            prefix.filter(file.path()::startsWith)
                    .map(start -> deepestModule(file.path().substring(start.length()), counts))
                    .orElse(unassigned)
                    .add(file);
        }

        Map<String, ArchitectureModuleCentrality> centrality = view.centrality().modules().stream()
                .collect(Collectors.toMap(ArchitectureModuleCentrality::moduleId, Function.identity()));
        return new ProjectHotspotReport(
                view.projectId(),
                view.snapshotId(),
                query,
                activity.historyTruncated(),
                activity.filesTruncated(),
                modules.stream()
                        .map(module -> hotspot(module, counts.get(module.relativePath()), centrality.get(module.id())))
                        .sorted(MOST_CHANGED_FIRST)
                        .toList(),
                new UnassignedActivity(unassigned.commitTouches, unassigned.changedFiles),
                limitations(modules.isEmpty(), activity, view));
    }

    /**
     * What the paths of the project start with in the repository: Git counts from the root of the work tree, which can be
     * above the project. Empty when the work tree does not contain the project: no file can then be given to a module.
     */
    private static Optional<String> projectPrefix(Path projectRoot, Path workTree) throws IOException {
        Path root = projectRoot.toRealPath();
        if (root.equals(workTree)) {
            return Optional.of("");
        }
        if (!root.startsWith(workTree)) {
            return Optional.empty();
        }
        return Optional.of(StreamSupport.stream(workTree.relativize(root).spliterator(), false)
                .map(Path::toString)
                .collect(Collectors.joining(SEPARATOR, "", SEPARATOR)));
    }

    /** The count of the longest module path among the directories of the file, or {@code null} when none is one. */
    private static Count deepestModule(String file, Map<String, Count> counts) {
        for (int end = file.lastIndexOf('/'); end > 0; end = file.lastIndexOf('/', end - 1)) {
            Count count = counts.get(file.substring(0, end));
            if (count != null) {
                return count;
            }
        }
        return counts.get("");
    }

    private static ModuleHotspot hotspot(ArchitectureModule module, Count count, ArchitectureModuleCentrality centrality) {
        return new ModuleHotspot(
                module.name(),
                module.relativePath(),
                count.commitTouches,
                count.changedFiles,
                count.lastChangedAt,
                centrality.incomingModuleCount(),
                centrality.outgoingModuleCount(),
                centrality.incomingDependencyCount(),
                InformationNature.FACTUAL,
                centrality.nature());
    }

    private static List<String> limitations(boolean noModule, ActivityReport activity, ArchitectureIntelligenceView view) {
        Set<String> limitations = new LinkedHashSet<>();
        limitations.add(ACTIVITY_IS_NOT_IMPORTANCE);
        if (noModule) {
            limitations.add(NO_MODULE_IN_SNAPSHOT);
        }
        limitations.addAll(activity.limitations());
        limitations.addAll(view.dependencies().limitations());
        return List.copyOf(limitations);
    }

    private static final class Count {
        private int commitTouches;
        private int changedFiles;
        private Instant lastChangedAt;

        private void add(FileActivity file) {
            commitTouches += file.commitCount();
            changedFiles++;
            if (lastChangedAt == null || file.lastChangedAt().isAfter(lastChangedAt)) {
                lastChangedAt = file.lastChangedAt();
            }
        }
    }
}
