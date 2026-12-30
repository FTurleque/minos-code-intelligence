package com.minos.api;

import com.minos.api.DocumentSearchApi.DocumentHitDto;
import com.minos.api.DocumentSearchApi.DocumentQuery;
import com.minos.api.DocumentSearchApi.DocumentSearchDto;
import com.minos.application.MinosApplication;
import com.minos.diagnostics.UsageException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Contract of the search in the documents: version 1, its answer, its bounds, and its classified failures. */
class DocumentSearchApiContractTest {

    @TempDir
    Path temp;

    private Path root;
    private MinosApplication application;
    private DocumentSearchApi api;

    @BeforeEach
    void openAProject() throws Exception {
        root = Files.createDirectories(temp.resolve("project"));
        application = MinosApplication.open(temp.resolve("home"));
        new LocalMinosApi(application).addProject(root, "demo");
        api = new LocalDocumentSearchApi(application);
    }

    @AfterEach
    void closeTheApplication() throws Exception {
        application.close();
    }

    @Test
    void theAnswerCarriesEachFieldOfTheContract() throws Exception {
        Files.writeString(root.resolve("guide.md"), "avant\n# Installation\nposer le marteau\n");
        Files.writeString(root.resolve("token.md"), "marteau\n");
        Files.write(root.resolve("latin.md"), new byte[]{(byte) 0xE9});

        DocumentSearchDto answer = api.searchDocuments("demo", DocumentQuery.of("marteau", "documentation"));

        assertEquals("1", api.contractVersion());
        assertEquals("documentation", answer.scope());
        assertEquals(1, answer.filesSearched());
        assertEquals(1, answer.secretNamedFilesSkipped());
        assertEquals(1, answer.unreadableFilesSkipped());
        assertEquals(List.of(new DocumentHitDto("guide.md", 2, 3, "Installation", "# Installation\nposer le marteau",
                1.0, false)), answer.hits());
        assertEquals(List.of("SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE", "DOCUMENT_SEARCH_IS_LEXICAL_ONLY",
                "SENSITIVE_VALUES_IN_ORDINARY_FILES_NOT_DETECTED", "GIT_IGNORE_RULES_NOT_APPLICABLE"),
                answer.limitations());
    }

    @Test
    void theNumberOfResultsIsThatOfTheQuery() throws Exception {
        for (int page = 10; page < 22; page++) Files.writeString(root.resolve("page" + page + ".md"), "marteau\n");

        assertEquals(10, api.searchDocuments("demo", DocumentQuery.of("marteau", "documentation")).hits().size());
        assertEquals(1, hits(1));
        assertEquals(12, hits(100));
    }

    @Test
    void aWrongQueryIsAUsageError() {
        assertThrows(UsageException.class, () -> DocumentQuery.of(null, "documentation"));
        assertThrows(UsageException.class, () -> DocumentQuery.of(" ", "documentation"));
        assertThrows(UsageException.class, () -> DocumentQuery.of("marteau", null));
        assertThrows(UsageException.class, () -> new DocumentQuery("marteau", "documentation", 0));
        assertThrows(UsageException.class, () -> new DocumentQuery("marteau", "documentation", 101));
    }

    @Test
    void theRefusalsAreClassifiedWithoutACauseNorAPath() throws Exception {
        assertEquals(MinosApi.ErrorCode.INVALID_REQUEST, refusal("all").code());

        Files.writeString(root.resolve(".git"), "");
        MinosApi.MinosApiException refused = refusal("documentation");

        assertEquals(MinosApi.ErrorCode.IO_FAILURE, refused.code());
        assertFalse(refused.getMessage().contains(temp.getFileName().toString()), refused.getMessage());
        assertNull(refused.getCause());
    }

    @Test
    void theListsOfAnAnswerAreCopied() {
        List<String> limitations = new ArrayList<>(List.of("A"));
        DocumentSearchDto answer = new DocumentSearchDto("id", "documentation", 0, 0, 0, new ArrayList<>(), limitations);
        limitations.clear();

        assertEquals(List.of("A"), answer.limitations());
        assertThrows(UnsupportedOperationException.class, () -> answer.hits().clear());
    }

    private int hits(int limit) throws MinosApi.MinosApiException {
        return api.searchDocuments("demo", new DocumentQuery("marteau", "documentation", limit)).hits().size();
    }

    private MinosApi.MinosApiException refusal(String scope) {
        return assertThrows(MinosApi.MinosApiException.class,
                () -> api.searchDocuments("demo", DocumentQuery.of("marteau", scope)));
    }
}
