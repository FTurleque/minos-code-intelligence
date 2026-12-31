package com.minos.app.architecture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.application.diagnostics.InternalFailureReporter;
import com.minos.cli.MinosLauncher;
import com.minos.cli.support.CliCommandSupport;
import com.minos.io.InternalFailureJournal;
import org.eclipse.jgit.api.Git;
import org.eclipse.jgit.lib.PersonIdent;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;
import org.scip_code.scip.Document;
import org.scip_code.scip.Index;
import org.scip_code.scip.Relationship;
import org.scip_code.scip.SymbolInformation;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/** The health report of a real repository and a real SCIP index, through the command line. */
class HealthSurfaceTest {

    private static final Path FIXTURE = Path.of("fixtures", "typescript", "typescript-modules");
    private static final Path SCIP = FIXTURE.resolve(Path.of(".minos-m0", "scip-typescript", "index.scip"));
    private static final String AUTHOR = "Ada Health";
    private static final String ADDRESS = "ada.health@example.invalid";
    private static final String API = "packages/api";
    private static final String APP = "packages/app";
    private static final String CONTRACT = API + "/src/greeting-contract.ts";
    private static final String SERVICE = APP + "/src/greeting-service.ts";

    @TempDir
    Path temp;

    @Test
    void aCycleAndTheActivityOfItsModulesAreOnOnePageAndTheCommandSucceeds() throws Exception {
        Path project = repository();
        importScip(cyclic());
        commit(project, CONTRACT, SERVICE);
        commit(project, CONTRACT);

        JsonNode report = health();

        assertEquals(List.of(API, APP), texts(report.at("/architecture/cycles/0/modules")));
        assertEquals(1, report.at("/architecture/cycles").size());
        assertEquals(0, report.at("/architecture/forbiddenRulesChecked").asInt());
        assertEquals(List.of(API, APP), report.at("/activity/modules").findValuesAsText("relativePath"));
        assertEquals(List.of("NOT_REQUESTED"), report.get("freshness").findValuesAsText("reason"));
        List<String> keys = keys(report);
        for (String judgement : List.of("score", "rank", "grade", "hotness", "verdict")) {
            assertFalse(keys.contains(judgement), judgement);
        }
    }

    /** The same facts as the two commands that each show one of them. */
    @Test
    void theSectionsRepeatTheFactsOfTheirCommands() throws Exception {
        Path project = repository();
        importScip(Files.readAllBytes(SCIP));
        commit(project, CONTRACT);
        String rules = rules("{\"version\":1,\"forbidden\":[{\"from\":\"" + APP + "\",\"to\":\"" + API + "\"}]}");

        JsonNode report = health("--rules", rules);
        Result check = cli("architecture-check", "demo", "--rules", rules, "--format", "json");
        JsonNode hotspots = json("hotspots", "demo", "--format", "json");

        assertEquals(1, check.exit());
        JsonNode violation = new ObjectMapper().readTree(check.output()).at("/violations/0");
        for (String fact : List.of("modules", "dependencyCount", "sampleDependencyIds")) {
            assertEquals(violation.get(fact), report.at("/architecture/forbiddenDependencies/0").get(fact), fact);
        }
        assertEquals(1, report.at("/architecture/forbiddenRulesChecked").asInt());
        assertEquals(0, report.at("/architecture/cycles").size());
        assertEquals(hotspots.at("/modules/0"), report.at("/activity/modules/0"));
        assertEquals(1, report.at("/activity/modules").size());
        assertEquals(hotspots.get("modules").size(), report.at("/activity/moduleCount").asInt());
        assertEquals(hotspots.get("unassigned"), report.at("/activity/unassigned"));
        assertEquals(hotspots.get("limitations"), report.at("/activity/limitations"));
        assertEquals(hotspots.get("snapshotId"), report.get("snapshotId"));
        assertTrue(texts(report.at("/architecture/limitations")).contains("OCCURRENCE_REFERENCES_NOT_PROJECTED"));
    }

    @Test
    void invalidRulesRenderNoSectionAndDoNotOpenTheStorage() throws Exception {
        Result refused = cli("health", "demo", "--rules", rules("{\"version\":1,\"forbiden\":[]}"));

        assertEquals(new Result(1, "", "error: health failed: unknown key: \"forbiden\"\n"), refused);
        assertFalse(Files.exists(temp.resolve("home")));
    }

    @Test
    void outsideGitTheArchitectureRemains() throws Exception {
        registered(temp.resolve("plain"));
        importScip(cyclic());

        JsonNode report = health();

        assertEquals("NOT_A_GIT_REPOSITORY", report.at("/activity/reason").asText());
        assertEquals(1, report.at("/architecture/cycles").size());
    }

    @Test
    void aSha256RepositoryIsRefusedAndTheArchitectureRemains() throws Exception {
        Path project = repository();
        importScip(cyclic());
        Files.writeString(project.resolve(".git/config"), "[extensions]\n\tobjectformat = sha256\n",
                StandardOpenOption.APPEND);

        JsonNode report = health();

        assertEquals("GIT_ACTIVITY_REFUSED", report.at("/activity/reason").asText());
        assertEquals(1, report.at("/architecture/cycles").size());
    }

    @Test
    void aDamagedRepositoryIsRefusedAndNotTakenForAProjectOutsideGit() throws Exception {
        Path project = repository();
        importScip(cyclic());
        Files.writeString(project.resolve(".git/HEAD"), "");

        JsonNode report = health();

        assertEquals("GIT_ACTIVITY_REFUSED", report.at("/activity/reason").asText());
        assertEquals(1, report.at("/architecture/cycles").size());
    }

    /** A refused repository is an expected answer of a command that succeeds, not an internal failure to trace. */
    @Test
    void aRefusedRepositoryIsNeitherTracedNorReferencedWithTheJournalOn() throws Exception {
        Path project = repository();
        importScip(cyclic());
        Files.writeString(project.resolve(".git/config"), "[extensions]\n\tobjectformat = sha256\n",
                StandardOpenOption.APPEND);
        Path home = temp.resolve("home");
        CliCommandSupport.useInternalFailureReporter(new InternalFailureReporter("cli", home,
                Map.of(InternalFailureJournal.ENVIRONMENT_VARIABLE, InternalFailureJournal.ENABLED), new Properties()));
        try {
            Result refused = cli("health", "demo");

            assertEquals(0, refused.exit());
            assertEquals("", refused.error());
            assertTrue(refused.output().contains("activity: unavailable (GIT_ACTIVITY_REFUSED)"), refused.output());
            assertFalse(Files.exists(home.resolve("logs")));
        } finally {
            CliCommandSupport.clearInternalFailureReporter();
        }
    }

    /** The project is out of reach during the import: nothing is discovered, and its symbols record no module. */
    @Test
    void anIndexWithoutModuleKeepsTheActivityOutsideEveryModule() throws Exception {
        Path project = registered(temp.resolve("shop"));
        Path away = Files.move(project, temp.resolve("away"));
        importScip(Files.readAllBytes(SCIP));
        Files.move(away, project);
        initialized(project);
        commit(project, CONTRACT);

        JsonNode report = health();

        assertEquals("NO_MODULE_IN_SNAPSHOT", report.at("/architecture/reason").asText());
        assertEquals(0, report.at("/activity/modules").size());
        assertTrue(report.at("/activity/unassigned/commitTouches").asInt() > 0);
    }

    @Test
    void aProjectThatWasNeverIndexedFailsWithoutAnyOutput() throws Exception {
        repository();

        for (String project : List.of("demo", "unknown")) {
            Result refused = cli("health", project);
            assertEquals(1, refused.exit());
            assertEquals("", refused.output());
            assertTrue(refused.error().startsWith("error: health failed: "), refused.error());
        }
    }

    @Test
    void theFreshnessCountsTheFilesChangedSinceTheIndexOfTheReport() throws Exception {
        Path project = repository();
        importScip(Files.readAllBytes(SCIP));
        JsonNode withoutReference = health("--freshness");
        assertEquals("NO_FINGERPRINT_BASELINE", withoutReference.at("/freshness/reason").asText());

        keepFingerprint(project, withoutReference);
        assertFalse(health("--freshness").at("/freshness/stale").asBoolean(true));
        append(project.resolve(CONTRACT));

        JsonNode report = health("--freshness");

        assertEquals(report.get("snapshotId"), report.at("/freshness/snapshotId"));
        assertTrue(report.at("/freshness/stale").asBoolean());
        assertEquals(List.of(0, 1, 0), Stream.of("addedCount", "modifiedCount", "removedCount")
                .map(count -> report.get("freshness").get(count).asInt()).toList());
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void aFileLockedByAnotherProgramOnlyRemovesTheFreshness() throws Exception {
        Path project = indexedWithItsFingerprint();
        try (FileChannel channel = FileChannel.open(project.resolve(CONTRACT), StandardOpenOption.WRITE);
             FileLock lock = channel.lock()) {
            assertTrue(lock.isValid());
            assertOnlyTheFreshnessIsMissing();
        }
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void aFileWithoutReadPermissionOnlyRemovesTheFreshness() throws Exception {
        assumeFalse("root".equals(System.getProperty("user.name")), "root reads every file");
        Path file = indexedWithItsFingerprint().resolve(CONTRACT);
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("---------"));
        try {
            assertOnlyTheFreshnessIsMissing();
        } finally {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        }
    }

    private Path indexedWithItsFingerprint() throws Exception {
        Path project = repository();
        importScip(cyclic());
        keepFingerprint(project, health());
        return project;
    }

    private void assertOnlyTheFreshnessIsMissing() throws Exception {
        Result result = cli("health", "demo", "--freshness", "--format", "json");

        assertEquals(0, result.exit(), result.error());
        assertEquals("", result.error());
        JsonNode report = new ObjectMapper().readTree(result.output());
        assertEquals("PROJECT_TREE_UNREADABLE", report.at("/freshness/reason").asText());
        assertEquals(1, report.at("/architecture/cycles").size());
        assertTrue(report.at("/activity/available").asBoolean());
        assertFalse(result.output().contains("greeting-contract"), result.output());
    }

    @Test
    void neitherAPathNorAnAuthorIsShownAndThePageIsShort() throws Exception {
        Path project = repository();
        importScip(cyclic());
        commit(project, CONTRACT);

        for (String format : List.of("text", "json")) {
            Result result = cli("health", "demo", "--freshness", "--format", format);
            assertEquals(0, result.exit(), result.error());
            assertEquals("", result.error());
            for (String hidden : List.of(AUTHOR, "Health", ADDRESS, "example.invalid", temp.getFileName().toString())) {
                assertFalse(result.output().contains(hidden), result.output());
            }
            assertTrue(result.output().lines().count() <= 50, result.output());
        }
    }

    private Path repository() throws Exception {
        Path project = registered(temp.resolve("repository"));
        initialized(project);
        return project;
    }

    /** The two packages of the fixture, without a root module. */
    private Path registered(Path project) throws Exception {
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
        assertEquals(0, cli("project", "add", project.toString(), "--name", "demo").exit());
        return project;
    }

    /** Its first commit is older than the default window. */
    private static void initialized(Path project) throws Exception {
        try (Git git = Git.init().setDirectory(project.toFile()).setInitialBranch("main").call()) {
            record(git, Instant.now().minus(Duration.ofDays(60)));
        }
    }

    private static void commit(Path project, String... files) throws Exception {
        for (String file : files) append(project.resolve(file));
        try (Git git = Git.open(project.toFile())) {
            record(git, Instant.now().minus(Duration.ofHours(1)));
        }
    }

    private static void record(Git git, Instant date) throws Exception {
        PersonIdent author = new PersonIdent(AUTHOR, ADDRESS, date, ZoneOffset.UTC);
        git.add().addFilepattern(".").call();
        git.commit().setMessage("change").setAuthor(author).setCommitter(author).setSign(false).call();
    }

    private static void append(Path file) throws IOException {
        Files.writeString(file, "// changed\n", StandardOpenOption.APPEND);
    }

    /** The versioned artifact, where the contract of the api also depends on its implementation in the app. */
    private static byte[] cyclic() throws IOException {
        Index.Builder index = Index.parseFrom(Files.readAllBytes(SCIP)).toBuilder();
        String implementation = index.getDocumentsList().stream().flatMap(document -> document.getSymbolsList().stream())
                .map(SymbolInformation::getSymbol).filter(symbol -> symbol.endsWith("DefaultGreetingPort#"))
                .findFirst().orElseThrow();
        for (Document.Builder document : index.getDocumentsBuilderList()) {
            for (SymbolInformation.Builder symbol : document.getSymbolsBuilderList()) {
                if (symbol.getSymbol().endsWith("/GreetingPort#")) {
                    symbol.addRelationships(
                            Relationship.newBuilder().setSymbol(implementation).setIsImplementation(true));
                }
            }
        }
        return index.build().toByteArray();
    }

    private void importScip(byte[] artifact) throws Exception {
        Result imported = cli("import-scip", "demo", "--file", Files.write(temp.resolve("index.scip"), artifact).toString(),
                "--provider", "scip-typescript", "--provider-version", "0.4.0");
        assertEquals(0, imported.exit(), imported.error());
    }

    /** What an indexing keeps and an import does not: the reference that the freshness is measured against. */
    private void keepFingerprint(Path project, JsonNode report) throws IOException {
        UUID projectId = UUID.fromString(report.get("projectId").asText());
        String snapshotId = report.get("snapshotId").asText();
        try (MinosApplication application = MinosApplication.open(temp.resolve("home"))) {
            MinosApplicationTestAccess.fingerprintStore(application).publish(projectId, snapshotId,
                    MinosApplicationTestAccess.fingerprintService(application).capture(project));
            MinosApplicationTestAccess.fingerprintStore(application).promote(projectId, snapshotId);
        }
    }

    private String rules(String content) throws IOException {
        return Files.writeString(temp.resolve("rules.json"), content).toString();
    }

    private JsonNode health(String... options) throws Exception {
        return json(Stream.concat(Stream.of("health", "demo", "--format", "json"), Stream.of(options))
                .toArray(String[]::new));
    }

    private JsonNode json(String... arguments) throws Exception {
        Result result = cli(arguments);
        assertEquals(0, result.exit(), result.error());
        return new ObjectMapper().readTree(result.output());
    }

    private static List<String> texts(JsonNode array) {
        List<String> texts = new ArrayList<>();
        array.forEach(element -> texts.add(element.asText()));
        return texts;
    }

    /** Every key of the document, at any depth. */
    private static List<String> keys(JsonNode node) {
        List<String> keys = new ArrayList<>();
        for (Iterator<String> names = node.fieldNames(); names.hasNext(); ) keys.add(names.next());
        node.forEach(child -> keys.addAll(keys(child)));
        return keys;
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
