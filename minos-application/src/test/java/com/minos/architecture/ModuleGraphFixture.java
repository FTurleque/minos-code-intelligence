package com.minos.architecture;

import com.minos.discovery.ProjectDiscovery;
import com.minos.discovery.ProjectDiscovery.BuildSystem;
import com.minos.discovery.ProjectDiscovery.DiscoveredModule;
import com.minos.discovery.ProjectDiscovery.Language;
import com.minos.discovery.ProjectDiscovery.SourceRoot;
import com.minos.discovery.ProjectDiscovery.SourceRootKind;
import com.minos.domain.CodeEntityRef;
import com.minos.domain.CodeEntityType;
import com.minos.domain.Evidence;
import com.minos.domain.EvidenceType;
import com.minos.domain.InformationNature;
import com.minos.domain.OccurrenceRole;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.PositionEncoding;
import com.minos.domain.Relationship;
import com.minos.domain.RelationshipKind;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.ResolvedSymbolReference;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.domain.SymbolLocation;
import com.minos.domain.SymbolOccurrence;
import com.minos.query.ModuleFilterGuard;
import com.minos.store.CodeKnowledgeSnapshot;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** A project of one symbol per module, whose module graph is computed by the production services. */
public final class ModuleGraphFixture {

    public static final UUID PROJECT_ID = UUID.fromString("00000000-0000-0000-0000-000000000a5c");
    public static final String SNAPSHOT_ID = "snapshot-rules";
    private static final Origin ORIGIN = new Origin("fixture", "TEST", "1", "run-1", OriginType.DERIVED_BY_MINOS);

    private final List<String> modules;
    private final List<Symbol> symbols = new ArrayList<>();
    private final List<SymbolOccurrence> occurrences = new ArrayList<>();
    private final List<Relationship> relationships = new ArrayList<>();

    private ModuleGraphFixture(List<String> modules, boolean attributed) {
        this.modules = modules;
        for (String module : modules) {
            symbols.add(symbol(module, attributed ? ArchitectureModuleResolver.moduleId(
                    PROJECT_ID.toString(), Path.of(module)) : null, file(module)));
        }
    }

    public static ModuleGraphFixture of(String... modules) {
        return new ModuleGraphFixture(List.of(modules), true);
    }

    /** The snapshot of an imported artifact: its symbols record no module, although the project has some. */
    public static ModuleGraphFixture withoutModuleAttribution(String... modules) {
        return new ModuleGraphFixture(List.of(modules), false);
    }

    public ModuleGraphFixture dependency(String from, String to) {
        return dependencies(from, to, 1);
    }

    public ModuleGraphFixture dependencies(String from, String to, int count) {
        for (int index = 1; index <= count; index++) {
            relationships.add(relationship(from + ">" + to + "#" + index, from, to));
        }
        return this;
    }

    /** A dependency on a symbol that belongs to no module. */
    public ModuleGraphFixture unassignedDependency(String from) {
        if (symbols.stream().noneMatch(symbol -> symbol.id().equals("sym:nowhere"))) {
            symbols.add(symbol("nowhere", null, null));
        }
        relationships.add(relationship(from + ">nowhere", from, "nowhere"));
        return this;
    }

    /** A reference that the index keeps as an occurrence: the module graph does not see it. */
    public ModuleGraphFixture occurrenceReference(String from, String to) {
        occurrences.add(new SymbolOccurrence("occurrence:" + from + ">" + to, PROJECT_ID.toString(),
                new ResolvedSymbolReference("sym:" + to),
                new SymbolLocation(file(from), 5, 0, 5, 3, PositionEncoding.UTF16_CODE_UNITS),
                Set.of(OccurrenceRole.REFERENCE), ResolutionStatus.RESOLVED, ORIGIN, Set.of()));
        return this;
    }

    ProjectDiscovery discovery() {
        return new ProjectDiscovery(Path.of("."), "demo", Set.of(Language.TYPESCRIPT), Set.of(BuildSystem.NPM),
                modules.stream().map(module -> new DiscoveredModule(Path.of(module), module.isEmpty() ? "demo" : module,
                        Set.of(BuildSystem.NPM), List.of(new SourceRoot(
                                Path.of(sources(module)), SourceRootKind.SOURCE, Language.TYPESCRIPT)))).toList());
    }

    CodeKnowledgeSnapshot snapshot() {
        return new CodeKnowledgeSnapshot(PROJECT_ID, SNAPSHOT_ID, symbols, occurrences, relationships);
    }

    ArchitectureCheckReport check(ArchitectureRules rules) {
        return new ArchitectureRuleChecker().check(new ArchitectureTopologyService().build(discovery(), snapshot()),
                new ArchitectureDependencyService().build(discovery(), snapshot()), rules);
    }

    /** What the architecture reads of a project say about this one, whose root is {@code projectRoot}. */
    public ArchitectureProjectView view(Path projectRoot) {
        ArchitectureOverview overview = new ArchitectureTopologyService().build(discovery(), snapshot());
        ArchitectureDependencyGraph graph = new ArchitectureDependencyService().build(discovery(), snapshot());
        ArchitectureConcentrationReport concentration = new ArchitectureConcentrationService().analyze(overview, graph);
        return new ArchitectureProjectView(projectRoot, ModuleFilterGuard.recordsModules(snapshot()),
                new ArchitectureIntelligenceService().compose(overview, graph, concentration,
                        new ArchitectureCentralityService().rank(concentration),
                        new ArchitectureTechnologyService().detect(discovery(), overview)));
    }

    private static String sources(String module) {
        return module.isEmpty() ? "src" : module + "/src";
    }

    private static String file(String module) {
        return sources(module) + "/index.ts";
    }

    private static Symbol symbol(String name, String moduleId, String fileId) {
        return new Symbol("sym:" + name, "key:" + name, SymbolIdentityQuality.STRUCTURAL_FALLBACK, PROJECT_ID.toString(),
                moduleId, fileId, null, SymbolKind.CLASS, "Type", "demo.Type", null, "typescript", null,
                ResolutionStatus.RESOLVED, ORIGIN, false, false, Set.of());
    }

    private static Relationship relationship(String id, String from, String to) {
        CodeEntityRef source = new CodeEntityRef(CodeEntityType.SYMBOL, "sym:" + from);
        CodeEntityRef target = new CodeEntityRef(CodeEntityType.SYMBOL, "sym:" + to);
        return new Relationship("rel:" + id, PROJECT_ID.toString(), source, target, null, RelationshipKind.DEPENDS_ON,
                null, ResolutionStatus.RESOLVED, InformationNature.DERIVED, 1.0, ORIGIN,
                List.of(new Evidence(EvidenceType.DERIVATION_PATH, "fixture", source, target, null, 1.0)));
    }
}
