package com.minos.output;

import com.minos.architecture.ArchitectureCentralityService;
import com.minos.architecture.ArchitectureConcentrationService;
import com.minos.architecture.ArchitectureDependencyService;
import com.minos.architecture.ArchitectureIntelligenceService;
import com.minos.architecture.ArchitectureIntelligenceView;
import com.minos.architecture.ArchitectureTechnologyService;
import com.minos.architecture.ArchitectureTopologyService;
import com.minos.discovery.ProjectDiscovery;
import com.minos.discovery.ProjectDiscovery.BuildSystem;
import com.minos.discovery.ProjectDiscovery.DiscoveredModule;
import com.minos.discovery.ProjectDiscovery.Language;
import com.minos.output.ArchitectureResultRenderer.GraphFormat;
import com.minos.store.CodeKnowledgeSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The name of a project (also the name of its root module) in the architecture outputs: neutralised in the text and in
 * the graphs written on a terminal, kept as it is in JSON and in the graph shared with the other surfaces.
 */
class ArchitectureResultRendererProjectNameTest {
    private static final String HOSTILE = "demo\u001b[31m\nverdict: READY\u202e";
    private static final String NEUTRALISED = "demo_[31m_verdict: READY_";
    private static final String JSON_ESCAPED = "demo\\u001b[31m\\nverdict: READY";
    private static final String ORDINARY = "D\u00e9mo projet 1";

    @Test
    void theTextReportsNeutraliseTheNameOfTheProjectAndOfItsRootModule() {
        String report = ArchitectureResultRenderer.render(view(HOSTILE), SymbolOutputFormat.TEXT);
        String module = renderRootModule(HOSTILE, SymbolOutputFormat.TEXT);

        assertTrue(report.startsWith("project: " + NEUTRALISED + " ("), report);
        assertTrue(module.startsWith("module: " + NEUTRALISED + " ("), module);
        assertNoControl(report);
        assertNoControl(module);
    }

    @Test
    void anOrdinaryNameIsShownUnchanged() {
        assertTrue(ArchitectureResultRenderer.render(view(ORDINARY), SymbolOutputFormat.TEXT)
                .startsWith("project: " + ORDINARY + " ("));
        assertTrue(renderRootModule(ORDINARY, SymbolOutputFormat.TEXT).startsWith("module: " + ORDINARY + " ("));
    }

    @Test
    void theJsonReportsKeepTheOriginalNameEscaped() {
        String report = ArchitectureResultRenderer.render(view(HOSTILE), SymbolOutputFormat.JSON);
        String module = renderRootModule(HOSTILE, SymbolOutputFormat.JSON);

        assertTrue(report.contains("\"projectName\":\"" + JSON_ESCAPED), report);
        assertTrue(module.contains("\"name\":\"" + JSON_ESCAPED), module);
    }

    @ParameterizedTest
    @EnumSource(GraphFormat.class)
    void aGraphForATerminalNeutralisesTheNameAndTheSharedGraphIsUnchanged(GraphFormat format) {
        String terminal = ArchitectureResultRenderer.renderTerminalGraph(view(HOSTILE), null, format);
        String shared = ArchitectureResultRenderer.renderGraph(view(HOSTILE), null, format);

        assertNoControl(terminal);
        assertEquals(2, terminal.split(java.util.regex.Pattern.quote(NEUTRALISED), -1).length - 1,
                "the project and its root module: " + terminal);
        assertTrue(shared.contains("demo\u001b[31m"), shared);
        assertFalse(shared.contains(NEUTRALISED), shared);
    }

    @ParameterizedTest
    @EnumSource(GraphFormat.class)
    void aGraphForATerminalIsTheSharedGraphForAnOrdinaryName(GraphFormat format) {
        assertEquals(ArchitectureResultRenderer.renderGraph(view(ORDINARY), null, format),
                ArchitectureResultRenderer.renderTerminalGraph(view(ORDINARY), null, format));
    }

    private static void assertNoControl(String text) {
        assertTrue(text.chars().noneMatch(c -> c == '\u001b' || c == '\u202e'), text);
        assertTrue(text.lines().noneMatch(line -> line.startsWith("verdict: READY")), text);
    }

    private static String renderRootModule(String projectName, SymbolOutputFormat format) {
        return ArchitectureResultRenderer.renderModule(
                new ArchitectureIntelligenceService().moduleContext(view(projectName), "."), format);
    }

    private static ArchitectureIntelligenceView view(String projectName) {
        CodeKnowledgeSnapshot snapshot = new CodeKnowledgeSnapshot(
                UUID.fromString("11111111-1111-1111-1111-111111111111"), "snapshot-1", List.of(), List.of(), List.of());
        ProjectDiscovery discovery = new ProjectDiscovery(Path.of("."), projectName, Set.of(Language.JAVA),
                Set.of(BuildSystem.MAVEN),
                List.of(new DiscoveredModule(Path.of(""), projectName, Set.of(BuildSystem.MAVEN), List.of())));
        var overview = new ArchitectureTopologyService().build(discovery, snapshot);
        var dependencies = new ArchitectureDependencyService().build(discovery, snapshot);
        var concentration = new ArchitectureConcentrationService().analyze(overview, dependencies);
        return new ArchitectureIntelligenceService().compose(overview, dependencies, concentration,
                new ArchitectureCentralityService().rank(concentration),
                new ArchitectureTechnologyService().detect(discovery, overview));
    }
}
