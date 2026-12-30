package com.minos.app.architecture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minos.cli.MinosLauncher;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.PersonIdent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The hotspots of a real repository and a real SCIP index, through the command line. */
class HotspotsSurfaceTest {

    private static final Path FIXTURE = Path.of("fixtures", "typescript", "typescript-modules");
    private static final Path SCIP = FIXTURE.resolve(Path.of(".minos-m0", "scip-typescript", "index.scip"));
    private static final String AUTHOR = "Ada Hotspot";
    private static final String ADDRESS = "ada.hotspot@example.invalid";
    private static final String API = "packages/api";
    private static final String APP = "packages/app";

    @TempDir
    Path temp;

    private Path repository;
    private Git git;
    private Instant clock;

    @BeforeEach
    void openARepository() throws Exception {
        repository = Files.createDirectories(temp.resolve("repository"));
        git = Git.init().setDirectory(repository.toFile()).setInitialBranch("main").call();
        clock = Instant.now().minus(Duration.ofDays(60));
    }

    @AfterEach
    void closeTheRepository() {
        git.close();
    }

    @Test
    void theModuleThatChangedComesFirstAndTheSumIsThatOfTheGitActivity() throws Exception {
        indexed(repository);
        for (int index = 0; index < 3; index++) {
            commit(API + "/src/greeting-contract.ts");
        }
        commit("README.md");

        JsonNode report = hotspots();

        assertEquals(List.of(API, APP), modules(report));
        assertEquals(List.of(3, 0), touches(report));
        assertEquals(1, report.at("/modules/0/changedFileCount").asInt());
        assertTrue(report.at("/modules/1/lastChangedAt").isNull());
        assertEquals(1, report.at("/unassigned/commitTouches").asInt());
        assertEquals(gitTouches(), sum(report));
        for (JsonNode module : report.get("modules")) {
            for (String combined : List.of("score", "rank", "hotness")) {
                assertFalse(module.has(combined), combined);
            }
        }
        assertTrue(limitations(report).contains("ACTIVITY_IS_NOT_ARCHITECTURAL_OR_BUSINESS_IMPORTANCE"));
    }

    /** The counts of a line are those of the edges that the architecture view renders. */
    @Test
    void theCentralityIsThatOfTheArchitectureView() throws Exception {
        indexed(repository);
        JsonNode graph = json("architecture", "demo", "--format", "json");
        JsonNode edge = graph.at("/moduleDependencies/0");
        assertEquals(1, graph.get("moduleDependencies").size());

        JsonNode report = hotspots();

        assertEquals(edge.get("targetModuleName"), module(report, API).get("module"));
        assertEquals(edge.get("dependencyCount"), module(report, API).get("incomingDependencyCount"));
        assertEquals(List.of(1, 0), centrality(module(report, API)));
        assertEquals(edge.get("sourceModuleName"), module(report, APP).get("module"));
        assertEquals(0, module(report, APP).get("incomingDependencyCount").asInt());
        assertEquals(List.of(0, 1), centrality(module(report, APP)));
        graph.get("limitations").forEach(limitation ->
                assertTrue(limitations(report).contains(limitation.asText()), limitation.asText()));
    }

    /** Git names a file from the root of its work tree: here two directories above the project. */
    @Test
    void aProjectBelowTheRootOfItsRepositoryKeepsItsModules() throws Exception {
        indexed(repository.resolve("services/shop"));
        commit("services/shop/" + API + "/src/greeting-contract.ts");
        commit("services/shop/" + API + "/src/greeting-contract.ts");
        commit(APP + "/src/greeting-service.ts");
        commit("services/shop-admin/" + APP + "/x.ts");

        JsonNode report = hotspots();

        assertEquals(2, module(report, API).get("commitTouches").asInt());
        assertEquals(0, module(report, APP).get("commitTouches").asInt());
        assertEquals(2, report.at("/unassigned/commitTouches").asInt());
        assertEquals(gitTouches(), sum(report));
        assertTrue(limitations(report).contains("REPOSITORY_ABOVE_PROJECT_ROOT"));
    }

    @Test
    void aProjectOutsideAnyRepositoryIsRefusedWithoutItsPath() throws Exception {
        indexed(temp.resolve("plain"));

        Result refused = cli("hotspots", "demo");

        assertEquals(1, refused.exit());
        assertEquals("", refused.output());
        assertTrue(refused.error().startsWith("error: hotspots failed: projectRoot is not inside a Git repository"),
                refused.error());
        assertFalse(refused.error().contains(temp.getFileName().toString()), refused.error());
    }

    /** The centrality alone would look like a complete answer. */
    @Test
    void aSha256RepositoryIsRefusedWithoutTheCentralityAlone() throws Exception {
        indexed(repository);
        Files.writeString(repository.resolve(".git/config"), "[extensions]\n\tobjectformat = sha256\n",
                StandardOpenOption.APPEND);

        for (String format : List.of("text", "json")) {
            Result refused = cli("hotspots", "demo", "--format", format);

            assertEquals("error: hotspots failed: The Git repository uses the SHA-256 object format; only SHA-1 "
                    + "repositories are read", refused.error().strip());
            assertEquals(1, refused.exit());
            assertEquals("", refused.output());
        }
    }

    @Test
    void aTruncatedReportSaysSoAndKeepsItsOwnSum() throws Exception {
        indexed(repository);
        commit(API + "/src/greeting-contract.ts");
        commit(API + "/src/greeting-contract.ts");
        commit(APP + "/src/greeting-service.ts");

        JsonNode complete = hotspots();
        assertFalse(complete.get("historyTruncated").asBoolean() || complete.get("filesTruncated").asBoolean());
        assertEquals(3, sum(complete));

        JsonNode files = hotspots("--max-files", "1");
        assertTrue(files.get("filesTruncated").asBoolean());
        assertFalse(files.get("historyTruncated").asBoolean());
        assertEquals(List.of(2, 0), touches(files));
        assertEquals(gitTouches("--max-files", "1"), sum(files));

        JsonNode commits = hotspots("--max-commits", "2");
        assertTrue(commits.get("historyTruncated").asBoolean());
        assertFalse(commits.get("filesTruncated").asBoolean());
        assertEquals(gitTouches("--max-commits", "2"), sum(commits));
        assertEquals(2, sum(commits));
    }

    /** Git gives a rename to the new path and a deletion to the old one; a past change keeps the path of its commit. */
    @Test
    void aRenameAndADeletionCountWhereTheGitReportPutsThem() throws Exception {
        indexed(repository);
        String before = API + "/src/greeting-contract.ts";
        commit(before);
        Files.move(repository.resolve(before), repository.resolve(APP + "/src/greeting-contract.ts"));
        record();
        Files.delete(repository.resolve(APP + "/src/default-greeting-port.ts"));
        record();

        JsonNode report = hotspots();

        assertEquals(1, module(report, API).get("commitTouches").asInt());
        assertEquals(2, module(report, APP).get("commitTouches").asInt());
        assertEquals(gitTouches(), sum(report));
    }

    @Test
    void theAuthorIsNamedInNoFormat() throws Exception {
        indexed(repository);
        commit(API + "/src/greeting-contract.ts");
        assertTrue(cli("git-activity", "demo", "--include-author-emails", "--format", "json").output().contains(ADDRESS));

        for (String format : List.of("text", "json")) {
            Result result = cli("hotspots", "demo", "--format", format);
            assertEquals(0, result.exit(), result.error());
            for (String hidden : List.of(AUTHOR, "Hotspot", ADDRESS, "example.invalid", temp.getFileName().toString())) {
                assertFalse((result.output() + result.error()).contains(hidden), result.output());
            }
        }
    }

    /** The project is out of reach during the import: nothing is discovered, and its symbols record no module. */
    @Test
    void anIndexWhoseSymbolsRecordNoModuleGivesNoModule() throws Exception {
        Path project = repository.resolve("shop");
        register(project);
        Path away = Files.move(project, temp.resolve("away"));
        importScip();
        Files.move(away, project);
        commit("shop/" + API + "/src/greeting-contract.ts");
        commit("shop/" + APP + "/src/greeting-service.ts");

        JsonNode report = hotspots();

        assertEquals(List.of(), modules(report));
        assertEquals(2, report.at("/unassigned/commitTouches").asInt());
        assertTrue(limitations(report).contains("NO_MODULE_IN_SNAPSHOT"));
    }

    /** Modules without a root one: the import finds the two packages of the fixture, and no other module. */
    private void indexed(Path project) throws Exception {
        register(project);
        importScip();
    }

    private void register(Path project) throws Exception {
        Path packages = FIXTURE.resolve("packages");
        List<Path> files;
        try (Stream<Path> tree = Files.walk(packages)) {
            files = tree.filter(Files::isRegularFile).toList();
        }
        for (Path file : files) {
            Path copy = project.resolve("packages").resolve(packages.relativize(file).toString());
            Files.createDirectories(copy.getParent());
            Files.copy(file, copy);
        }
        record();
        clock = Instant.now().minus(Duration.ofHours(1));
        assertEquals(0, cli("project", "add", project.toString(), "--name", "demo").exit());
    }

    private void importScip() throws Exception {
        Result imported = cli("import-scip", "demo", "--file", SCIP.toString(),
                "--provider", "scip-typescript", "--provider-version", "0.4.0");
        assertEquals(0, imported.exit(), imported.error());
    }

    private void commit(String path) throws Exception {
        Path file = repository.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, (Files.exists(file) ? Files.readString(file) : "") + "// changed\n");
        record();
    }

    /** Commits the whole work tree, each time one second later: the clock of the test decides the window. */
    private void record() throws Exception {
        clock = clock.plusSeconds(1);
        PersonIdent author = new PersonIdent(AUTHOR, ADDRESS, clock, ZoneOffset.UTC);
        git.add().addFilepattern(".").call();
        git.add().setUpdate(true).addFilepattern(".").call();
        git.commit().setMessage("change").setAuthor(author).setCommitter(author).setSign(false).call();
    }

    private JsonNode hotspots(String... options) throws Exception {
        return json(with(List.of("hotspots", "demo", "--format", "json"), options));
    }

    private int gitTouches(String... options) throws Exception {
        int touches = 0;
        for (JsonNode file : json(with(List.of("git-activity", "demo", "--format", "json"), options)).get("files")) {
            touches += file.get("commitCount").asInt();
        }
        return touches;
    }

    private static String[] with(List<String> command, String... options) {
        return Stream.concat(command.stream(), Stream.of(options)).toArray(String[]::new);
    }

    private JsonNode json(String... arguments) throws Exception {
        Result result = cli(arguments);
        assertEquals(0, result.exit(), result.error());
        return new ObjectMapper().readTree(result.output());
    }

    private static JsonNode module(JsonNode report, String path) {
        for (JsonNode module : report.get("modules")) {
            if (path.equals(module.get("relativePath").asText())) return module;
        }
        throw new AssertionError(path + " in " + report);
    }

    private static List<String> modules(JsonNode report) {
        return report.get("modules").findValuesAsText("relativePath");
    }

    private static List<Integer> touches(JsonNode report) {
        return report.get("modules").findValues("commitTouches").stream().map(JsonNode::asInt).toList();
    }

    private static List<Integer> centrality(JsonNode module) {
        return List.of(module.get("incomingModuleCount").asInt(), module.get("outgoingModuleCount").asInt());
    }

    private static int sum(JsonNode report) {
        return report.at("/unassigned/commitTouches").asInt()
                + touches(report).stream().mapToInt(Integer::intValue).sum();
    }

    private static List<String> limitations(JsonNode report) {
        List<String> limitations = new ArrayList<>();
        report.get("limitations").forEach(limitation -> limitations.add(limitation.asText()));
        return limitations;
    }

    private Result cli(String... arguments) throws IOException {
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        return new Result(MinosLauncher.run(temp.resolve("home"), arguments, output, error), output.toString(),
                error.toString());
    }

    private record Result(int exit, String output, String error) {
    }
}
