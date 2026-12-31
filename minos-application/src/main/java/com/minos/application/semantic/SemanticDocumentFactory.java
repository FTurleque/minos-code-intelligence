package com.minos.application.semantic;

import com.minos.context.LocalSourceReader;
import com.minos.context.SourceExcerpt;
import com.minos.context.TokenEstimator;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolLocation;
import com.minos.io.Sha256;
import com.minos.registry.RegisteredProject;
import com.minos.semantic.SemanticDocument;
import com.minos.semantic.SemanticDocumentKind;
import com.minos.store.CodeKnowledgeSnapshot;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Builds deterministic SYMBOL/FILE/CHUNK semantic units from one active MINOS snapshot. */
public final class SemanticDocumentFactory {

    /**
     * Version of the documents this factory builds, recorded with every index. Increase it whenever the content, the
     * keys or the splitting of the documents changes: an index of another version is then stale and is rebuilt,
     * keeping the vectors of the documents whose content is the same.
     */
    public static final int DOCUMENT_VERSION = 1;

    private static final int SYMBOL_MAX_TOKENS = 768;
    /** The bound of an excerpt, for the search in the documents too. */
    static final int CHUNK_MAX_TOKENS = 768;
    private static final int FILE_MAX_TOKENS = 2_048;
    private static final String HASH_SEPARATOR = "\u001f";

    /** Reads the sources of one project, one call per file read. */
    @FunctionalInterface
    interface SourceFiles {
        Optional<LocalSourceReader.SourceFile> read(String fileId) throws IOException;
    }

    /** Opens the sources of a project for one build. */
    @FunctionalInterface
    interface SourceFilesOpener {
        SourceFiles open(Path projectRoot) throws IOException;
    }

    private final SourceFilesOpener sources;

    public SemanticDocumentFactory() {
        this(root -> new LocalSourceReader(root)::read);
    }

    /** Reads the sources through {@code sources}; for a test that observes the reads. */
    SemanticDocumentFactory(SourceFilesOpener sources) {
        this.sources = Objects.requireNonNull(sources, "sources");
    }

    public List<SemanticDocument> build(RegisteredProject project, CodeKnowledgeSnapshot snapshot) throws IOException {
        return build(project, snapshot, SemanticIndexBudget.DEFAULT, 1);
    }

    public List<SemanticDocument> build(
            RegisteredProject project,
            CodeKnowledgeSnapshot snapshot,
            SemanticIndexBudget budget,
            int dimensions
    ) throws IOException {
        Objects.requireNonNull(project, "project");
        Objects.requireNonNull(snapshot, "snapshot");
        Objects.requireNonNull(budget, "budget");
        String projectId = project.id().toString();
        if (!project.id().equals(snapshot.projectId())) {
            throw new IllegalArgumentException("snapshot belongs to another project");
        }

        SemanticIndexBudget.Tracker tracker = budget.tracker(dimensions);
        SourceFiles sourceFiles = sources.open(project.rootPath());
        List<SemanticDocument> documents = new ArrayList<>();
        Map<String, List<Symbol>> symbolsByFile = new LinkedHashMap<>();

        for (Symbol symbol : snapshot.symbols()) {
            if (symbol.external()) continue;
            String stableSymbolKey = "symbol:" + symbol.symbolKey();
            String symbolContent = bounded(symbolText(symbol), SYMBOL_MAX_TOKENS);
            add(documents, tracker, document(projectId, snapshot.snapshotId(), SemanticDocumentKind.SYMBOL,
                    stableSymbolKey, symbol.id(), fileId(symbol), startLine(symbol), endLine(symbol), symbolContent));

            SymbolLocation location = symbol.location();
            if (location != null) {
                symbolsByFile.computeIfAbsent(location.fileId(), ignored -> new ArrayList<>()).add(symbol);
            }
        }

        for (Map.Entry<String, List<Symbol>> entry : symbolsByFile.entrySet()) {
            String fileId = entry.getKey();
            List<Symbol> ordered = entry.getValue().stream().sorted(Comparator.comparing(Symbol::symbolKey)).toList();
            // The file is read once, here, and its symbols' excerpts are cut from that content. It goes out
            // of scope with this iteration: nothing read survives the build, so a later build rereads it.
            Optional<LocalSourceReader.SourceFile> source = sourceFiles.read(fileId);
            for (Symbol symbol : ordered) {
                SymbolLocation location = symbol.location();
                String symbolContent = bounded(symbolText(symbol), SYMBOL_MAX_TOKENS);
                String chunkText = source.flatMap(file -> chunkContent(file, location)).orElse(symbolContent);
                String chunkStableKey = "chunk:" + symbol.symbolKey() + ":" + location.startLine() + ":" + location.endLine();
                add(documents, tracker, document(projectId, snapshot.snapshotId(), SemanticDocumentKind.CHUNK,
                        chunkStableKey, symbol.id(), location.fileId(), location.startLine(), location.endLine(),
                        bounded(chunkText, CHUNK_MAX_TOKENS)));
            }
            String stableFileKey = "file:" + fileId;
            add(documents, tracker, document(projectId, snapshot.snapshotId(), SemanticDocumentKind.FILE,
                    stableFileKey, fileId, fileId, 0, 0, fileSummary(fileId, ordered)));
        }

        documents.sort(Comparator.comparing(SemanticDocument::stableKey));
        String previous = null;
        for (SemanticDocument document : documents) {
            if (document.stableKey().equals(previous)) {
                throw new IllegalStateException("duplicate semantic stable key: " + previous);
            }
            previous = document.stableKey();
        }
        return List.copyOf(documents);
    }

    /**
     * The content a CHUNK document takes from {@code source} for {@code location}: the excerpt with its context
     * lines, within the token budget. Empty when the source no longer holds these lines or holds blank text
     * there. The build and the comparison of an indexed chunk with its source both go through here.
     */
    static Optional<String> chunkContent(LocalSourceReader.SourceFile source, SymbolLocation location) {
        return source.excerpt(location, 2, CHUNK_MAX_TOKENS)
                .map(SourceExcerpt::content)
                .filter(value -> !value.isBlank())
                .map(value -> bounded(value, CHUNK_MAX_TOKENS));
    }

    private static void add(
            List<SemanticDocument> documents,
            SemanticIndexBudget.Tracker tracker,
            SemanticDocument document
    ) throws IOException {
        tracker.account(document);
        documents.add(document);
    }

    private static SemanticDocument document(
            String projectId,
            String snapshotId,
            SemanticDocumentKind kind,
            String stableKey,
            String sourceId,
            String fileId,
            int startLine,
            int endLine,
            String content
    ) {
        String checksum = Sha256.hex(kind.name() + HASH_SEPARATOR + stableKey + HASH_SEPARATOR + content);
        String id = "semantic:" + Sha256.hex(snapshotId + HASH_SEPARATOR + stableKey + HASH_SEPARATOR + checksum);
        return new SemanticDocument(id, stableKey, projectId, snapshotId, kind, sourceId,
                fileId, startLine, endLine, content, checksum);
    }

    private static String fileSummary(String fileId, List<Symbol> symbols) {
        StringBuilder aggregate = new StringBuilder();
        int usedTokens = appendWithinTokenBudget(aggregate, "file " + fileId + "\n", 0, FILE_MAX_TOKENS);
        for (Symbol symbol : symbols) {
            if (usedTokens >= FILE_MAX_TOKENS) break;
            String line = symbol.kind().name() + " "
                    + textOr(symbol.qualifiedName(), symbol.name()) + " "
                    + textOr(symbol.signature(), "") + "\n";
            usedTokens = appendWithinTokenBudget(aggregate, line, usedTokens, FILE_MAX_TOKENS);
        }
        return aggregate.toString();
    }

    private static int appendWithinTokenBudget(
            StringBuilder target,
            String value,
            int usedTokens,
            int maximumTokens
    ) {
        int remaining = maximumTokens - usedTokens;
        if (remaining <= 0) return usedTokens;
        String accepted = bounded(value, remaining);
        if (accepted.isEmpty()) return usedTokens;
        target.append(accepted);
        return Math.min(maximumTokens, usedTokens + TokenEstimator.estimate(accepted));
    }

    private static String symbolText(Symbol symbol) {
        return String.join("\n",
                "kind " + symbol.kind().name(),
                "name " + symbol.name(),
                "qualified " + textOr(symbol.qualifiedName(), symbol.name()),
                "signature " + textOr(symbol.signature(), ""),
                "language " + symbol.language(),
                "module " + textOr(symbol.moduleId(), ""));
    }

    private static String fileId(Symbol symbol) {
        return symbol.location() == null ? symbol.fileId() : symbol.location().fileId();
    }

    private static int startLine(Symbol symbol) {
        return symbol.location() == null ? 0 : symbol.location().startLine();
    }

    private static int endLine(Symbol symbol) {
        return symbol.location() == null ? 0 : symbol.location().endLine();
    }

    private static String bounded(String value, int maxTokens) {
        String text = Objects.requireNonNull(value, "value");
        return TokenEstimator.estimate(text) <= maxTokens ? text : TokenEstimator.truncate(text, maxTokens);
    }

    private static String textOr(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }
}
