package com.minos.impact;

import com.minos.application.resolution.ProjectResolver;
import com.minos.domain.CodeEntityType;
import com.minos.domain.Relationship;
import com.minos.domain.RelationshipKind;
import com.minos.domain.Symbol;
import com.minos.impact.ChangeImpactReport.RelatedTest;
import com.minos.impact.ChangeImpactReport.Source;
import com.minos.impact.ChangedFilesSource.ChangedFiles;
import com.minos.impact.ImpactAnalysisService.ImpactOfRoots;
import com.minos.query.RelationshipResult;
import com.minos.registry.ProjectRegistry;
import com.minos.registry.RegisteredProject;
import com.minos.store.CodeKnowledgeReader;
import com.minos.store.CodeKnowledgeSnapshotStore;
import com.minos.store.SnapshotReadView;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/**
 * The impact of a set of files: the symbols the snapshot has in them are the roots of one impact traversal.
 *
 * <p>A file is a key of the snapshot, never a path to open: a file outside the root of the project, or spelled in
 * another way, has no symbol. The whole answer reads one view, so it describes one snapshot.</p>
 */
public final class ChangeImpactService implements ProjectChangeImpactQuery {

    /** Most symbols one analysis starts from. */
    static final int MAX_ROOT_SYMBOLS = 1_000;

    private static final Comparator<Relationship> STRONGEST_FIRST = Comparator
            .comparingDouble(ImpactAnalysisService::relationshipConfidence).reversed()
            .thenComparing(Relationship::id);

    private final ProjectResolver resolver;
    private final CodeKnowledgeSnapshotStore snapshotStore;
    private final ChangedFilesSource changedFilesSource;
    private final ImpactAnalysisService impactService = new ImpactAnalysisService();

    public ChangeImpactService(
            ProjectRegistry projectRegistry,
            CodeKnowledgeSnapshotStore snapshotStore,
            ChangedFilesSource changedFilesSource
    ) {
        this.resolver = new ProjectResolver(projectRegistry);
        this.snapshotStore = Objects.requireNonNull(snapshotStore, "snapshotStore");
        this.changedFilesSource = Objects.requireNonNull(changedFilesSource, "changedFilesSource");
    }

    @Override
    public ChangeImpactReport analyzeChangeImpact(String projectIdentifier, ChangeImpactRequest request)
            throws IOException {
        Objects.requireNonNull(request, "request");
        RegisteredProject project = resolver.resolve(projectIdentifier);
        SnapshotReadView view = snapshotStore.loadActiveReadView(project.id()).orElseThrow(() ->
                new IllegalStateException("project has no active code knowledge snapshot: " + project.id()));

        Set<ChangeImpactLimitation> cuts = EnumSet.noneOf(ChangeImpactLimitation.class);
        List<String> sourceLimitations = List.of();
        List<String> files;
        if (request.files().isPresent()) {
            files = request.files().get().stream().distinct().sorted().toList();
        } else {
            ChangedFiles changes = changedFilesSource.changedSince(project, view.snapshot().snapshotId());
            files = withinFileLimit(changes, cuts);
            sourceLimitations = changes.limitations();
        }

        Map<String, List<Symbol>> symbolsByFile = projectSymbols(view, new HashSet<>(files));
        Set<String> roots = roots(files, symbolsByFile, cuts);
        ImpactOfRoots impact = impactService.analyzeRoots(view, roots, request.maxDepth(), request.maxResults());
        List<RelatedTest> tests = relatedTests(view, roots, request.maxResults(), cuts);
        return new ChangeImpactReport(
                project.id(),
                view.snapshot().snapshotId(),
                request.files().isPresent() ? Source.FILES_GIVEN : Source.CHANGED_SINCE_INDEX,
                files,
                files.stream().filter(file -> !symbolsByFile.containsKey(file)).toList(),
                roots.size(),
                impact.impacts(),
                tests,
                !cuts.isEmpty() || impact.limitations().contains(ImpactLimitation.MAX_DEPTH_REACHED)
                        || impact.limitations().contains(ImpactLimitation.MAX_RESULTS_REACHED),
                limitations(impact.limitations(), cuts, sourceLimitations));
    }

    /** The indexed files first: an added file has no symbol yet, so it is the one a cut can lose at the least cost. */
    private static List<String> withinFileLimit(ChangedFiles changes, Set<ChangeImpactLimitation> cuts) {
        if (!changes.complete() || changes.indexed().size() + changes.added().size() > ChangeImpactRequest.MAX_FILES) {
            cuts.add(ChangeImpactLimitation.MAX_CHANGED_FILES_REACHED);
        }
        return Stream.concat(changes.indexed().stream(), changes.added().stream())
                .limit(ChangeImpactRequest.MAX_FILES).sorted().toList();
    }

    /** The symbols of the project in {@code files}, generated ones included: a file without any has no entry. */
    private static Map<String, List<Symbol>> projectSymbols(SnapshotReadView view, Set<String> files) {
        Map<String, List<Symbol>> symbolsByFile = new HashMap<>();
        for (Symbol symbol : view.snapshot().symbols()) {
            if (!symbol.external() && symbol.fileId() != null && files.contains(symbol.fileId())) {
                symbolsByFile.computeIfAbsent(symbol.fileId(), ignored -> new ArrayList<>()).add(symbol);
            }
        }
        return symbolsByFile;
    }

    private static Set<String> roots(
            List<String> files, Map<String, List<Symbol>> symbolsByFile, Set<ChangeImpactLimitation> cuts) {
        Set<String> roots = new LinkedHashSet<>();
        for (String file : files) {
            for (Symbol symbol : symbolsByFile.getOrDefault(file, List.of())) {
                if (roots.size() == MAX_ROOT_SYMBOLS) {
                    cuts.add(ChangeImpactLimitation.MAX_ROOT_SYMBOLS_REACHED);
                    return roots;
                }
                roots.add(symbol.id());
            }
        }
        return roots;
    }

    /** Each test once, with its strongest relationship to a root; the best proven tests first. */
    private static List<RelatedTest> relatedTests(
            SnapshotReadView view, Set<String> roots, int maxResults, Set<ChangeImpactLimitation> cuts) {
        Map<String, Relationship> strongest = new HashMap<>();
        for (String root : roots) {
            for (Relationship relationship : view.incomingRelationships().incoming(root)) {
                if (relationship.kind() == RelationshipKind.RELATED_TEST
                        && relationship.source().type() == CodeEntityType.SYMBOL) {
                    strongest.merge(relationship.source().id(), relationship,
                            (known, other) -> STRONGEST_FIRST.compare(known, other) <= 0 ? known : other);
                }
            }
        }
        String projectId = view.snapshot().projectId().toString();
        CodeKnowledgeReader reader = view.reader();
        List<RelatedTest> tests = strongest.values().stream().sorted(STRONGEST_FIRST)
                .flatMap(relationship -> reader.findSymbolById(projectId, relationship.source().id()).stream()
                        .map(test -> new RelatedTest(test, RelationshipResult.from(relationship))))
                .toList();
        if (tests.size() <= maxResults) return tests;
        cuts.add(ChangeImpactLimitation.MAX_RELATED_TESTS_REACHED);
        return tests.subList(0, maxResults);
    }

    private static List<String> limitations(Set<ImpactLimitation> impact, Set<ChangeImpactLimitation> cuts,
                                            List<String> sourceLimitations) {
        Set<ChangeImpactLimitation> own =
                EnumSet.of(ChangeImpactLimitation.ALL_SYMBOLS_OF_A_CHANGED_FILE_ARE_ROOTS_CHANGED_LINES_NOT_MAPPED);
        own.addAll(cuts);
        return Stream.of(impact.stream().map(Enum::name), own.stream().map(Enum::name), sourceLimitations.stream())
                .flatMap(names -> names).toList();
    }
}
