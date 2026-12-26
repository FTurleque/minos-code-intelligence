package com.minos.output;

import com.minos.domain.CodeEntityRef;
import com.minos.domain.CodeEntityType;
import com.minos.domain.Evidence;
import com.minos.domain.EvidenceType;
import com.minos.domain.InformationNature;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.Relationship;
import com.minos.domain.RelationshipKind;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.impact.ChangeImpactReport;
import com.minos.impact.ChangeImpactReport.RelatedTest;
import com.minos.impact.ChangeImpactReport.Source;
import com.minos.impact.ImpactLevel;
import com.minos.impact.ImpactPathStep;
import com.minos.impact.ImpactedSymbol;
import com.minos.query.RelationshipResult;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ChangeImpactResultRendererTest {

    private static final UUID PROJECT_ID = UUID.fromString("00000000-0000-0000-0000-000000000909");
    private static final Origin ORIGIN = new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER);
    private static final String TEST_SYMBOL = "{\"id\":\"t\",\"name\":\"t\",\"qualifiedName\":\"demo.t\",\"kind\":\"CLASS\","
            + "\"signature\":null,\"fileId\":\"src/t.test.ts\",\"moduleId\":null}";

    @Test
    void theJsonCarriesTheChangeTheImpactAndTheProofOfEachTest() {
        assertEquals("{\"projectId\":\"" + PROJECT_ID + "\",\"snapshotId\":\"s-1\",\"nature\":\"DERIVED\","
                        + "\"source\":\"FILES_GIVEN\",\"changedFiles\":[\"src/a.ts\",\"src/new.ts\"],"
                        + "\"filesWithoutSymbols\":[\"src/new.ts\"],\"rootSymbolCount\":1,"
                        + "\"impacted\":[{\"symbol\":" + TEST_SYMBOL + ",\"level\":\"DIRECT\",\"depth\":1,"
                        + "\"confidence\":0.9,\"nature\":\"DERIVED\",\"testImpact\":true,"
                        + "\"path\":[{\"changedSymbolId\":\"a\",\"impactedSymbolId\":\"t\",\"relationshipId\":\"r\","
                        + "\"relationshipKind\":\"RELATED_TEST\",\"relationshipNature\":\"HEURISTIC\",\"confidence\":0.9}]}],"
                        + "\"relatedTests\":[{\"symbol\":" + TEST_SYMBOL + ",\"relationship\":{\"id\":\"r\","
                        + "\"projectId\":\"" + PROJECT_ID + "\",\"source\":{\"type\":\"SYMBOL\",\"id\":\"t\"},"
                        + "\"target\":{\"type\":\"SYMBOL\",\"id\":\"a\"},\"unresolvedTarget\":null,"
                        + "\"kind\":\"RELATED_TEST\",\"location\":null,\"resolutionStatus\":\"HEURISTIC\","
                        + "\"nature\":\"HEURISTIC\",\"confidence\":0.9,\"origin\":{\"providerId\":\"fixture\","
                        + "\"providerType\":\"TEST\",\"providerVersion\":\"1\",\"indexRunId\":\"run-1\",\"sourceType\":\"OTHER\"},"
                        + "\"evidence\":[{\"type\":\"NAMING_CONVENTION\",\"description\":\"same name\","
                        + "\"source\":{\"type\":\"SYMBOL\",\"id\":\"t\"},\"target\":{\"type\":\"SYMBOL\",\"id\":\"a\"},"
                        + "\"location\":null,\"weight\":0.9}]}}],\"truncated\":true,\"limitations\":[\"L1\",\"L2\"]}",
                ChangeImpactResultRenderer.render(report("src/a.ts", "src/new.ts"), SymbolOutputFormat.JSON));
    }

    @Test
    void theTextNamesTheFilesTheImpactAndTheTests() {
        assertEquals("""
                source: FILES_GIVEN
                snapshot: s-1
                changedFiles: 2
                - src/a.ts
                - src/new.ts
                filesWithoutSymbols: 1
                - src/new.ts
                rootSymbols: 1
                impacted: 1
                - DIRECT depth=1 confidence=0.9 test=true demo.t [t] path=[RELATED_TEST:r]
                relatedTests: 1
                - demo.t [t] file=src/t.test.ts confidence=0.9
                truncated: true
                limitations: [L1, L2]""",
                ChangeImpactResultRenderer.render(report("src/a.ts", "src/new.ts"), SymbolOutputFormat.TEXT));
    }

    /** A file name comes from the caller or the analysed repository: data, never structure nor a terminal command. */
    @Test
    void aFileNameStaysData() {
        ChangeImpactReport report = report("a\"],\"truncated\":false,\"x\":[\"", "src/new.ts\u001b[2J\nlimitations: []");

        assertFalse(ChangeImpactResultRenderer.render(report, SymbolOutputFormat.JSON).contains("\"truncated\":false"));
        String text = ChangeImpactResultRenderer.render(report, SymbolOutputFormat.TEXT);
        assertFalse(text.contains("\u001b"), text);
        assertEquals(1, text.lines().filter(line -> line.startsWith("limitations:")).count(), text);
    }

    private static ChangeImpactReport report(String first, String second) {
        Symbol test = new Symbol("t", "key:t", SymbolIdentityQuality.STRUCTURAL_FALLBACK, PROJECT_ID.toString(), null,
                "src/t.test.ts", null, SymbolKind.CLASS, "t", "demo.t", null, "typescript", null,
                ResolutionStatus.RESOLVED, ORIGIN, false, false, Set.of());
        CodeEntityRef source = new CodeEntityRef(CodeEntityType.SYMBOL, "t");
        CodeEntityRef target = new CodeEntityRef(CodeEntityType.SYMBOL, "a");
        Relationship relationship = new Relationship("r", PROJECT_ID.toString(), source, target, null,
                RelationshipKind.RELATED_TEST, null, ResolutionStatus.HEURISTIC, InformationNature.HEURISTIC, 0.9, ORIGIN,
                List.of(new Evidence(EvidenceType.NAMING_CONVENTION, "same name", source, target, null, 0.9)));
        ImpactPathStep step = new ImpactPathStep("a", "t", "r", RelationshipKind.RELATED_TEST,
                InformationNature.HEURISTIC, 0.9);
        return new ChangeImpactReport(PROJECT_ID, "s-1", Source.FILES_GIVEN, List.of(first, second), List.of(second), 1,
                List.of(new ImpactedSymbol(test, ImpactLevel.DIRECT, 1, 0.9, List.of(step), true)),
                List.of(new RelatedTest(test, RelationshipResult.from(relationship))), true, List.of("L1", "L2"));
    }
}
