package com.minos.orchestration;

import com.minos.discovery.ModuleAssignmentRule;
import com.minos.io.Sha256;

import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The default snapshot identifier of an explicit SCIP import: {@code scip-<24 hex>-<12 hex>}. The first part comes from
 * the artifact, the second from what MINOS adds to it, so that another published content has another identifier
 * (PostgreSQL refuses to store two contents under one). A former identifier has the first part only.
 */
public final class ImportedSnapshotId {

    /**
     * Revision of the facts that the ingestion derives from an artifact. Increase it whenever the ingestion publishes
     * other facts for the same artifact: without it, importing that artifact again is an identity conflict.
     */
    static final int INGESTION_REVISION = 1;

    private static final int ARTIFACT_DIGITS = 24;
    private static final int PUBLICATION_DIGITS = 12;
    private static final Pattern ARTIFACT_DERIVED = Pattern.compile(
            "scip-([0-9a-f]{" + ARTIFACT_DIGITS + "})(?:-[0-9a-f]{" + PUBLICATION_DIGITS + "})?");

    private ImportedSnapshotId() {
    }

    /** {@code moduleId} and {@code providerVersion} may be null; {@code artifactSha256} is in lower-case hexadecimal. */
    public static String of(String artifactSha256, String moduleId, String providerId, String providerVersion,
                            ModuleAssignmentRule moduleAssignment) {
        StringBuilder publication = new StringBuilder().append(INGESTION_REVISION);
        for (String part : new String[]{moduleId, providerId, providerVersion, moduleAssignment.fingerprint()}) {
            // Length-prefixed, and an absent value differs from an empty one.
            publication.append('|');
            if (part != null) publication.append(part.length()).append(':').append(part);
        }
        return "scip-" + artifactSha256.substring(0, ARTIFACT_DIGITS)
                + "-" + Sha256.hex(publication.toString()).substring(0, PUBLICATION_DIGITS);
    }

    /**
     * Whether {@code snapshotId} may name this artifact: an identifier derived from another artifact may not, in
     * either form; an identifier chosen by the caller says nothing of the artifact.
     */
    public static boolean accepts(String snapshotId, String artifactSha256) {
        Matcher derived = ARTIFACT_DERIVED.matcher(Objects.requireNonNull(snapshotId, "snapshotId"));
        return !derived.matches() || artifactSha256.startsWith(derived.group(1));
    }
}
