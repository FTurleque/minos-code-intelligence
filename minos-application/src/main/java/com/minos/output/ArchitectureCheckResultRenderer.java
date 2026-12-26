package com.minos.output;

import com.minos.architecture.ArchitectureCheckReport;
import com.minos.architecture.ArchitectureViolation;
import com.minos.output.json.DeterministicJson;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.minos.output.json.DeterministicJson.object;

/** Deterministic TEXT/JSON rendering of the check of a module graph against the rules of the operator. */
public final class ArchitectureCheckResultRenderer {

    private ArchitectureCheckResultRenderer() {
    }

    public static String render(ArchitectureCheckReport report, SymbolOutputFormat format) {
        Objects.requireNonNull(report, "report");
        return switch (Objects.requireNonNull(format, "format")) {
            case TEXT -> text(report);
            case JSON -> json(report);
        };
    }

    private static String json(ArchitectureCheckReport report) {
        return DeterministicJson.render(object(
                "projectId", report.projectId(),
                "snapshotId", report.snapshotId(),
                "rulesChecked", report.rulesChecked(),
                "violations", report.violations().stream().map(violation -> object(
                        "type", violation.type().name(),
                        "modules", violation.modules(),
                        "dependencyCount", violation.dependencyCount(),
                        "sampleDependencyIds", violation.sampleDependencyIds())).toList(),
                "unassignedDependencyCount", report.unassignedDependencyCount(),
                "limitations", report.limitations(),
                "verdict", report.verdict().name()));
    }

    private static String text(ArchitectureCheckReport report) {
        List<String> lines = new ArrayList<>();
        lines.add("project: " + report.projectId());
        lines.add("snapshot: " + report.snapshotId());
        lines.add("rulesChecked: " + report.rulesChecked());
        lines.add("violations: " + report.violations().size());
        report.violations().forEach(violation -> lines.add(line(violation)));
        lines.add("unassignedDependencies: " + report.unassignedDependencyCount());
        lines.add("limitations: " + report.limitations());
        lines.add("verdict: " + report.verdict() + (report.rulesChecked() == 0 ? " (no rule checked)" : ""));
        return TerminalText.lines(lines);
    }

    /** The paths are quoted as in the rules file: the root module has an empty one. */
    private static String line(ArchitectureViolation violation) {
        String separator = switch (violation.type()) {
            case FORBIDDEN_DEPENDENCY -> " -> ";
            case MODULE_CYCLE -> ", ";
        };
        return "- " + violation.type() + " "
                + violation.modules().stream().map(TerminalText::quote).collect(Collectors.joining(separator))
                + " dependencies=" + violation.dependencyCount() + " samples=" + violation.sampleDependencyIds();
    }
}
