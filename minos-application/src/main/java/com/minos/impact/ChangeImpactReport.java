package com.minos.impact;

import com.minos.domain.InformationNature;
import com.minos.domain.Symbol;
import com.minos.query.RelationshipResult;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * The potential impact of a set of changed files on one snapshot.
 *
 * @param changedFiles        the analyzed files, in path order, without duplicate; a given file is spelled as received
 * @param filesWithoutSymbols those of {@code changedFiles} in which the snapshot has no symbol of the project
 * @param rootSymbolCount     symbols of the changed files the analysis started from
 * @param impacted            potentially impacted symbols, none of which is a root
 * @param relatedTests        tests related to a root, each one once
 * @param truncated           whether a bound cut the files, the roots, the depth, the impacted symbols or the tests
 * @param limitations         names of the limitations of the impact of a symbol, then of {@link ChangeImpactLimitation}
 */
public record ChangeImpactReport(
        UUID projectId,
        String snapshotId,
        Source source,
        List<String> changedFiles,
        List<String> filesWithoutSymbols,
        int rootSymbolCount,
        List<ImpactedSymbol> impacted,
        List<RelatedTest> relatedTests,
        boolean truncated,
        List<String> limitations
) {
    /** Where the changed files come from. */
    public enum Source {
        FILES_GIVEN,
        CHANGED_SINCE_INDEX
    }

    /** A test and its best proven relationship to a root. */
    public record RelatedTest(Symbol symbol, RelationshipResult relationship) {
        public RelatedTest {
            Objects.requireNonNull(symbol, "symbol");
            Objects.requireNonNull(relationship, "relationship");
        }
    }

    public ChangeImpactReport {
        Objects.requireNonNull(projectId, "projectId");
        Objects.requireNonNull(snapshotId, "snapshotId");
        Objects.requireNonNull(source, "source");
        changedFiles = List.copyOf(changedFiles);
        filesWithoutSymbols = List.copyOf(filesWithoutSymbols);
        impacted = List.copyOf(impacted);
        relatedTests = List.copyOf(relatedTests);
        limitations = List.copyOf(limitations);
    }

    public InformationNature nature() {
        return InformationNature.DERIVED;
    }
}
