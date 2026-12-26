package com.minos.bootstrap.semantic;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.application.semantic.HybridSearchService;
import com.minos.application.semantic.LocalHashEmbeddingProvider;
import com.minos.application.semantic.SemanticIndexService;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.PositionEncoding;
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
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Benchmark of the hybrid search on the Java sources of a directory: weight of the corpus kept in memory, duration of
 * the synchronization of its semantic index, of the first search (which builds the corpus) and of each query once the
 * corpus is cached. It asserts nothing. It is a main class of the test sources whose name matches no Surefire
 * inclusion pattern: it never runs in {@code mvn verify}. Compile with
 * {@code mvnw -pl minos-bootstrap -am test-compile dependency:build-classpath -Dmdep.outputFile=<file>}, then run it with
 * the arguments {@code <sources> <empty work directory> <repetitions> <iterations>}.
 *
 * <p>The contents are real sources; the symbols are approximate: type and method declarations found by a regular
 * expression, without relationship nor provider. The vectors come from the deterministic local-hash provider.</p>
 *
 * <p>Output, one line per value: {@code METRIC\tsection\tname\tvalue}. A duration is a median; {@code .p95} follows it
 * for the queries.</p>
 */
public final class HybridSearchBenchmark {

    private static final String PROJECT = "hybrid-benchmark";
    /** Few enough for the whole vector index to stay cached: its decoding would hide the cost of the lexical signal. */
    private static final int DIMENSIONS = 64;
    private static final int WARMUP = 15;
    /** Plain words, natural questions, then compound identifiers, which the segmentation turns into more terms. */
    private static final List<String> QUERIES = List.of(
            "snapshot store", "hybrid search normalize query", "publish knowledge snapshot pointer",
            "where is the active snapshot loaded", "authentication",
            "ImpactAnalysisService", "SemanticVectorStore replaceConditionally", "MAX_QUERY_UTF8_BYTES");
    private static final Pattern DECLARATION = Pattern.compile(
            "^\\s*(?:(?:public|protected|private|static|final|abstract|sealed|default|synchronized)\\s+)*"
                    + "(?:(?:class|interface|enum|record)\\s+(?<type>\\w+)"
                    + "|(?!return|new|throw|else|case)[\\w<>\\[\\],.? ]+\\s+(?<method>\\w+)\\((?<parameters>[^;]*)\\{\\s*$)");
    private static final Origin ORIGIN = new Origin("benchmark", "TEST", "1", "run", OriginType.OTHER);

    private HybridSearchBenchmark() {
    }

    public static void main(String[] arguments) throws IOException {
        Path sources = Path.of(arguments[0]).toAbsolutePath();
        Path work = Files.createDirectories(Path.of(arguments[1]).toAbsolutePath());
        int repetitions = Integer.parseInt(arguments[2]);
        int iterations = Integer.parseInt(arguments[3]);
        Path home = work.resolve("home");
        String projectId;
        try (MinosApplication application = MinosApplication.builder(home).build()) {
            RegisteredProject project = MinosApplicationTestAccess.projectRegistry(application).registerProject(sources, PROJECT);
            projectId = project.id().toString();
            List<Symbol> symbols = symbols(sources, projectId);
            MinosApplicationTestAccess.snapshotStore(application)
                    .publish(project.id(), "benchmark-snapshot", symbols, List.of(), List.of());
            metric("corpus", "symbols", symbols.size());
        }
        measure("structured", home, projectId, false, repetitions, iterations);
        measure("semantic", home, projectId, true, repetitions, iterations);
    }

    private static void measure(String section, Path home, String projectId, boolean semantic, int repetitions,
                                int iterations) throws IOException {
        long[] synchronizations = new long[repetitions];
        long[] firstSearches = new long[repetitions];
        for (int repetition = 0; repetition < repetitions; repetition++) {
            try (MinosApplication application = open(home, semantic)) {
                if (semantic) {
                    application.semanticVectorStore().delete(projectId);
                    long started = System.nanoTime();
                    SemanticIndexService.UpdateReport report = application.semanticIndexService().synchronize(projectId);
                    synchronizations[repetition] = System.nanoTime() - started;
                    if (repetition == 0) metric(section, "documents", report.documentCount());
                }
                MinosApplicationTestAccess.snapshotStore(application)
                        .loadActiveKnowledge(UUID.fromString(projectId)).orElseThrow();
                System.gc();
                long started = System.nanoTime();
                search(application, projectId, QUERIES.getFirst());
                firstSearches[repetition] = System.nanoTime() - started;
                HybridSearchService.CorpusCacheStats corpus = application.hybridSearchService().corpusCacheStats();
                if (corpus.entries() != 1) throw new IllegalStateException("the corpus is not cached: raise the heap");
                if (repetition == repetitions - 1) {
                    metric(section, "corpusWeightBytes", corpus.weightBytes());
                    queries(section, application, projectId, iterations);
                }
            }
        }
        if (semantic) metric(section, "synchronizeMicros", percentile(synchronizations, 50) / 1_000L);
        metric(section, "firstSearchMicros", percentile(firstSearches, 50) / 1_000L);
    }

    private static void queries(String section, MinosApplication application, String projectId, int iterations)
            throws IOException {
        for (String query : QUERIES) {
            for (int warm = 0; warm < WARMUP; warm++) search(application, projectId, query);
            long[] nanos = new long[iterations];
            int hits = 0;
            for (int iteration = 0; iteration < iterations; iteration++) {
                long started = System.nanoTime();
                hits = search(application, projectId, query);
                nanos[iteration] = System.nanoTime() - started;
            }
            metric(section, "query[" + query + "].micros", percentile(nanos, 50) / 1_000L);
            metric(section, "query[" + query + "].p95", percentile(nanos, 95) / 1_000L);
            metric(section, "query[" + query + "].hits", hits);
        }
    }

    private static int search(MinosApplication application, String projectId, String query) throws IOException {
        return application.hybridSearchService().search(projectId, new HybridSearchService.HybridRequest(query,
                HybridSearchService.MAX_RESULTS, 0.0)).hits().size();
    }

    private static MinosApplication open(Path home, boolean semantic) throws IOException {
        MinosApplication.Builder builder = MinosApplication.builder(home);
        return semantic ? builder.embeddingProvider(new LocalHashEmbeddingProvider(DIMENSIONS)).build() : builder.build();
    }

    private static List<Symbol> symbols(Path root, String projectId) throws IOException {
        List<Path> files;
        try (Stream<Path> tree = Files.walk(root)) {
            files = tree.filter(path -> path.toString().endsWith(".java")).sorted().toList();
        }
        List<Symbol> symbols = new ArrayList<>();
        for (Path file : files) {
            String fileId = root.relativize(file).toString().replace('\\', '/');
            String type = file.getFileName().toString().replace(".java", "");
            List<String> lines = Files.readAllLines(file);
            for (int index = 0; index < lines.size(); index++) {
                Matcher declaration = DECLARATION.matcher(lines.get(index));
                if (!declaration.find()) continue;
                boolean isType = declaration.group("type") != null;
                String name = isType ? declaration.group("type") : declaration.group("method");
                String signature = isType ? "" : "(" + declaration.group("parameters").replaceAll("\\).*", ")");
                String key = fileId + "#" + name + "@" + index;
                symbols.add(new Symbol("sym-" + key, "key-" + key, SymbolIdentityQuality.CANONICAL, projectId,
                        fileId.split("/")[0], fileId, null, isType ? SymbolKind.CLASS : SymbolKind.METHOD, name,
                        isType ? name : type + "." + name, signature, "java",
                        new SymbolLocation(fileId, index + 1, 0, blockEnd(lines, index) + 1, 1,
                                PositionEncoding.UTF16_CODE_UNITS),
                        ResolutionStatus.RESOLVED, ORIGIN, false, false, Set.of()));
            }
        }
        return symbols;
    }

    /** The line that closes the first brace opened from {@code start}; braces in literals make it approximate. */
    private static int blockEnd(List<String> lines, int start) {
        int depth = 0;
        for (int index = start; index < lines.size(); index++) {
            String line = lines.get(index);
            for (int column = 0; column < line.length(); column++) {
                if (line.charAt(column) == '{') depth++;
                else if (line.charAt(column) == '}' && --depth == 0) return index;
            }
        }
        return lines.size() - 1;
    }

    private static long percentile(long[] values, int percent) {
        long[] sorted = values.clone();
        Arrays.sort(sorted);
        return sorted[(int) Math.ceil(percent / 100.0 * sorted.length) - 1];
    }

    private static void metric(String section, String name, long value) {
        System.out.println(String.format(Locale.ROOT, "METRIC\t%s\t%s\t%d", section, name, value));
    }
}
