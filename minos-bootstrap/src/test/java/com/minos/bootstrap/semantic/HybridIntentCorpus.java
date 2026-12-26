package com.minos.bootstrap.semantic;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.application.semantic.HybridSearchService;
import com.minos.domain.CodeEntityRef;
import com.minos.domain.CodeEntityType;
import com.minos.domain.InformationNature;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.PositionEncoding;
import com.minos.domain.Relationship;
import com.minos.domain.RelationshipKind;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.domain.SymbolLocation;
import com.minos.registry.RegisteredProject;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * A small corpus of named classes and functions, with queries in plain words, exact identifiers and prose. It is
 * hand-written: it shows how the lexical ranking reacts to compound identifiers, not the recall on a real project.
 * The relevance unit is the file: the documents of one file count once, at the rank of the first of them.
 */
final class HybridIntentCorpus {

    static final String PROJECT = "hybrid-intents";
    static final int TOP = 3;

    /** Query to the only relevant file: plain words first, then the queries that must not lose anything. */
    static final Map<String, String> RELEVANT_FILES = relevantFiles();

    private static final Origin ORIGIN = new Origin("fixture", "TEST", "1", "run-intents", OriginType.OTHER);

    private HybridIntentCorpus() {
    }

    private static Map<String, String> relevantFiles() {
        Map<String, String> relevant = new LinkedHashMap<>();
        relevant.put("authentication policy", "src/AuthenticationPolicy.java");
        relevant.put("where is the authentication policy enforced", "src/AuthenticationPolicy.java");
        relevant.put("token expiry", "src/AuthenticationPolicy.java");
        relevant.put("snapshot repository", "src/SnapshotRepository.java");
        relevant.put("http server config", "src/HTTPServerConfig.java");
        relevant.put("retry backoff", "src/retry_with_backoff.py");
        relevant.put("impact analysis", "src/ImpactAnalysisService.java");
        // Exact identifiers and prose: found before any segmentation, they must stay found.
        relevant.put("HTTPServerConfig", "src/HTTPServerConfig.java");
        relevant.put("retry_with_backoff", "src/retry_with_backoff.py");
        relevant.put("SnapshotRepository persistActive", "src/SnapshotRepository.java");
        relevant.put("nightly archive", "src/ReleaseNotes.java");
        relevant.put("the server policy", "src/ReleaseNotes.java");
        relevant.put("snapshot report", "src/ReleaseNotes.java");
        return relevant;
    }

    static void install(MinosApplication application, Path root) throws IOException {
        install(application, root, false);
    }

    /** The same corpus, where the class of each file also contains its member: every symbol has a degree of one. */
    static void installWithContainment(MinosApplication application, Path root) throws IOException {
        install(application, root, true);
    }

    private static void install(MinosApplication application, Path root, boolean containment) throws IOException {
        RegisteredProject project = MinosApplicationTestAccess.projectRegistry(application).registerProject(root, PROJECT);
        List<Symbol> symbols = new ArrayList<>();
        write(root, project, symbols, "src/AuthenticationPolicy.java", "AuthenticationPolicy", "enforceTokenExpiry", """
                class AuthenticationPolicy {
                    void enforceTokenExpiry(Token token) {
                        if (token.isExpired()) throw new AccessDeniedException();
                    }
                }
                """);
        write(root, project, symbols, "src/SnapshotRepository.java", "SnapshotRepository", "persistActive", """
                class SnapshotRepository {
                    void persistActive(Snapshot value) {
                        writer.write(value);
                    }
                }
                """);
        write(root, project, symbols, "src/HTTPServerConfig.java", "HTTPServerConfig", "readTimeoutMillis", """
                class HTTPServerConfig {
                    int readTimeoutMillis() {
                        return timeout;
                    }
                }
                """);
        write(root, project, symbols, "src/retry_with_backoff.py", "retry_with_backoff", "next_delay", """
                def retry_with_backoff(call):
                    def next_delay(attempt):
                        return base * attempt
                    return call()
                """);
        write(root, project, symbols, "src/ImpactAnalysisService.java", "ImpactAnalysisService", "computeReach", """
                class ImpactAnalysisService {
                    Set<Node> computeReach(Node root) {
                        return walk(root);
                    }
                }
                """);
        write(root, project, symbols, "src/ReleaseNotes.java", "ReleaseNotes", "publish", """
                class ReleaseNotes {
                    // the nightly archive follows the server policy, then the snapshot report is sent
                    void publish() { }
                }
                """);
        write(root, project, symbols, "src/TokenCounter.java", "TokenCounter", "count", """
                class TokenCounter {
                    int count(String text) { return text.length(); }
                }
                """);
        write(root, project, symbols, "src/AnalysisReport.java", "AnalysisReport", "render", """
                class AnalysisReport {
                    String render() { return body; }
                }
                """);
        write(root, project, symbols, "src/PolicyServer.java", "PolicyServer", "start", """
                class PolicyServer {
                    void start() { }
                }
                """);
        MinosApplicationTestAccess.snapshotStore(application)
                .publish(project.id(), "hybrid-intents-snapshot", symbols, List.of(),
                        containment ? containment(project, symbols) : List.of());
    }

    /** {@link #write} adds the class of a file, then its member. */
    private static List<Relationship> containment(RegisteredProject project, List<Symbol> symbols) {
        List<Relationship> relationships = new ArrayList<>();
        for (int index = 0; index < symbols.size(); index += 2) {
            relationships.add(new Relationship("rel-" + index, project.id().toString(),
                    new CodeEntityRef(CodeEntityType.SYMBOL, symbols.get(index).id()),
                    new CodeEntityRef(CodeEntityType.SYMBOL, symbols.get(index + 1).id()), null, RelationshipKind.CONTAINS,
                    null, ResolutionStatus.RESOLVED, InformationNature.FACTUAL, null, ORIGIN, List.of()));
        }
        return relationships;
    }

    /** One line per query, then the means: recall at {@link #TOP} and reciprocal rank of the relevant file. */
    static String evaluate(MinosApplication application) throws IOException {
        SemanticSearchEvaluator evaluator = new SemanticSearchEvaluator();
        StringBuilder report = new StringBuilder();
        double recall = 0.0;
        double reciprocalRank = 0.0;
        for (Map.Entry<String, String> entry : RELEVANT_FILES.entrySet()) {
            List<String> files = application.hybridSearchService().lexicalBaseline(PROJECT, entry.getKey(), 1_000).stream()
                    .map(HybridSearchService.HybridHit::document).map(document -> document.fileId()).distinct().toList();
            SemanticSearchEvaluator.Evaluation evaluation = evaluator.evaluate(files, Set.of(entry.getValue()), TOP);
            recall += evaluation.recallAtK();
            reciprocalRank += evaluation.mrr();
            report.append(line(entry.getKey(), evaluation.recallAtK(), evaluation.mrr()));
        }
        int queries = RELEVANT_FILES.size();
        return report.append(line("mean", recall / queries, reciprocalRank / queries)).toString();
    }

    private static String line(String label, double recall, double reciprocalRank) {
        return String.format(Locale.ROOT, "%s | %.3f | %.3f%n", label, recall, reciprocalRank).replace("\r\n", "\n");
    }

    private static void write(Path root, RegisteredProject project, List<Symbol> symbols, String fileId, String type,
                              String member, String source) throws IOException {
        Path file = root.resolve(fileId);
        Files.createDirectories(file.getParent());
        Files.writeString(file, source);
        symbols.add(symbol(project, fileId, SymbolKind.CLASS, type, type, 1));
        symbols.add(symbol(project, fileId, SymbolKind.METHOD, member, type + "." + member, 2));
    }

    private static Symbol symbol(RegisteredProject project, String fileId, SymbolKind kind, String name,
                                 String qualifiedName, int line) {
        String key = fileId + "#" + qualifiedName;
        return new Symbol("sym-" + key, "key-" + key, SymbolIdentityQuality.CANONICAL, project.id().toString(), "module",
                fileId, null, kind, name, qualifiedName, "", "java",
                new SymbolLocation(fileId, line, 0, line, 1, PositionEncoding.UTF16_CODE_UNITS),
                ResolutionStatus.RESOLVED, ORIGIN, false, false, Set.of());
    }
}
