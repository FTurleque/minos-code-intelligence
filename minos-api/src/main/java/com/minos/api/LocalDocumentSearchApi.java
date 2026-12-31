package com.minos.api;

import com.minos.application.MinosApplication;
import com.minos.application.semantic.DocumentSearchService;

import java.util.Objects;

/** Local implementation backed by the shared long-lived MinosApplication. */
public final class LocalDocumentSearchApi implements DocumentSearchApi {

    private final MinosApplication application;

    public LocalDocumentSearchApi(MinosApplication application) {
        this.application = Objects.requireNonNull(application, "application");
    }

    @Override
    public DocumentSearchDto searchDocuments(String projectIdentifier, DocumentQuery query)
            throws MinosApi.MinosApiException {
        return MinosApiSupport.execute(() -> {
            DocumentQuery value = MinosApiSupport.required(query, "query");
            return response(application.documentSearchService().search(projectIdentifier,
                    DocumentSearchService.DocumentRequest.of(value.query(), value.scope(), value.limit())));
        });
    }

    private static DocumentSearchDto response(DocumentSearchService.DocumentResponse value) {
        return new DocumentSearchDto(value.projectId(), value.scope(), value.filesSearched(),
                value.secretNamedFilesSkipped(), value.unreadableFilesSkipped(),
                value.hits().stream().map(hit -> new DocumentHitDto(hit.fileId(), hit.startLine(), hit.endLine(),
                        hit.heading(), hit.content(), hit.score(), hit.truncated())).toList(),
                value.limitations());
    }
}
