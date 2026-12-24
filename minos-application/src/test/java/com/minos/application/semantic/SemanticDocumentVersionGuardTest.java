package com.minos.application.semantic;

import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.PositionEncoding;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.domain.SymbolLocation;
import com.minos.io.Sha256;
import com.minos.registry.RegisteredProject;
import com.minos.semantic.SemanticDocument;
import com.minos.store.CodeKnowledgeSnapshot;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Ties {@link SemanticDocumentFactory#DOCUMENT_VERSION} to what the factory builds: a document whose key or content
 * changes without a new version would leave the existing indexes announced as current.
 */
class SemanticDocumentVersionGuardTest {

    /**
     * Digest of the kind, key and checksum of every document of the fixture, by document version. After a wanted
     * change of the documents, increase the version and add its digest; never replace the digest of a version.
     */
    private static final Map<Integer, String> DIGEST_BY_VERSION = Map.of(
            1, "aa11b14f6008166daea926ca49480a6d9d22dea8725c8a09085ce2c4c9cb93ab");

    @Test
    void theDocumentsOfTheFixtureAreThoseOfTheirVersion(@TempDir Path root) throws Exception {
        Instant now = Instant.parse("2026-12-24T08:00:00Z");
        RegisteredProject project = new RegisteredProject(
                UUID.randomUUID(), root, "document-version", Optional.empty(), now, now);
        Path source = Files.createDirectories(root.resolve("src")).resolve("Fixture.java");
        Files.writeString(source, "class Fixture {\n  // context\n  void first() {\n    second();\n  }\n"
                + "  void second() {\n" + "    call(\"padding\");\n".repeat(600) + "  }\n}\n", StandardCharsets.UTF_8);
        String projectId = project.id().toString();
        // The second excerpt, the third symbol and the summary of its file go past their token budgets.
        List<Symbol> symbols = List.of(
                symbol(projectId, "first", "src/Fixture.java", 3, 5, "void first()"),
                symbol(projectId, "second", "src/Fixture.java", 6, 607, "void second()"),
                symbol(projectId, "missing", "src/Missing.java", 1, 2, "void missing(" + "Type value, ".repeat(1_000) + ")"));

        List<SemanticDocument> documents = new SemanticDocumentFactory()
                .build(project, new CodeKnowledgeSnapshot(project.id(), "snapshot-1", symbols, List.of(), List.of()));

        assertEquals(8, documents.size(), "three symbols, three chunks, two files");
        assertEquals(DIGEST_BY_VERSION.get(SemanticDocumentFactory.DOCUMENT_VERSION), digest(documents),
                "the documents changed: increase SemanticDocumentFactory.DOCUMENT_VERSION and record its digest");
    }

    private static String digest(List<SemanticDocument> documents) {
        return Sha256.hex(documents.stream()
                .map(document -> document.kind() + "|" + document.stableKey() + "|" + document.checksum())
                .collect(Collectors.joining("\n")));
    }

    private static Symbol symbol(String projectId, String name, String file, int start, int end, String signature) {
        return new Symbol("sym-" + name, name, SymbolIdentityQuality.CANONICAL, projectId, "module",
                file, null, SymbolKind.METHOD, name, "pkg." + name, signature, "java",
                new SymbolLocation(file, start, 0, end, 1, PositionEncoding.UTF16_CODE_UNITS),
                ResolutionStatus.RESOLVED, new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER),
                false, false, Set.of());
    }
}
