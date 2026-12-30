package com.minos.output;

import com.minos.application.ModuleHotspot;
import com.minos.application.ProjectHotspotReport;
import com.minos.application.UnassignedActivity;
import com.minos.output.json.DeterministicJson;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.minos.output.json.DeterministicJson.object;

/** Deterministic TEXT/JSON rendering of the activity and the centrality of the modules of a project. */
public final class HotspotResultRenderer {

    private HotspotResultRenderer() {
    }

    public static String render(ProjectHotspotReport report, SymbolOutputFormat format) {
        Objects.requireNonNull(report, "report");
        return switch (Objects.requireNonNull(format, "format")) {
            case TEXT -> text(report);
            case JSON -> json(report);
        };
    }

    private static String json(ProjectHotspotReport report) {
        return DeterministicJson.render(object(
                "projectId", report.projectId(),
                "snapshotId", report.snapshotId(),
                "query", object(
                        "since", report.query().since().toString(),
                        "maxCommits", report.query().maxCommits(),
                        "maxFiles", report.query().maxFiles()),
                "historyTruncated", report.historyTruncated(),
                "filesTruncated", report.filesTruncated(),
                "modules", report.modules().stream().map(HotspotResultRenderer::entry).toList(),
                "unassigned", entry(report.unassigned()),
                "limitations", report.limitations()));
    }

    static Map<String, Object> entry(ModuleHotspot module) {
        return object(
                "module", module.module(),
                "relativePath", module.relativePath(),
                "commitTouches", module.commitTouches(),
                "changedFileCount", module.changedFileCount(),
                "lastChangedAt", module.lastChangedAt() == null ? null : module.lastChangedAt().toString(),
                "incomingModuleCount", module.incomingModuleCount(),
                "outgoingModuleCount", module.outgoingModuleCount(),
                "incomingDependencyCount", module.incomingDependencyCount(),
                "activityNature", module.activityNature().name(),
                "centralityNature", module.centralityNature().name());
    }

    static Map<String, Object> entry(UnassignedActivity unassigned) {
        return object(
                "commitTouches", unassigned.commitTouches(),
                "changedFileCount", unassigned.changedFileCount());
    }

    private static String text(ProjectHotspotReport report) {
        List<String> lines = new ArrayList<>();
        lines.add("project: " + report.projectId());
        lines.add("snapshot: " + report.snapshotId());
        lines.add("since: " + report.query().since());
        lines.add("historyTruncated: " + truncation(report.historyTruncated()));
        lines.add("filesTruncated: " + truncation(report.filesTruncated()));
        lines.add("modules: " + report.modules().size());
        report.modules().forEach(module -> lines.add(line(module)));
        lines.add(line(report.unassigned()));
        lines.add("limitations: " + report.limitations());
        lines.add("note: activity is factual and is not architectural or business importance");
        return TerminalText.lines(lines);
    }

    static String truncation(boolean truncated) {
        return truncated ? "true (the counts are lower bounds)" : "false";
    }

    /** The path is quoted: the root module has an empty one. */
    static String line(ModuleHotspot module) {
        return "- " + TerminalText.quote(module.relativePath())
                + " activity(" + module.activityNature() + "): commitTouches=" + module.commitTouches()
                + " changedFiles=" + module.changedFileCount()
                + " lastChangedAt=" + (module.lastChangedAt() == null ? "-" : module.lastChangedAt())
                + " | centrality(" + module.centralityNature() + "): incomingModules=" + module.incomingModuleCount()
                + " outgoingModules=" + module.outgoingModuleCount()
                + " incomingDependencies=" + module.incomingDependencyCount();
    }

    static String line(UnassignedActivity unassigned) {
        return "unassigned: commitTouches=" + unassigned.commitTouches()
                + " changedFiles=" + unassigned.changedFileCount();
    }
}
