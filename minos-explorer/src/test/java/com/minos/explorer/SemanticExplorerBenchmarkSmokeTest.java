package com.minos.explorer;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.PositionEncoding;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.domain.SymbolLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Keeps the semantic benchmark harness ({@link SemanticExplorerBenchmark}) in step with the code: it runs the
 * harness on a tiny local index and checks that every expected measure is emitted, that every route of the
 * exploration surface is measured, and that a measure that cannot be taken is named with its reason. It also runs it
 * on an index the product built in a temporary home, to check that this home is not written and that no output names
 * what the index holds. It asserts no duration.
 */
class SemanticExplorerBenchmarkSmokeTest {

    private static final String DATASET = "local-n300-d32";

    /** The measures the harness emits for one local dataset, section by section, in no particular order. */
    private static final Set<String> EXPECTED_MEASURES = new TreeSet<>(List.of(
            "dataset/documents", "dataset/dimensions", "dataset/writeMillis", "dataset/beyondBuildBudget",
            "projection/documents", "projection/durationMillis", "projection/passes", "projection/iterations",
            "projection/inMemory", "projection/vectorPages",
            "projection/vectorsRead", "projection/peakWorkingBytes", "projection/pointCount",
            "projection/candidateCount", "projection/sampled",
            "heap/retainedBeforeFirstCallBytes", "heap/retainedAfterListBytes", "heap/retainedAfterNeighborsBytes",
            "heap/retainedAfterAllPointsBytes")) {
        {
            for (String scenario : List.of("projects", "list-first", "list-deep", "detail", "neighbors",
                    "projection-status", "projection-points", "search")) {
                for (String statistic : List.of("coldMicros", "p50Micros", "p95Micros", "maxMicros",
                        "allocatedBytesPerRequest", "responseBytes")) {
                    add("explorer/" + scenario + "." + statistic);
                }
            }
        }
    };

    /** The measures of an existing index whose preparation is not asked for. */
    private static final Set<String> EXISTING_MEASURES = new TreeSet<>(EXPECTED_MEASURES) {
        {
            removeIf(measure -> measure.startsWith("projection/"));
            removeAll(List.of("dataset/writeMillis", "dataset/beyondBuildBudget"));
            addAll(List.of("dataset/projectionPoints", "dataset/projectionState"));
        }
    };

    private static final String MARKER = "zqxmarker";
    private static final List<String> FILES =
            List.of("src/" + MARKER + "/One.java", "src/" + MARKER + "/Two.java", "src/" + MARKER + "/Three.java");

    private static final Pattern ABSOLUTE_PATH = Pattern.compile("(?i)([a-z]:[\\\\/])|(^|\\s)/[^\\s]");

    @Test
    void everyRouteOfTheSurfaceHasAMeasuredScenario() {
        Set<ExplorerApi.Route> unmeasured = EnumSet.allOf(ExplorerApi.Route.class);
        unmeasured.removeAll(SemanticExplorerBenchmark.MEASURED_ROUTES.keySet());
        assertTrue(unmeasured.isEmpty(), "routes of ExplorerApi without a measured scenario: " + unmeasured);
        assertEquals(EnumSet.allOf(ExplorerApi.Route.class), SemanticExplorerBenchmark.MEASURED_ROUTES.keySet());
    }

    @Test
    void aTinyLocalIndexEmitsEveryExpectedMeasureWithAValue(@TempDir Path temp) {
        Run run = run(temp, UnaryOperator.identity(), "--dataset=local:300");

        assertEquals(0, run.code(), run.err());
        assertEquals(List.of(), run.refused(), run.out());
        assertEquals(EXPECTED_MEASURES, run.measures(DATASET), run.out());
        assertEquals(EXPECTED_MEASURES.size(), run.metricLines().size(), "a measure emitted twice: " + run.out());
        for (String line : run.metricLines()) {
            String value = line.split("\t", -1)[4];
            assertTrue(value.matches("-?[0-9]+"), "a measure without an integer value: " + line);
        }
        assertTrue(run.out().contains("METRIC\tdataset\t" + DATASET + "\tdocuments\t300"), run.out());
        assertTrue(run.out().contains("METRIC\tprojection\t" + DATASET + "\tpointCount\t300"), run.out());
    }

    @Test
    void aPostgresqlDatasetWithoutUrlIsNamedAndTheLocalDatasetIsStillMeasured(@TempDir Path temp) {
        Run run = run(temp, UnaryOperator.identity(), "--dataset=local:200", "--dataset=postgresql:200");

        assertNotEquals(0, run.code(), run.out());
        assertEquals(List.of("REFUSED\tdataset\tpostgresql-n200-d32\tmissing parameter --postgres-url",
                        "REFUSED\tprojection\tpostgresql-n200-d32\tmissing parameter --postgres-url",
                        "REFUSED\texplorer\tpostgresql-n200-d32\tmissing parameter --postgres-url",
                        "REFUSED\theap\tpostgresql-n200-d32\tmissing parameter --postgres-url"),
                run.refused(), run.out());
        assertFalse(run.measures("local-n200-d32").isEmpty(), run.out());
        assertTrue(run.measures("postgresql-n200-d32").isEmpty(), run.out());
    }

    @Test
    void aPreparationOverItsMemoryBudgetIsRefusedWithTheMotiveOfTheService(@TempDir Path temp) {
        Run run = run(temp, UnaryOperator.identity(), "--dataset=local:300", "--max-memory-bytes=1");

        assertNotEquals(0, run.code(), run.out());
        assertEquals(1, run.refused().size(), run.out());
        String refusal = run.refused().getFirst();
        assertTrue(refusal.startsWith("REFUSED\tprojection\t" + DATASET + "\tMEMORY_BUDGET_EXCEEDED: "), refusal);
        assertTrue(run.measures(DATASET).stream().noneMatch(name -> name.startsWith("projection/")), run.out());
        assertTrue(run.measures(DATASET).contains("explorer/list-first.p50Micros"), run.out());
    }

    @Test
    void anExpectedRefusalThatIsObservedIsNamedAndEndsWithAZeroCode(@TempDir Path temp) {
        Run run = run(temp, SemanticExplorerBenchmarkSmokeTest::refuseTheDecodingRoutes,
                "--dataset=local:300:expect-refusal=DOCUMENTS+DOCUMENT+NEIGHBORS+SEARCH");

        assertEquals(0, run.code(), run.err());
        List<String> scenarios = run.refused().stream().map(line -> line.split("\t", -1)[3])
                .map(reason -> reason.substring(0, reason.indexOf(':'))).toList();
        assertEquals(List.of("list-first", "list-deep", "detail", "neighbors", "search"), scenarios, run.out());
        for (String line : run.refused()) {
            assertTrue(line.contains("http 500 INTERNAL_ERROR"), "a refusal without the answer of the product: " + line);
        }
        for (String scenario : List.of("list-first", "list-deep", "detail", "neighbors", "search")) {
            assertTrue(run.measures(DATASET).stream().noneMatch(name -> name.startsWith("explorer/" + scenario + ".")),
                    scenario + " has a latency although it was refused: " + run.out());
        }
        assertTrue(run.measures(DATASET).contains("explorer/projection-points.p50Micros"), run.out());
    }

    @Test
    void anExpectedRefusalThatNoLongerHappensEndsWithANonZeroCodeAndAsksToRemoveIt(@TempDir Path temp) {
        Run run = run(temp, UnaryOperator.identity(),
                "--dataset=local:300:expect-refusal=DOCUMENTS+DOCUMENT+NEIGHBORS+SEARCH");

        assertNotEquals(0, run.code(), run.out());
        assertEquals(List.of(), run.refused(), run.out());
        assertTrue(run.measures(DATASET).contains("explorer/list-first.p50Micros"), run.out());
        assertTrue(run.err().contains("remove DOCUMENTS from the expected refusals of " + DATASET), run.err());
    }

    @Test
    void twoRunsWithTheSameSeedGiveTheSameDocumentsPassesAndVectorsRead(@TempDir Path temp) {
        Run first = run(temp.resolve("first"), UnaryOperator.identity(), "--dataset=local:300");
        Run second = run(temp.resolve("second"), UnaryOperator.identity(), "--dataset=local:300");

        assertEquals(0, first.code(), first.err());
        assertEquals(0, second.code(), second.err());
        for (String measure : List.of("dataset/documents", "projection/documents", "projection/passes",
                "projection/vectorsRead", "projection/vectorPages", "projection/pointCount")) {
            String value = first.value(DATASET, measure);
            assertFalse(value.isEmpty(), measure + " missing: " + first.out());
            assertEquals(value, second.value(DATASET, measure), measure + " differs between two runs of the same seed");
        }
    }

    @Test
    void noRefusalReasonCarriesAnAbsolutePathOrASecret(@TempDir Path temp) throws Exception {
        Path secret = temp.resolve("postgres-secret.txt");
        Files.writeString(secret, "s3cr3t-value", StandardCharsets.UTF_8);
        Run run = run(temp, SemanticExplorerBenchmarkSmokeTest::refuseTheDecodingRoutes,
                "--dataset=local:200:expect-refusal=DOCUMENTS+DOCUMENT+NEIGHBORS+SEARCH", "--dataset=postgresql:200",
                "--postgres-url=jdbc:postgresql://127.0.0.1:1/bench?password=s3cr3t-value",
                "--postgres-user=bench", "--postgres-password-file=" + secret, "--max-memory-bytes=1");

        assertFalse(run.refused().isEmpty(), run.out());
        for (String line : run.refused()) {
            String reason = line.split("\t", -1)[3];
            assertFalse(reason.contains("s3cr3t-value"), line);
            assertFalse(reason.contains(temp.toString()), line);
            assertFalse(reason.contains("jdbc:"), line);
            assertFalse(ABSOLUTE_PATH.matcher(reason).find(), line);
        }
        assertFalse(run.out().contains("s3cr3t-value"), run.out());
        assertFalse(run.err().contains("s3cr3t-value"), run.err());
    }

    @Test
    void anExistingIndexIsMeasuredOnEveryRouteAndItsHomeIsUnchangedByteForByte(@TempDir Path temp) throws Exception {
        ExistingHome existing = ExistingHome.create(temp).indexed();
        Map<String, String> before = ExplorerRoutesTest.tree(existing.home());

        Run run = run(temp, UnaryOperator.identity(), existing.arguments());

        assertEquals(0, run.code(), run.err());
        assertEquals(before, ExplorerRoutesTest.tree(existing.home()));
        assertEquals(EXISTING_MEASURES, run.measures(existing.label()), run.out());
        assertEquals(EXISTING_MEASURES.size(), run.metricLines().size(), "a measure emitted twice: " + run.out());
        assertEquals(Integer.toString(existing.documents()), run.value(existing.label(), "dataset/documents"));
        assertEquals("384", run.value(existing.label(), "dataset/dimensions"));
        assertNoMarker(run.out(), existing);
    }

    @Test
    void anExistingIndexWithoutProjectionSaysItIsAbsentAndCountsNoPoint(@TempDir Path temp) throws Exception {
        ExistingHome existing = ExistingHome.create(temp).indexed();

        Run run = run(temp, UnaryOperator.identity(), existing.arguments());

        assertEquals("0", run.value(existing.label(), "dataset/projectionState"), run.out());
        assertEquals("0", run.value(existing.label(), "dataset/projectionPoints"), run.out());
        assertFalse(run.value(existing.label(), "explorer/projection-points.p50Micros").isEmpty(), run.out());
    }

    @Test
    void aPreparationNotAskedForIsRefusedWithItsOptionAndDoesNotChangeTheExitCode(@TempDir Path temp) throws Exception {
        ExistingHome existing = ExistingHome.create(temp).indexed();

        Run run = run(temp, UnaryOperator.identity(), existing.arguments());

        assertEquals(0, run.code(), run.err());
        assertEquals(List.of("REFUSED\tprojection\t" + existing.label() + "\tnot asked for: --prepare-existing=true "
                + "(-PrepareProjection of the launcher) replaces the projection of this home"), run.refused(), run.out());
        assertFalse(Files.exists(existing.home().resolve("semantic-projections")), "a projection was published");
    }

    @Test
    void aPreparationAskedForIsMeasuredAndPublishedThenServedAndLeftAloneByTheNextRun(@TempDir Path temp)
            throws Exception {
        ExistingHome existing = ExistingHome.create(temp).indexed();
        Map<String, String> before = ExplorerRoutesTest.tree(existing.home());

        Run prepared = run(temp, UnaryOperator.identity(), existing.arguments("--prepare-existing=true"));

        assertEquals(0, prepared.code(), prepared.err());
        assertEquals(List.of(), prepared.refused(), prepared.out());
        String documents = Integer.toString(existing.documents());
        assertEquals(documents, prepared.value(existing.label(), "projection/pointCount"), prepared.out());
        assertEquals("1", prepared.value(existing.label(), "dataset/projectionState"), prepared.out());
        assertEquals(documents, prepared.value(existing.label(), "dataset/projectionPoints"), prepared.out());
        Map<String, String> after = ExplorerRoutesTest.tree(existing.home());
        assertTrue(after.keySet().stream().anyMatch(name -> name.endsWith("projection-v1.bin")), after.toString());
        assertEquals(before, without("semantic-projections", after), "only the projection is written");
        assertNoMarker(prepared.out(), existing);

        Run next = run(temp, UnaryOperator.identity(), existing.arguments());

        assertEquals(0, next.code(), next.err());
        assertEquals("1", next.value(existing.label(), "dataset/projectionState"), next.out());
        assertEquals(documents, next.value(existing.label(), "dataset/projectionPoints"), next.out());
        assertEquals(after, ExplorerRoutesTest.tree(existing.home()));
    }

    @Test
    void anExistingIndexThatIsNotReadyIsRefusedForEverySectionWithItsState(@TempDir Path temp) throws Exception {
        ExistingHome missing = ExistingHome.create(temp.resolve("missing"));
        ExistingHome stale = ExistingHome.create(temp.resolve("stale")).indexed();
        stale.publish("snapshot-2");

        assertRefusedEverywhere(run(temp.resolve("missing"), UnaryOperator.identity(), missing.arguments()), missing,
                "existing-local", "the semantic index of the project is MISSING, not READY");
        assertRefusedEverywhere(run(temp.resolve("stale"), UnaryOperator.identity(), stale.arguments()), stale,
                "existing-local", "the semantic index of the project is STALE, not READY");
    }

    @Test
    void anUnknownProjectIsRefusedWithoutItsReference(@TempDir Path temp) throws Exception {
        ExistingHome existing = ExistingHome.create(temp).indexed();

        Run run = run(temp, UnaryOperator.identity(), "--existing-home=" + existing.home(),
                "--existing-project=other-" + MARKER);

        assertRefusedEverywhere(run, existing, "existing-local",
                "project not found in this MINOS home (the reference is not shown)");
    }

    @Test
    void aDirectoryThatIsNoMinosHomeIsRefusedAndLeftAsItIs(@TempDir Path temp) throws Exception {
        ExistingHome existing = ExistingHome.create(temp);
        Path empty = Files.createDirectories(temp.resolve("empty-" + MARKER));
        Path absent = temp.resolve("absent-" + MARKER);

        for (Path home : List.of(empty, absent)) {
            Run run = run(temp, UnaryOperator.identity(), "--existing-home=" + home, "--existing-project=" + MARKER);

            assertRefusedEverywhere(run, existing, "existing", "no readable MINOS home at the directory of --existing-home");
        }
        assertEquals(1, ExplorerRoutesTest.tree(empty).size(), "something was written in a directory that is no home");
        assertFalse(Files.exists(absent), "a home was created");
    }

    @Test
    void aRouteRefusedOnAnExistingIndexGivesTheAnswerOfTheSurfaceOnly(@TempDir Path temp) throws Exception {
        ExistingHome existing = ExistingHome.create(temp).indexed();

        // The registry entry is damaged after the other routes: the product then names what it could not read.
        Run run = run(temp, real -> (method, segments, parameters, body, failures) -> {
            if (ExplorerApi.Route.matching(segments) == ExplorerApi.Route.SEARCH) existing.damageRegistry();
            return real.answer(method, segments, parameters, body, failures);
        }, existing.arguments());

        assertEquals(1, run.code(), run.out());
        String refusal = run.refused().stream().filter(line -> line.contains("\tsearch: ")).findFirst().orElseThrow();
        assertTrue(refusal.matches("REFUSED\texplorer\t" + existing.label() + "\tsearch: http [0-9]{3} [A-Z_]+"), refusal);
        assertNoMarker(run.out(), existing);
    }

    @Test
    void contradictoryArgumentsOnAnExistingIndexAreAUsageErrorBeforeAnyMeasure(@TempDir Path temp) throws Exception {
        ExistingHome existing = ExistingHome.create(temp).indexed();
        String home = "--existing-home=" + existing.home();
        String project = "--existing-project=" + existing.projectId();
        Map<String, List<String>> refused = Map.of(
                "a synthetic dataset", List.of(home, project, "--dataset=local:300"),
                "a synthetic option", List.of(home, project, "--content-padding-chars=10"),
                "no project", List.of(home),
                "no home", List.of(project),
                "a preparation without an index", List.of("--dataset=local:300", "--prepare-existing=true"),
                "a preparation that is neither true nor false", List.of(home, project, "--prepare-existing=yes"),
                "a work directory inside the home", List.of(home, project, "--work=" + existing.home().resolve("run")),
                "neither an index nor a dataset", List.of());
        for (Map.Entry<String, List<String>> arguments : refused.entrySet()) {
            List<String> all = new ArrayList<>(List.of("--run-id=smoke"));
            if (arguments.getValue().stream().noneMatch(argument -> argument.startsWith("--work="))) {
                all.add("--work=" + temp.resolve("work"));
            }
            all.addAll(arguments.getValue());

            Run run = runExactly(UnaryOperator.identity(), all);

            assertEquals(2, run.code(), arguments.getKey() + ": " + run.out());
            assertEquals("", run.out(), arguments.getKey());
            assertTrue(run.err().startsWith("usage error: "), run.err());
        }
        assertFalse(Files.exists(existing.home().resolve("run")), "the home was written");
    }

    @Test
    void aLinkBetweenTheWorkDirectoryAndTheHomeIsFollowed(@TempDir Path temp) throws Exception {
        ExistingHome existing = ExistingHome.create(temp).indexed();
        Path link = linkDirectory(temp.resolve("link"), existing.home());
        Map<Path, Path> workByHome = Map.of(
                existing.home(), link.resolve("absent").resolve("run"),
                link, existing.home().resolve("run"));
        for (Map.Entry<Path, Path> paths : workByHome.entrySet()) {
            Run run = runExactly(UnaryOperator.identity(), List.of("--run-id=smoke", "--work=" + paths.getValue(),
                    "--existing-home=" + paths.getKey(), "--existing-project=" + existing.projectId()));

            assertEquals(2, run.code(), run.out());
            assertEquals("", run.out());
            assertTrue(run.err().startsWith("usage error: --work must stay outside the home to measure"), run.err());
        }
        assertFalse(Files.exists(existing.home().resolve("run")), "the home was written");
        assertFalse(Files.exists(existing.home().resolve("absent")), "the home was written");
    }

    /** A junction on Windows, which needs no privilege; a symbolic link elsewhere. */
    private static Path linkDirectory(Path link, Path target) throws Exception {
        if (!System.getProperty("os.name").startsWith("Windows")) return Files.createSymbolicLink(link, target);
        Path shell = Path.of(System.getenv("SystemRoot"), "System32", "cmd.exe");
        Process process = new ProcessBuilder(shell.toString(), "/c", "mklink", "/J", link.toString(), target.toString())
                .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
        assertEquals(0, process.waitFor(), "mklink /J");
        return link;
    }

    private static void assertRefusedEverywhere(Run run, ExistingHome existing, String label, String reason) {
        assertEquals(1, run.code(), run.out());
        assertEquals(List.of("dataset", "projection", "explorer", "heap").stream()
                .map(section -> "REFUSED\t" + section + "\t" + label + "\t" + reason).toList(), run.lines(), run.err());
        assertNoMarker(run.out(), existing);
    }

    /** No name, identifier, path or content of the home: each of them holds the marker, but for the identifier. */
    private static void assertNoMarker(String output, ExistingHome existing) {
        assertFalse(output.toLowerCase(Locale.ROOT).contains(MARKER), output);
        assertFalse(output.contains(existing.projectId()), output);
        for (String line : output.lines().toList()) {
            for (String field : line.split("\t", -1)) assertFalse(ABSOLUTE_PATH.matcher(field).find(), line);
        }
    }

    private static Map<String, String> without(String directory, Map<String, String> tree) {
        Map<String, String> others = new TreeMap<>(tree);
        others.keySet().removeIf(name -> name.startsWith(directory + "/"));
        return others;
    }

    /**
     * A home of the product with one project, whose name, root, files, symbols and contents all hold the marker. Its
     * index is built by the synchronization with the provider its configuration names, as an operator would.
     */
    private record ExistingHome(Path home, Path root, String projectId, int documents) {

        static ExistingHome create(Path temp) throws IOException {
            Path home = temp.resolve("home-" + MARKER);
            Path root = Files.createDirectories(temp.resolve("project-" + MARKER));
            Files.createDirectories(home.resolve("config"));
            Files.writeString(home.resolve("config/minos.properties"), "minos.semantic.provider=local-hash\n");
            for (String file : FILES) {
                Files.createDirectories(root.resolve(file).getParent());
                Files.writeString(root.resolve(file), "class " + MARKER + " {\n    // " + MARKER + "\n}\n");
            }
            ExistingHome created;
            try (MinosApplication application = MinosApplication.open(home)) {
                created = new ExistingHome(home, root, MinosApplicationTestAccess.projectRegistry(application)
                        .registerProject(root, "name " + MARKER).id().toString(), 0);
            }
            created.publish("snapshot-1");
            return created;
        }

        void publish(String snapshotId) throws IOException {
            try (MinosApplication application = MinosApplication.open(home)) {
                MinosApplicationTestAccess.snapshotStore(application).publish(UUID.fromString(projectId), snapshotId,
                        FILES.stream().map(this::symbol).toList(), List.of(), List.of());
            }
        }

        ExistingHome indexed() throws IOException {
            try (MinosApplication application = MinosApplication.open(home)) {
                application.semanticIndexService().synchronize(projectId);
                return new ExistingHome(home, root, projectId,
                        application.semanticVectorStore().metadata(projectId).orElseThrow().documentCount());
            }
        }

        /** Damages the entry of the project in the registry, behind the back of the running surface. */
        void damageRegistry() {
            try (Stream<Path> entries = Files.walk(home.resolve("registry"))) {
                for (Path entry : entries.filter(path -> path.getFileName().toString().contains(projectId)).toList()) {
                    if (Files.isRegularFile(entry)) Files.writeString(entry, "id=" + MARKER);
                }
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        }

        String label() {
            return "existing-local-n" + documents + "-d384-minos-local-hash";
        }

        String[] arguments(String... others) {
            List<String> all = new ArrayList<>(List.of("--existing-home=" + home, "--existing-project=name " + MARKER));
            all.addAll(Arrays.asList(others));
            return all.toArray(String[]::new);
        }

        private Symbol symbol(String file) {
            String name = MARKER + FILES.indexOf(file);
            return new Symbol(name, "fixture:" + name, SymbolIdentityQuality.CANONICAL, projectId, "module-" + MARKER,
                    file, null, SymbolKind.CLASS, name, "fixture." + name, "class " + name, "java",
                    new SymbolLocation(file, 1, 0, 3, 1, PositionEncoding.UTF16_CODE_UNITS), ResolutionStatus.RESOLVED,
                    new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER), false, false, Set.of());
        }
    }

    /** Answers the four routes that decode the whole local index as the surface answers a store failure. */
    private static ExplorerServer.Calls refuseTheDecodingRoutes(ExplorerServer.Calls real) {
        return (method, segments, parameters, body, failures) -> {
            ExplorerApi.Route route = ExplorerApi.Route.matching(segments);
            if (route == ExplorerApi.Route.DOCUMENTS || route == ExplorerApi.Route.DOCUMENT
                    || route == ExplorerApi.Route.NEIGHBORS || route == ExplorerApi.Route.SEARCH) {
                return ExplorerApi.Answer.error(500, ExplorerErrorCode.INTERNAL_ERROR, ExplorerApi.INTERNAL_ERROR);
            }
            return real.answer(method, segments, parameters, body, failures);
        };
    }

    private static Run run(Path temp, UnaryOperator<ExplorerServer.Calls> calls, String... source) {
        List<String> arguments = new ArrayList<>(List.of("--work=" + temp.resolve("work"),
                "--seed=7", "--warmup=0", "--iterations=1", "--deep-page=3", "--run-id=smoke"));
        if (Arrays.stream(source).anyMatch(argument -> argument.startsWith("--dataset="))) {
            arguments.add("--dimensions=32");
        }
        arguments.addAll(Arrays.asList(source));
        return runExactly(calls, arguments);
    }

    private static Run runExactly(UnaryOperator<ExplorerServer.Calls> calls, List<String> arguments) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ByteArrayOutputStream err = new ByteArrayOutputStream();
        int code;
        try (PrintStream outStream = new PrintStream(out, true, StandardCharsets.UTF_8);
             PrintStream errStream = new PrintStream(err, true, StandardCharsets.UTF_8)) {
            code = SemanticExplorerBenchmark.run(arguments, outStream, errStream, calls);
        }
        return new Run(code, out.toString(StandardCharsets.UTF_8), err.toString(StandardCharsets.UTF_8));
    }

    private record Run(int code, String out, String err) {
        List<String> lines() {
            return out.lines().toList();
        }

        List<String> metricLines() {
            return lines().stream().filter(line -> line.startsWith("METRIC\t")).toList();
        }

        List<String> refused() {
            return lines().stream().filter(line -> line.startsWith("REFUSED\t")).toList();
        }

        Set<String> measures(String dataset) {
            Set<String> names = new TreeSet<>();
            for (String line : metricLines()) {
                String[] fields = line.split("\t", -1);
                assertEquals(5, fields.length, line);
                if (fields[2].equals(dataset)) names.add(fields[1] + "/" + fields[3]);
            }
            return names;
        }

        String value(String dataset, String measure) {
            for (String line : metricLines()) {
                String[] fields = line.split("\t", -1);
                if (fields[2].equals(dataset) && (fields[1] + "/" + fields[3]).equals(measure)) return fields[4];
            }
            return "";
        }
    }
}
