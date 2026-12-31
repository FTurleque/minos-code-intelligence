package com.minos.output;

import com.minos.application.FileDifferences;
import com.minos.application.SnapshotComparison;
import com.minos.application.SymbolDifference;
import com.minos.application.SymbolDifference.Previous;
import com.minos.application.SymbolDifferences;
import com.minos.output.json.DeterministicJson;
import com.minos.store.RetainedSnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.minos.output.json.DeterministicJson.object;

/** Deterministic TEXT/JSON rendering of the comparison of two snapshots. */
public final class SnapshotComparisonRenderer {

    private SnapshotComparisonRenderer() {
    }

    public static String render(SnapshotComparison comparison, SymbolOutputFormat format) {
        Objects.requireNonNull(comparison, "comparison");
        return switch (Objects.requireNonNull(format, "format")) {
            case TEXT -> text(comparison);
            case JSON -> json(comparison);
        };
    }

    private static String json(SnapshotComparison comparison) {
        return DeterministicJson.render(object(
                "projectId", comparison.projectId(),
                "from", snapshot(comparison.from()),
                "to", snapshot(comparison.to()),
                "comparedSymbolCount", comparison.comparedSymbolCount(),
                "added", symbols(comparison.added()),
                "removed", symbols(comparison.removed()),
                "moved", symbols(comparison.moved()),
                "signatureChanged", symbols(comparison.signatureChanged()),
                "ambiguousKeyCount", comparison.ambiguousKeyCount(),
                "uncomparableSymbolCount", comparison.uncomparableSymbolCount(),
                "files", switch (comparison.files()) {
                    case FileDifferences.Compared compared -> object(
                            "available", true,
                            "added", paths(compared.added()),
                            "modified", paths(compared.modified()),
                            "removed", paths(compared.removed()));
                    case FileDifferences.Unavailable unavailable -> object(
                            "available", false,
                            "reason", unavailable.reason().name());
                },
                "truncated", comparison.truncated(),
                "limitations", comparison.limitations()));
    }

    private static Map<String, Object> snapshot(RetainedSnapshot snapshot) {
        return object(
                "snapshotId", snapshot.snapshotId(),
                "publishedAt", snapshot.publishedAt().map(Object::toString).orElse(null));
    }

    private static Map<String, Object> symbols(SymbolDifferences differences) {
        return object(
                "count", differences.count(),
                "items", differences.items().stream().map(SnapshotComparisonRenderer::symbol).toList());
    }

    private static Map<String, Object> symbol(SymbolDifference symbol) {
        Map<String, Object> entry = object(
                "kind", symbol.kind().name(),
                "qualifiedName", symbol.qualifiedName(),
                "signature", symbol.signature(),
                "file", symbol.file());
        switch (symbol.previous()) {
            case null -> { }
            case Previous.File former -> entry.put("previousFile", former.path());
            case Previous.Signature former -> entry.put("previousSignature", former.value());
        }
        return entry;
    }

    private static Map<String, Object> paths(FileDifferences.Paths paths) {
        return object("count", paths.count(), "items", paths.items());
    }

    private static String text(SnapshotComparison comparison) {
        List<String> lines = new ArrayList<>();
        lines.add("project: " + comparison.projectId());
        lines.add("from: " + described(comparison.from()));
        lines.add("to: " + described(comparison.to()) + " (active)");
        lines.add("comparedSymbols: " + comparison.comparedSymbolCount() + " (both snapshots together)");
        addSymbols(lines, "added", comparison.added());
        addSymbols(lines, "removed", comparison.removed());
        addSymbols(lines, "moved", comparison.moved());
        addSymbols(lines, "signatureChanged", comparison.signatureChanged());
        lines.add("ambiguousKeys: " + comparison.ambiguousKeyCount());
        lines.add("uncomparableSymbols: " + comparison.uncomparableSymbolCount() + " (both snapshots together)");
        switch (comparison.files()) {
            case FileDifferences.Compared compared -> {
                addPaths(lines, "filesAdded", compared.added());
                addPaths(lines, "filesModified", compared.modified());
                addPaths(lines, "filesRemoved", compared.removed());
            }
            case FileDifferences.Unavailable unavailable -> lines.add("files: unavailable (" + unavailable.reason() + ")");
        }
        lines.add("truncated: " + (comparison.truncated() ? "true (the counts are complete)" : "false"));
        lines.add("limitations: " + comparison.limitations());
        return TerminalText.lines(lines);
    }

    private static String described(RetainedSnapshot snapshot) {
        return quoted(snapshot.snapshotId()) + " publishedAt=" + snapshot.publishedAt().map(Object::toString).orElse("-");
    }

    private static void addSymbols(List<String> lines, String label, SymbolDifferences differences) {
        lines.add(label + ": " + differences.count());
        differences.items().forEach(symbol -> lines.add("- " + symbol.kind() + " " + quoted(symbol.qualifiedName())
                + " signature=" + quoted(symbol.signature()) + " file=" + quoted(symbol.file())
                + switch (symbol.previous()) {
                    case null -> "";
                    case Previous.File former -> " previousFile=" + quoted(former.path());
                    case Previous.Signature former -> " previousSignature=" + quoted(former.value());
                }));
    }

    private static void addPaths(List<String> lines, String label, FileDifferences.Paths paths) {
        lines.add(label + ": " + paths.count());
        paths.items().forEach(path -> lines.add("- " + quoted(path)));
    }

    /** Quoted, so that a value holding a space or a label cannot pass for another field. */
    private static String quoted(String value) {
        return value == null ? "-" : TerminalText.quote(value);
    }
}
