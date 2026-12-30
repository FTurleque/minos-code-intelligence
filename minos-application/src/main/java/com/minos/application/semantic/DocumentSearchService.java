package com.minos.application.semantic;

import com.minos.application.resolution.ProjectResolver;
import com.minos.diagnostics.PublicErrorMessages;
import com.minos.diagnostics.UsageException;
import com.minos.git.ProjectFileListing;
import com.minos.io.BoundedInputStream;
import com.minos.io.ConfinedFileOpener;
import com.minos.registry.RegisteredProject;
import com.minos.source.DocumentAdmission;
import com.minos.source.DocumentScope;
import com.minos.source.ProjectIgnoreRules;
import com.minos.source.SourceBudgetPolicy;
import com.minos.store.cache.HeapShare;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.concurrent.TimeUnit;

/**
 * Search by words in the documentation or in the configuration files of a project, read from the disk on request.
 *
 * <p>It is apart from every code search: its results name no symbol, nothing is written to the index of the project and
 * no text is sent to a model. A file is opened only when the rules of Git and of MINOS do not set it aside, its format
 * belongs to the scope and no component of its path bears the name of a secret ({@link DocumentAdmission}); a link is
 * never followed.</p>
 *
 * <p>The corpus of a project is kept in the {@link CorpusCache} of the hybrid search. It carries the identity of the
 * files it was built from (path, size, date), read again at each request: a change that keeps both the size and the
 * date of a file is not seen.</p>
 */
public final class DocumentSearchService {

    public static final int MAX_RESULTS = 100;
    public static final int DEFAULT_RESULTS = 10;
    /** The largest file read, as for any source of a project. */
    static final long MAX_FILE_BYTES = 16L * 1024L * 1024L;
    /** The part of the heap one corpus may hold while it is built, in percent; one corpus is built at a time. */
    static final int BUILD_HEAP_PERCENT = 25;

    /** Opens one admitted file; a test replaces it to record what is opened. */
    @FunctionalInterface
    interface DocumentReader {
        byte[] read(Path projectRoot, String fileId) throws IOException;
    }

    /** The bounds of one search: the walk, the corpus, and the heap its construction may hold. */
    record Limits(SourceBudgetPolicy files, SemanticIndexBudget corpus, long buildBytes) {
        static Limits defaults(long maximumHeapBytes) {
            return new Limits(SourceBudgetPolicy.DEFAULT, SemanticIndexBudget.DEFAULT,
                    HeapShare.ceiling(Long.MAX_VALUE, BUILD_HEAP_PERCENT, maximumHeapBytes));
        }
    }

    private final ProjectResolver projects;
    private final ProjectFileListing listing;
    private final CorpusCache corpusCache;
    private final DocumentReader reader;
    private final Limits limits;
    /** Held while a corpus is read and built: concurrent constructions would add up their memory. */
    private final Object construction = new Object();

    public DocumentSearchService(ProjectResolver projects, ProjectFileListing listing, CorpusCache corpusCache) {
        this(projects, listing, corpusCache, DocumentSearchService::readConfined,
                Limits.defaults(Runtime.getRuntime().maxMemory()));
    }

    /** Test seam: the reader of the files and the bounds. */
    DocumentSearchService(ProjectResolver projects, ProjectFileListing listing, CorpusCache corpusCache,
                          DocumentReader reader, Limits limits) {
        this.projects = Objects.requireNonNull(projects, "projects");
        this.listing = Objects.requireNonNull(listing, "listing");
        this.corpusCache = Objects.requireNonNull(corpusCache, "corpusCache");
        this.reader = Objects.requireNonNull(reader, "reader");
        this.limits = Objects.requireNonNull(limits, "limits");
    }

    public DocumentResponse search(String projectReference, DocumentRequest request) throws IOException {
        Objects.requireNonNull(request, "request");
        RegisteredProject project = projects.resolve(projectReference);
        Selection selection = select(project.rootPath(), request.scope());
        CachedDocuments corpus = corpus(project, request.scope(), selection);

        LexicalCorpus.Query query = corpus.lexical().query(request.query());
        // The passages follow the order of the paths, then of the lines: at equal scores the lower index comes first.
        Comparator<Ranked> bestFirst = Comparator.comparingDouble(Ranked::score).reversed()
                .thenComparingInt(Ranked::index);
        PriorityQueue<Ranked> best = new PriorityQueue<>(bestFirst.reversed());
        for (int index = 0; index < corpus.passages().size(); index++) {
            double score = query.score(index);
            if (score <= 0.0) continue;
            best.add(new Ranked(index, score));
            if (best.size() > request.limit()) best.remove();
        }
        List<DocumentHit> hits = best.stream().sorted(bestFirst)
                .map(ranked -> corpus.passages().get(ranked.index()).hit(ranked.score())).toList();
        return new DocumentResponse(project.id().toString(), request.scope().wireName(), corpus.filesRead(),
                selection.secretNamed(), corpus.unreadable(), hits, limitations(selection));
    }

    private static List<String> limitations(Selection selection) {
        List<String> limitations = new ArrayList<>(List.of("SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE",
                "DOCUMENT_SEARCH_IS_LEXICAL_ONLY", "SENSITIVE_VALUES_IN_ORDINARY_FILES_NOT_DETECTED"));
        if (!selection.gitRulesApplied()) limitations.add("GIT_IGNORE_RULES_NOT_APPLICABLE");
        if (selection.nestedRepositoriesLeftOut()) limitations.add("NESTED_GIT_REPOSITORIES_NOT_SEARCHED");
        if (selection.conditionalConfigurationLeftOut()) limitations.add("GIT_CONDITIONAL_CONFIGURATION_NOT_READ");
        return List.copyOf(limitations);
    }

    /** Which files the search may open, in the order of their paths. Only ignore files are read here. */
    private Selection select(Path root, DocumentScope scope) throws IOException {
        ProjectFileListing.FileListing listed;
        try {
            requireOrdinaryRulesFile(root, ".minosignore");
            requireOrdinaryRulesFile(root, ".gitignore");
            ProjectIgnoreRules rules = ProjectIgnoreRules.loadStrictly(root);
            listed = listing.list(root, rules, limits.files());
            // The index goes on without a rule it cannot apply; here that would open a file its author sets aside.
            // Under Git, the listing has already applied the rules of .gitignore, or refused them.
            int unusable = listed.gitRulesApplied() ? rules.discardedMinosRuleCount() : rules.discardedRuleCount();
            if (unusable > 0) {
                throw new IOException("An ignore rule of the project cannot be applied; correct or remove it");
            }
        } catch (IOException failure) {
            // A failure of the file system names an absolute path in its message.
            if (failure.getMessage() != null && !PublicErrorMessages.looksSensitive(failure.getMessage())) throw failure;
            throw new IOException("The files of the project cannot be listed", failure);
        }
        List<ProjectFileListing.ListedFile> admitted = new ArrayList<>();
        int secretNamed = 0;
        for (ProjectFileListing.ListedFile file : listed.files()) {
            if (!DocumentAdmission.inScope(scope, file.path())) continue;
            if (DocumentAdmission.secretNamed(file.path())) secretNamed++;
            else admitted.add(file);
        }
        admitted.sort(Comparator.comparing(ProjectFileListing.ListedFile::path));
        return new Selection(listed.gitRulesApplied(), listed.nestedRepositoriesLeftOut(),
                listed.conditionalConfigurationLeftOut(), admitted, secretNamed, identity(admitted));
    }

    /** {@link ProjectIgnoreRules} passes over a link in place of its file: here the rules it leads to are missed. */
    private static void requireOrdinaryRulesFile(Path root, String name) throws IOException {
        BasicFileAttributes attributes;
        try {
            attributes = Files.readAttributes(
                    root.resolve(name), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
        } catch (NoSuchFileException absent) {
            return;
        }
        if (attributes.isSymbolicLink() || attributes.isOther()) {
            throw new IOException("The " + name + " of the project is a link; only an ordinary file is applied");
        }
    }

    /** What the corpus of these files is known by: their paths, sizes and dates. */
    private static String identity(List<ProjectFileListing.ListedFile> files) throws IOException {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required by the Java platform", impossible);
        }
        try (DataOutputStream output = new DataOutputStream(
                new DigestOutputStream(OutputStream.nullOutputStream(), digest))) {
            for (ProjectFileListing.ListedFile file : files) {
                output.writeInt(file.path().length());
                output.writeChars(file.path());
                output.writeLong(file.sizeBytes());
                output.writeLong(file.lastModified().to(TimeUnit.NANOSECONDS));
            }
        }
        return HexFormat.of().formatHex(digest.digest());
    }

    private CachedDocuments corpus(RegisteredProject project, DocumentScope scope, Selection selection)
            throws IOException {
        CorpusCache.Key key = new CorpusCache.Key(project.id(), switch (scope) {
            case DOCUMENTATION -> CorpusCache.Kind.DOCUMENTATION;
            case CONFIGURATION -> CorpusCache.Kind.CONFIGURATION;
        });
        CachedDocuments cached = corpusCache.find(key, selection.identity(), CachedDocuments.class);
        if (cached != null) return cached;
        synchronized (construction) {
            // Another request may have built it meanwhile.
            cached = corpusCache.find(key, selection.identity(), CachedDocuments.class);
            if (cached != null) return cached;
            Construction built = new Construction(selection.files().size());
            for (ProjectFileListing.ListedFile file : selection.files()) {
                built.add(project.rootPath(), file, scope == DocumentScope.DOCUMENTATION);
            }
            CachedDocuments next = built.corpus(selection.identity());
            // A failure to open a file may end without any change of its size or date: it is not remembered.
            return built.openingFailed ? next : corpusCache.keep(key, next, next.weight(), CachedDocuments.class);
        }
    }

    /** The reading of the admitted files, under the budgets of a semantic index. */
    private final class Construction {
        private final List<Passage> passages = new ArrayList<>();
        private final int files;
        private int unreadable;
        private boolean openingFailed;
        private long contentBytes;
        private long heldBytes;

        private Construction(int files) {
            this.files = files;
        }

        private void add(Path root, ProjectFileListing.ListedFile file, boolean markdown) throws IOException {
            if (file.sizeBytes() > MAX_FILE_BYTES) {
                unreadable++;
                return;
            }
            String text;
            try {
                text = decode(reader.read(root, file.path()));
            } catch (CharacterCodingException notUtf8) {
                unreadable++;
                return;
            } catch (IOException notOpened) {
                // Counted in the answer: the file was removed, replaced by a link or locked since it was listed.
                unreadable++;
                openingFailed = true;
                return;
            }
            DocumentSections.split(text, markdown, SemanticDocumentFactory.CHUNK_MAX_TOKENS,
                    section -> add(new Passage(file.path(), section)));
        }

        private void add(Passage passage) throws IOException {
            if (passages.size() >= limits.corpus().maxDocuments()) {
                throw new IOException("The documents of the project exceed the budget of "
                        + limits.corpus().maxDocuments() + " sections; set files aside with .minosignore");
            }
            contentBytes += passage.section().content().getBytes(StandardCharsets.UTF_8).length;
            if (contentBytes > limits.corpus().maxContentBytes()) {
                throw new IOException("The documents of the project exceed the content budget of "
                        + limits.corpus().maxContentBytes() + " bytes; set files aside with .minosignore");
            }
            heldBytes += passage.weight();
            if (heldBytes > limits.buildBytes()) throw tooLargeForTheHeap();
            passages.add(passage);
        }

        private CachedDocuments corpus(String identity) throws IOException {
            LexicalCorpus lexical = LexicalCorpus.within(
                    passages.stream().map(passage -> passage.section().content()).toList(),
                    limits.buildBytes() - heldBytes).orElseThrow(DocumentSearchService::tooLargeForTheHeap);
            return new CachedDocuments(identity, passages, lexical, files - unreadable, unreadable);
        }
    }

    private static IOException tooLargeForTheHeap() {
        return new IOException("The documents of the project exceed the memory a search may use; set files aside with "
                + ".minosignore or give MINOS more memory");
    }

    /** Strict decoding: a file that is not UTF-8 is counted, never shown with replacement characters. */
    private static String decode(byte[] bytes) throws CharacterCodingException {
        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(bytes)).toString();
        return text.startsWith("\uFEFF") ? text.substring(1) : text;
    }

    private static byte[] readConfined(Path projectRoot, String fileId) throws IOException {
        Path relative = Path.of(fileId.replace("/", projectRoot.getFileSystem().getSeparator()));
        try (InputStream input = new BoundedInputStream(
                Channels.newInputStream(ConfinedFileOpener.openConfinedRegularFile(projectRoot, relative)),
                MAX_FILE_BYTES, "document")) {
            return input.readAllBytes();
        }
    }

    private record Selection(boolean gitRulesApplied, boolean nestedRepositoriesLeftOut,
                             boolean conditionalConfigurationLeftOut, List<ProjectFileListing.ListedFile> files,
                             int secretNamed, String identity) {
    }

    private record Ranked(int index, double score) {
    }

    private record Passage(String fileId, DocumentSections.Section section) {
        /** The path and the heading are shared by the passages of a file: counting them each time only adds margin. */
        private long weight() {
            return 128L + CorpusCache.stringWeight(fileId) + CorpusCache.stringWeight(section.heading())
                    + CorpusCache.stringWeight(section.content());
        }

        private DocumentHit hit(double score) {
            return new DocumentHit(fileId, section.startLine(), section.endLine(), section.heading(),
                    section.content(), score, section.truncated());
        }
    }

    private record CachedDocuments(String identity, List<Passage> passages, LexicalCorpus lexical, int filesRead,
                                   int unreadable) implements CorpusCache.Corpus {
        private CachedDocuments {
            passages = List.copyOf(passages);
        }

        private long weight() {
            long weight = CorpusCache.saturatingAdd(4_096L, lexical.weight(CorpusCache::stringWeight));
            for (Passage passage : passages) weight = CorpusCache.saturatingAdd(weight, passage.weight());
            return weight;
        }
    }

    /** One request; a wrong value is a {@link UsageException}, before any file is looked at. */
    public record DocumentRequest(String query, DocumentScope scope, int limit) {
        public DocumentRequest {
            query = HybridSearchService.requireQuery(query);
            Objects.requireNonNull(scope, "scope");
            if (limit < 1 || limit > MAX_RESULTS) {
                throw new UsageException("limit must be between 1 and " + MAX_RESULTS);
            }
        }

        /** The request a surface received: {@code scope} is the name of a scope, which has no default. */
        public static DocumentRequest of(String query, String scope, int limit) {
            return new DocumentRequest(query, DocumentScope.ofWireName(scope).orElseThrow(
                    () -> new UsageException("scope must be documentation or configuration")), limit);
        }
    }

    /**
     * A section that answers the request. It is text found in a file, not a fact about the code.
     *
     * @param heading   the nearest Markdown heading, or {@code null}
     * @param truncated whether the content is only a part of a line too long for an excerpt
     */
    public record DocumentHit(String fileId, int startLine, int endLine, String heading, String content, double score,
                              boolean truncated) {
    }

    /**
     * @param filesSearched          files read
     * @param secretNamedFilesSkipped files of the scope set aside by their name alone
     * @param unreadableFilesSkipped files too large, not in UTF-8 or that could not be opened
     */
    public record DocumentResponse(String projectId, String scope, int filesSearched, int secretNamedFilesSkipped,
                                   int unreadableFilesSkipped, List<DocumentHit> hits, List<String> limitations) {
        public DocumentResponse {
            hits = List.copyOf(Objects.requireNonNull(hits, "hits"));
            limitations = List.copyOf(Objects.requireNonNull(limitations, "limitations"));
        }
    }
}
