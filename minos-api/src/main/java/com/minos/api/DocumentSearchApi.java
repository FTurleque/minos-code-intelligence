package com.minos.api;

import com.minos.application.semantic.DocumentSearchService;
import com.minos.diagnostics.UsageException;

import java.util.List;

import static com.minos.domain.Preconditions.requireArgument;

/**
 * Read-only search by words in the documentation or in the configuration files of a project, read from the disk at the
 * call. It is apart from {@link SemanticCodeIntelligenceApi}: a result names no symbol and is not a fact about the code.
 *
 * <p>A file Git or MINOS ignores, or that bears the name of a secret, is never searched. {@code limitations} names the
 * rules of Git that were not read. A sensitive value in a file with an ordinary name is not detected:
 * {@code .minosignore} sets such a file aside.</p>
 *
 * <p>Failures follow the published taxonomy: a wrong argument is {@link MinosApi.ErrorCode#INVALID_REQUEST}; a
 * repository or an ignore rule that cannot be used, or a budget exceeded, is {@link MinosApi.ErrorCode#IO_FAILURE},
 * never a partial answer.</p>
 */
public interface DocumentSearchApi {

    String CONTRACT_VERSION = "1";

    /** Largest number of results one call returns. */
    int MAX_RESULTS = DocumentSearchService.MAX_RESULTS;

    default String contractVersion() {
        return CONTRACT_VERSION;
    }

    DocumentSearchDto searchDocuments(String projectIdentifier, DocumentQuery query) throws MinosApi.MinosApiException;

    /** A search. {@code scope} is {@code documentation} or {@code configuration}; it has no default. */
    record DocumentQuery(String query, String scope, int limit) {
        public DocumentQuery {
            requireArgument(query, "query");
            requireArgument(scope, "scope");
            if (limit < 1 || limit > MAX_RESULTS) {
                throw new UsageException("limit must be between 1 and " + MAX_RESULTS);
            }
        }

        /** The ten best results. */
        public static DocumentQuery of(String query, String scope) {
            return new DocumentQuery(query, scope, DocumentSearchService.DEFAULT_RESULTS);
        }
    }

    /**
     * A section of a file. {@code heading} is the nearest Markdown heading or {@code null}; {@code truncated} tells
     * that the content is only a part of a line too long for one result.
     */
    record DocumentHitDto(String fileId, int startLine, int endLine, String heading, String content, double score,
                          boolean truncated) {
    }

    /**
     * {@code secretNamedFilesSkipped} counts the files set aside by their name alone, {@code unreadableFilesSkipped}
     * those that are too large, not in UTF-8 or that could not be opened.
     */
    record DocumentSearchDto(String projectId, String scope, int filesSearched, int secretNamedFilesSkipped,
                             int unreadableFilesSkipped, List<DocumentHitDto> hits, List<String> limitations) {
        public DocumentSearchDto {
            hits = List.copyOf(hits);
            limitations = List.copyOf(limitations);
        }
    }
}
