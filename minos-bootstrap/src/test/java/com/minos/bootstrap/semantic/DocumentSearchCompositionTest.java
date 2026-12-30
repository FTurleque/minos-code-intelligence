package com.minos.bootstrap.semantic;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.application.semantic.DocumentSearchService;
import com.minos.application.semantic.DocumentSearchService.DocumentHit;
import com.minos.application.semantic.DocumentSearchService.DocumentRequest;
import com.minos.application.semantic.DocumentSearchService.DocumentResponse;
import com.minos.application.semantic.EmbeddingProvider;
import com.minos.integration.git.GitProjectFileListing;
import com.minos.semantic.SemanticVector;
import com.minos.testsupport.SettledHeap;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The search in the documents as an application composes it: the rules of Git, those of MINOS and the names. */
class DocumentSearchCompositionTest {

    @TempDir
    Path temp;

    @Test
    void theComposedSearchLeavesOutWhatGitMinosAndTheNamesSetAside() throws Exception {
        Path root = Files.createDirectories(temp.resolve("project"));
        repository(root);
        write(root, ".git/info/exclude", "prive.md\n");
        write(root, ".minosignore", "interne/\n");
        write(root, "docs/.gitignore", "brouillon.md\n");
        for (String page : List.of("prive.md", "interne/a.md", "docs/brouillon.md", "node_modules/b.md",
                "docs/secrets.md", "docs/guide.md")) {
            write(root, page, "# Page\nmot magique\n");
        }
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            DocumentSearchService service = application.documentSearchService();
            assertSame(service, application.documentSearchService());
            assertInstanceOf(GitProjectFileListing.class,
                    MinosApplicationTestAccess.compositionRoot(application).projectFileListing());

            DocumentResponse response = search(application, root);

            assertEquals(List.of("docs/guide.md"), response.hits().stream().map(DocumentHit::fileId).toList());
            assertEquals(1, response.filesSearched());
            assertEquals(1, response.secretNamedFilesSkipped());
            assertFalse(response.limitations().contains("GIT_IGNORE_RULES_NOT_APPLICABLE"));
        }
    }

    @Test
    void aProjectOutsideGitIsSearchedAndSaidToBe() throws Exception {
        Path root = Files.createDirectories(temp.resolve("project"));
        write(root, "guide.md", "mot magique");
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            DocumentResponse response = search(application, root);

            assertEquals(1, response.hits().size());
            assertTrue(response.limitations().contains("GIT_IGNORE_RULES_NOT_APPLICABLE"));
        }
    }

    @Test
    void anUnusableRepositoryRefusesTheSearchWithoutAnAbsolutePath() throws Exception {
        Path root = Files.createDirectories(temp.resolve("project"));
        write(root, "guide.md", "mot magique");
        write(root, ".git", "");
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            IOException refused = assertThrows(IOException.class, () -> search(application, root));

            assertFalse(refused.getMessage().contains(temp.getFileName().toString()), refused.getMessage());
        }
    }

    @Test
    void theDocumentsShareTheCacheOfTheHybridSearch() throws Exception {
        Path root = Files.createDirectories(temp.resolve("project"));
        write(root, "guide.md", "mot magique");
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            assertEquals(0, application.hybridSearchService().corpusCacheStats().entries());

            search(application, root);

            assertEquals(1, application.hybridSearchService().corpusCacheStats().entries());
        }
    }

    /** Many short sections under long headings: the text, the passages and the vocabulary each weigh. */
    @Test
    void theWeightOfACorpusBoundsTheHeapItRetains() throws Exception {
        Path root = Files.createDirectories(temp.resolve("project"));
        for (int file = 0; file < 40; file++) {
            StringBuilder page = new StringBuilder();
            for (int section = 0; section < 100; section++) {
                page.append("# ").append("mot magique ".repeat(20)).append(section).append("\n\n");
            }
            write(root, "docs/page" + file + ".md", page.toString());
        }
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            Path small = Files.createDirectories(temp.resolve("small"));
            write(small, "guide.md", "mot magique");
            search(application, small);
            long otherWeight = application.hybridSearchService().corpusCacheStats().weightBytes();
            long before = SettledHeap.bytes();

            assertEquals(10, search(application, root).hits().size());

            long retained = SettledHeap.bytes() - before;
            long weight = application.hybridSearchService().corpusCacheStats().weightBytes() - otherWeight;
            assertTrue(retained > 1_000_000L, "retained " + retained);
            assertTrue(weight >= retained && weight <= 3L * retained, "weight " + weight + ", retained " + retained);
        }
    }

    @Test
    void aConfiguredProviderIsNeverCalled() throws Exception {
        Path root = Files.createDirectories(temp.resolve("project"));
        write(root, "guide.md", "mot magique");
        AtomicInteger calls = new AtomicInteger();
        EmbeddingProvider provider = new EmbeddingProvider() {
            @Override
            public String id() {
                return "counting";
            }

            @Override
            public String modelId() {
                return "counting-model";
            }

            @Override
            public int dimensions() {
                return 2;
            }

            @Override
            public SemanticVector embed(String stableKey, String text) {
                calls.incrementAndGet();
                throw new AssertionError("the search in the documents calls no model");
            }
        };
        try (MinosApplication application = MinosApplication.builder(temp.resolve("home"))
                .embeddingProvider(provider).build()) {
            assertEquals(1, search(application, root).hits().size());

            assertEquals(0, calls.get());
            String project = MinosApplicationTestAccess.projectRegistry(application).listProjects().getFirst().id().toString();
            assertEquals("counting", application.semanticIndexService().status(project).providerId());
        }
    }

    private static DocumentResponse search(MinosApplication application, Path root) throws IOException {
        String project = MinosApplicationTestAccess.projectRegistry(application)
                .registerProject(root, "documents").id().toString();
        return application.documentSearchService().search(project, DocumentRequest.of("magique", "documentation", 10));
    }

    /** The least a repository holds, so that this module needs no Git library. */
    private static void repository(Path root) throws IOException {
        write(root, ".git/HEAD", "ref: refs/heads/main\n");
        write(root, ".git/config", "[core]\n\trepositoryformatversion = 0\n\tbare = false\n");
        Files.createDirectories(root.resolve(".git/objects"));
        Files.createDirectories(root.resolve(".git/refs/heads"));
    }

    private static void write(Path root, String path, String content) throws IOException {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }
}
