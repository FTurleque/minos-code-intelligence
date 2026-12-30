package com.minos.output;

import com.minos.application.HealthSection;
import com.minos.application.HealthSection.Available;
import com.minos.application.HealthSection.Unavailable;
import com.minos.application.ProjectHealthReport;
import com.minos.application.ProjectHealthReport.ActivityHealth;
import com.minos.application.ProjectHealthReport.ArchitectureHealth;
import com.minos.application.ProjectHealthReport.FreshnessHealth;
import com.minos.architecture.ArchitectureViolation;
import com.minos.output.json.DeterministicJson;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.minos.output.json.DeterministicJson.object;

/** Deterministic TEXT/JSON rendering of the health report. It adds no conclusion to the facts. */
public final class ProjectHealthRenderer {

    private static final String LIMITATIONS = "limitations";

    private ProjectHealthRenderer() {
    }

    public static String render(ProjectHealthReport report, SymbolOutputFormat format) {
        Objects.requireNonNull(report, "report");
        return switch (Objects.requireNonNull(format, "format")) {
            case TEXT -> text(report);
            case JSON -> json(report);
        };
    }

    private static String json(ProjectHealthReport report) {
        return DeterministicJson.render(object(
                "projectId", report.projectId(),
                "snapshotId", report.snapshotId(),
                "architecture", section(report.architecture(), ProjectHealthRenderer::architecture),
                "activity", section(report.activity(), ProjectHealthRenderer::activity),
                "freshness", section(report.freshness(), ProjectHealthRenderer::freshness)));
    }

    private static <T> Map<String, Object> section(HealthSection<T> section, Function<T, Map<String, Object>> facts) {
        return switch (section) {
            case Available<T> available -> {
                Map<String, Object> entry = object("available", true);
                entry.putAll(facts.apply(available.value()));
                entry.put(LIMITATIONS, available.limitations());
                yield entry;
            }
            case Unavailable<T> unavailable -> object("available", false, "reason", unavailable.reason().name());
        };
    }

    private static Map<String, Object> architecture(ArchitectureHealth architecture) {
        return object(
                "cycles", violations(architecture.cycles()),
                "forbiddenRulesChecked", architecture.forbiddenRulesChecked(),
                "forbiddenDependencies", violations(architecture.forbiddenDependencies()),
                "unassignedDependencyCount", architecture.unassignedDependencyCount());
    }

    private static List<Map<String, Object>> violations(List<ArchitectureViolation> violations) {
        return violations.stream().map(violation -> object(
                "modules", violation.modules(),
                "dependencyCount", violation.dependencyCount(),
                "sampleDependencyIds", violation.sampleDependencyIds())).toList();
    }

    private static Map<String, Object> activity(ActivityHealth activity) {
        return object(
                "days", activity.days(),
                "historyTruncated", activity.historyTruncated(),
                "filesTruncated", activity.filesTruncated(),
                "moduleCount", activity.moduleCount(),
                "changedModuleCount", activity.changedModuleCount(),
                "changedModuleCountIsLowerBound", activity.changedModuleCountIsLowerBound(),
                "modules", activity.modules().stream().map(HotspotResultRenderer::entry).toList(),
                "unassigned", HotspotResultRenderer.entry(activity.unassigned()));
    }

    private static Map<String, Object> freshness(FreshnessHealth freshness) {
        return object(
                "snapshotId", freshness.snapshotId(),
                "stale", freshness.stale(),
                "addedCount", freshness.addedCount(),
                "modifiedCount", freshness.modifiedCount(),
                "removedCount", freshness.removedCount());
    }

    private static String text(ProjectHealthReport report) {
        List<String> lines = new ArrayList<>();
        lines.add("project: " + report.projectId());
        lines.add("snapshot: " + TerminalText.quote(report.snapshotId()));
        addSection(lines, "architecture", report.architecture(), ProjectHealthRenderer::architectureLines);
        addSection(lines, "activity", report.activity(), ProjectHealthRenderer::activityLines);
        addSection(lines, "freshness", report.freshness(), ProjectHealthRenderer::freshnessLines);
        return TerminalText.lines(lines);
    }

    private static <T> void addSection(
            List<String> lines, String label, HealthSection<T> section, Function<T, List<String>> facts) {
        switch (section) {
            case Available<T> available -> {
                lines.add(label + ":");
                facts.apply(available.value()).forEach(line -> lines.add("  " + line));
                lines.add("  " + LIMITATIONS + ": " + available.limitations());
            }
            case Unavailable<T> unavailable -> lines.add(label + ": unavailable (" + unavailable.reason() + ")");
        }
    }

    private static List<String> architectureLines(ArchitectureHealth architecture) {
        List<String> lines = new ArrayList<>();
        addViolations(lines, "cycles", architecture.cycles(), ", ");
        if (architecture.forbiddenRulesChecked() == 0) {
            lines.add("forbiddenRulesChecked: 0 (no forbidden dependency was given)");
        } else {
            lines.add("forbiddenRulesChecked: " + architecture.forbiddenRulesChecked());
            addViolations(lines, "forbiddenDependencies", architecture.forbiddenDependencies(), " -> ");
        }
        lines.add("unassignedDependencies: " + architecture.unassignedDependencyCount());
        return lines;
    }

    /** The paths are quoted: the root module has an empty one, and a hostile one cannot pass for another field. */
    private static void addViolations(
            List<String> lines, String label, List<ArchitectureViolation> violations, String separator) {
        lines.add(label + ": " + violations.size() + " observed");
        violations.forEach(violation -> lines.add("- "
                + violation.modules().stream().map(TerminalText::quote).collect(Collectors.joining(separator))
                + " dependencies=" + violation.dependencyCount()));
    }

    private static List<String> activityLines(ActivityHealth activity) {
        List<String> lines = new ArrayList<>();
        lines.add("days: " + activity.days());
        lines.add("historyTruncated: " + HotspotResultRenderer.truncation(activity.historyTruncated()));
        lines.add("filesTruncated: " + HotspotResultRenderer.truncation(activity.filesTruncated()));
        lines.add("modules: " + activity.modules().size() + " listed of "
                + (activity.changedModuleCountIsLowerBound() ? "at least " : "") + activity.changedModuleCount()
                + " changed (" + activity.moduleCount() + " in the project)");
        activity.modules().forEach(module -> lines.add(HotspotResultRenderer.line(module)));
        lines.add(HotspotResultRenderer.line(activity.unassigned()));
        return lines;
    }

    private static List<String> freshnessLines(FreshnessHealth freshness) {
        return List.of(
                "snapshot: " + TerminalText.quote(freshness.snapshotId()),
                "stale: " + freshness.stale(),
                "files: added=" + freshness.addedCount() + " modified=" + freshness.modifiedCount()
                        + " removed=" + freshness.removedCount());
    }
}
