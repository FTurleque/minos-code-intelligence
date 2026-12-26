package com.minos.output;

import com.minos.application.SnapshotFreshness;
import com.minos.output.json.DeterministicJson;

import java.util.Map;

import static com.minos.output.json.DeterministicJson.object;

/** JSON of a snapshot freshness: an unknown one has a reason and no count. */
public final class SnapshotFreshnessRenderer {

    private SnapshotFreshnessRenderer() {
    }

    public static String render(SnapshotFreshness freshness) {
        Map<String, Object> root = switch (freshness) {
            case SnapshotFreshness.Compared compared -> object(
                    "state", compared.stale() ? "STALE" : "FRESH",
                    "snapshotId", compared.snapshotId(),
                    "addedCount", compared.addedCount(),
                    "modifiedCount", compared.modifiedCount(),
                    "removedCount", compared.removedCount(),
                    "buildDefinitionChanged", compared.buildDefinitionChanged(),
                    "changedFiles", compared.changedFiles(),
                    "truncated", compared.truncated());
            case SnapshotFreshness.Unknown unknown -> object(
                    "state", "UNKNOWN",
                    "reason", unknown.reason().name());
        };
        root.put("limitations", freshness.limitations());
        return DeterministicJson.render(root);
    }
}
