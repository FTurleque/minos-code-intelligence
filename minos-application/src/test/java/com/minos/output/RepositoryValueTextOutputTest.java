package com.minos.output;

import com.minos.architecture.ArchitectureCentralityService;
import com.minos.architecture.ArchitectureConcentrationService;
import com.minos.architecture.ArchitectureDependencyService;
import com.minos.architecture.ArchitectureIntelligenceService;
import com.minos.architecture.ArchitectureIntelligenceView;
import com.minos.architecture.ArchitectureModule;
import com.minos.architecture.ArchitectureOverview;
import com.minos.architecture.ArchitectureTechnologyService;
import com.minos.architecture.ArchitectureTopologyService;
import com.minos.context.CodeContextResult;
import com.minos.context.CodeSearchResponse;
import com.minos.context.ContextRelationshipResult;
import com.minos.context.SourceExcerpt;
import com.minos.discovery.ProjectDiscovery;
import com.minos.discovery.ProjectDiscovery.BuildSystem;
import com.minos.discovery.ProjectDiscovery.DiscoveredModule;
import com.minos.discovery.ProjectDiscovery.Language;
import com.minos.domain.CodeEntityRef;
import com.minos.domain.CodeEntityType;
import com.minos.domain.Evidence;
import com.minos.domain.EvidenceType;
import com.minos.domain.InformationNature;
import com.minos.domain.OccurrenceRole;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.PositionEncoding;
import com.minos.domain.RelationshipDirection;
import com.minos.domain.RelationshipKind;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.domain.SymbolLocation;
import com.minos.impact.ImpactAnalysisReport;
import com.minos.impact.ImpactAnalysisRequest;
import com.minos.impact.ImpactLevel;
import com.minos.impact.ImpactPathStep;
import com.minos.impact.ImpactedSymbol;
import com.minos.output.ArchitectureResultRenderer.GraphFormat;
import com.minos.output.json.DeterministicJson;
import com.minos.query.RelationshipResult;
import com.minos.query.SymbolResult;
import com.minos.query.UsageResult;
import com.minos.store.CodeKnowledgeSnapshot;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The text reports built here from the values of an analysed repository: no value drives the terminal nor forges a
 * line, an ordinary value is shown unchanged, and JSON and the shared graph keep the original.
 */
class RepositoryValueTextOutputTest {

    private static final String PROJECT_ID = "11111111-1111-1111-1111-111111111111";
    private static final String HOSTILE = "a\u001b[31m\u009b\u2028\tb\nverdict: READY\u202e";
    private static final String NEUTRALISED = "a_[31m___b_verdict: READY_";
    private static final String QUOTED = "a\\u001b[31m\\u009b\\u2028\\tb\\nverdict: READY\\u202e";
    private static final String ORDINARY = "D\u00e9mo C:\\Projets\\mon appli\\\u65e5\u672c \ud83d\ude00";

    /** The reports whose values are written bare, then the ones whose values are written between quotes. */
    private static final Map<String, Function<String, String>> BARE = Map.of(
            "impact", value -> ImpactResultRenderer.render(impact(value), SymbolOutputFormat.TEXT),
            "architecture module", value -> module(architecture(value)));

    private static final Map<String, Function<String, String>> QUOTING = Map.of(
            "find-symbol", value -> SymbolResultRenderer.render(List.of(symbol(value)), SymbolOutputFormat.TEXT),
            "find-usages", value -> CodeIntelligenceResultRenderer.renderUsages(
                    List.of(usage(value)), SymbolOutputFormat.TEXT),
            "relationships", value -> CodeIntelligenceResultRenderer.renderRelationships(
                    List.of(relationship(value)), List.of(), SymbolOutputFormat.TEXT),
            "search", value -> CodeSearchRenderer.render(search(value), SymbolOutputFormat.TEXT),
            "get-source", value -> CodeSearchRenderer.renderSource(source(value), SymbolOutputFormat.TEXT));

    @TestFactory
    Stream<DynamicTest> aControlSequenceInABareValueIsReplaced() {
        return BARE.entrySet().stream().map(report -> DynamicTest.dynamicTest(report.getKey(), () -> {
            String text = report.getValue().apply(HOSTILE);

            assertTrue(text.contains(NEUTRALISED), text);
            assertHarmless(text);
        }));
    }

    @TestFactory
    Stream<DynamicTest> aControlSequenceInAQuotedValueIsEscaped() {
        return QUOTING.entrySet().stream().map(report -> DynamicTest.dynamicTest(report.getKey(), () -> {
            String text = report.getValue().apply(HOSTILE);

            assertTrue(text.contains("\"" + QUOTED), text);
            assertHarmless(text);
        }));
    }

    @TestFactory
    Stream<DynamicTest> anOrdinaryValueIsShownUnchanged() {
        String escaped = ORDINARY.replace("\\", "\\\\");
        return Stream.concat(
                BARE.entrySet().stream().map(report -> DynamicTest.dynamicTest(report.getKey(),
                        () -> assertContains(ORDINARY, report.getValue().apply(ORDINARY)))),
                QUOTING.entrySet().stream().map(report -> DynamicTest.dynamicTest(report.getKey(),
                        () -> assertContains("\"" + escaped, report.getValue().apply(ORDINARY)))));
    }

    @Test
    void aSupplementaryFormatCharacterIsEscapedAsItsSurrogatePair() {
        String text = CodeSearchRenderer.renderSource(source("x" + Character.toString(0xE0001) + "y"),
                SymbolOutputFormat.TEXT);

        assertContains("\"x\\udb40\\udc01y\"", text);
    }

    @ParameterizedTest
    @EnumSource(GraphFormat.class)
    void aGraphForATerminalNeutralisesEveryModuleAndTheSharedGraphIsUnchanged(GraphFormat format) {
        ArchitectureIntelligenceView view = architecture(HOSTILE);
        String terminal = ArchitectureResultRenderer.renderTerminalGraph(view, null, format);
        String shared = ArchitectureResultRenderer.renderGraph(view, null, format);

        assertEquals(3, terminal.split(java.util.regex.Pattern.quote(NEUTRALISED), -1).length - 1,
                "the snapshot, the name and the path of the module: " + terminal);
        assertHarmless(terminal);
        assertContains("a\u001b[31m", shared);
    }

    @ParameterizedTest
    @EnumSource(GraphFormat.class)
    void aGraphForATerminalIsTheSharedGraphForOrdinaryModules(GraphFormat format) {
        ArchitectureIntelligenceView view = architecture(ORDINARY);

        assertEquals(ArchitectureResultRenderer.renderGraph(view, null, format),
                ArchitectureResultRenderer.renderTerminalGraph(view, null, format));
    }

    @Test
    void jsonKeepsTheOriginalValue() {
        String json = ImpactResultRenderer.render(impact(HOSTILE), SymbolOutputFormat.JSON);
        String source = CodeSearchRenderer.renderSource(source(HOSTILE), SymbolOutputFormat.JSON);

        assertContains(DeterministicJson.quote(HOSTILE), json);
        assertContains(DeterministicJson.quote(HOSTILE), source);
    }

    private static String module(ArchitectureIntelligenceView view) {
        return ArchitectureResultRenderer.renderModule(new ArchitectureIntelligenceService().moduleContext(
                view, view.overview().modules().getFirst().id()), SymbolOutputFormat.TEXT);
    }

    private static void assertContains(String expected, String text) {
        assertTrue(text.contains(expected), text);
    }

    private static void assertHarmless(String text) {
        assertTrue(text.codePoints().noneMatch(c -> c != '\n' && Character.isISOControl(c)
                || Character.getType(c) == Character.FORMAT || c == 0x2028 || c == 0x2029), text);
        assertTrue(text.lines().noneMatch(line -> line.startsWith("verdict: READY")), text);
    }

    private static ImpactAnalysisReport impact(String value) {
        Symbol root = domainSymbol("root-id", value);
        ImpactedSymbol impacted = new ImpactedSymbol(domainSymbol("impacted-id", value), ImpactLevel.DIRECT, 1, 0.5,
                List.of(new ImpactPathStep("root-id", "impacted-id", "relation-1", RelationshipKind.CALLS,
                        InformationNature.FACTUAL, 0.5)), false);
        return new ImpactAnalysisReport(UUID.fromString(PROJECT_ID), "snapshot-1", root,
                new ImpactAnalysisRequest("root-id", 2, 10), List.of(impacted), List.of(), List.of());
    }

    private static Symbol domainSymbol(String id, String value) {
        return new Symbol(id, "key", SymbolIdentityQuality.CANONICAL, PROJECT_ID, "main", value, null,
                SymbolKind.CLASS, value, value, null, "java", null, ResolutionStatus.RESOLVED, origin("provider"),
                false, false, Set.of());
    }

    private static SymbolResult symbol(String value) {
        return new SymbolResult(value, value, SymbolIdentityQuality.CANONICAL, PROJECT_ID, value, value,
                SymbolKind.CLASS, value, value, value, value, location(value), ResolutionStatus.RESOLVED,
                origin(value), false, false);
    }

    private static UsageResult usage(String value) {
        return new UsageResult(value, PROJECT_ID, value, location(value), Set.of(OccurrenceRole.CALL),
                ResolutionStatus.RESOLVED, origin(value));
    }

    private static RelationshipResult relationship(String value) {
        CodeEntityRef entity = new CodeEntityRef(CodeEntityType.SYMBOL, value);
        return new RelationshipResult(value, PROJECT_ID, entity, null, value, RelationshipKind.CALLS,
                location(value), ResolutionStatus.UNRESOLVED, InformationNature.FACTUAL, null, origin(value),
                List.of(new Evidence(EvidenceType.OTHER, value, null, null, null, null)));
    }

    private static CodeSearchResponse search(String value) {
        CodeContextResult context = new CodeContextResult(symbol(value), source(value),
                List.of(new ContextRelationshipResult(1, new CodeEntityRef(CodeEntityType.SYMBOL, value),
                        RelationshipDirection.OUTGOING, relationship(value))), List.of(usage(value)), 5, false);
        return new CodeSearchResponse(PROJECT_ID, value, 1, 512, 5, 0, false, List.of(context));
    }

    private static SourceExcerpt source(String value) {
        return new SourceExcerpt(value, 1, 2, value, true, false, 1, 2, 1);
    }

    private static SymbolLocation location(String value) {
        return new SymbolLocation(value, 4, 2, 5, 10, PositionEncoding.UTF16_CODE_UNITS);
    }

    private static Origin origin(String value) {
        return new Origin(value, value, value, value, OriginType.OTHER);
    }

    /**
     * The architecture of a project with one module of a given name and path. The path is set on the module itself, not
     * read from a folder: a file system may refuse these characters.
     */
    private static ArchitectureIntelligenceView architecture(String value) {
        CodeKnowledgeSnapshot snapshot = new CodeKnowledgeSnapshot(UUID.fromString(PROJECT_ID), value,
                List.of(), List.of(), List.of());
        ProjectDiscovery discovery = new ProjectDiscovery(Path.of("."), "demo", Set.of(Language.JAVA),
                Set.of(BuildSystem.MAVEN),
                List.of(new DiscoveredModule(Path.of("module"), "module", Set.of(BuildSystem.MAVEN), List.of())));
        ArchitectureOverview found = new ArchitectureTopologyService().build(discovery, snapshot);
        var graph = new ArchitectureDependencyService().build(discovery, snapshot);
        var concentration = new ArchitectureConcentrationService().analyze(found, graph);
        ArchitectureIntelligenceView view = new ArchitectureIntelligenceService().compose(found, graph, concentration,
                new ArchitectureCentralityService().rank(concentration),
                new ArchitectureTechnologyService().detect(discovery, found));
        ArchitectureModule module = found.modules().getFirst();
        ArchitectureModule shown = new ArchitectureModule(module.id(), value, value, module.buildSystems(),
                module.languages(), module.sourceRootCount(), module.symbolCount(), module.namespaces(),
                module.nature(), module.aggregateNature(), module.evidence());
        ArchitectureOverview overview = new ArchitectureOverview(found.projectId(), found.projectName(),
                found.snapshotId(), found.languages(), found.buildSystems(), found.localSymbolCount(),
                found.externalSymbolCount(), found.relationshipCount(), found.unassignedLocalSymbolCount(),
                List.of(shown), found.nature(), found.evidence());
        return new ArchitectureIntelligenceView(view.projectId(), view.projectName(), view.snapshotId(), overview,
                view.dependencies(), view.concentration(), view.centrality(), view.technologies(), view.nature(),
                view.evidence());
    }
}
