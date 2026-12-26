package com.minos.output;

import com.minos.impact.ChangeImpactReport;
import com.minos.impact.ChangeImpactReport.RelatedTest;
import com.minos.impact.ImpactedSymbol;
import com.minos.output.json.DeterministicJson;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static com.minos.output.json.DeterministicJson.object;

/** Deterministic TEXT/JSON rendering of the impact of changed files, shared by every surface. */
public final class ChangeImpactResultRenderer {

    private ChangeImpactResultRenderer() {
    }

    public static String render(ChangeImpactReport report, SymbolOutputFormat format) {
        Objects.requireNonNull(report, "report");
        return switch (Objects.requireNonNull(format, "format")) {
            case TEXT -> text(report);
            case JSON -> json(report);
        };
    }

    private static String json(ChangeImpactReport report) {
        return DeterministicJson.render(object(
                "projectId", report.projectId().toString(),
                "snapshotId", report.snapshotId(),
                "nature", report.nature().name(),
                "source", report.source().name(),
                "changedFiles", report.changedFiles(),
                "filesWithoutSymbols", report.filesWithoutSymbols(),
                "rootSymbolCount", report.rootSymbolCount(),
                "impacted", report.impacted().stream().map(ImpactResultRenderer::impactMap).toList(),
                "relatedTests", report.relatedTests().stream().map(test -> object(
                        "symbol", ImpactResultRenderer.symbolMap(test.symbol()),
                        "relationship", CodeIntelligenceResultRenderer.relationshipMap(test.relationship()))).toList(),
                "truncated", report.truncated(),
                "limitations", report.limitations()));
    }

    private static String text(ChangeImpactReport report) {
        List<String> lines = new ArrayList<>();
        lines.add("source: " + report.source());
        lines.add("snapshot: " + report.snapshotId());
        lines.add("changedFiles: " + report.changedFiles().size());
        report.changedFiles().forEach(file -> lines.add("- " + file));
        lines.add("filesWithoutSymbols: " + report.filesWithoutSymbols().size());
        report.filesWithoutSymbols().forEach(file -> lines.add("- " + file));
        lines.add("rootSymbols: " + report.rootSymbolCount());
        lines.add("impacted: " + report.impacted().size());
        for (ImpactedSymbol impact : report.impacted()) lines.add(ImpactResultRenderer.impactLine(impact));
        lines.add("relatedTests: " + report.relatedTests().size());
        for (RelatedTest test : report.relatedTests()) {
            Double confidence = test.relationship().confidence();
            lines.add("- " + ImpactResultRenderer.display(test.symbol()) + " file=" + test.symbol().fileId()
                    + (confidence == null ? "" : " confidence=" + confidence));
        }
        lines.add("truncated: " + report.truncated());
        lines.add("limitations: " + report.limitations());
        return TerminalText.lines(lines);
    }
}
