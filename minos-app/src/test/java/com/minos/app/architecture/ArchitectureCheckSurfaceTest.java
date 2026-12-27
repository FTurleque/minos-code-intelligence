package com.minos.app.architecture;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.minos.cli.MinosLauncher;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The architecture rules on a real SCIP index, through the command line. */
class ArchitectureCheckSurfaceTest {

    private static final Path FIXTURE = Path.of("fixtures", "typescript", "typescript-modules");
    private static final Path SCIP = FIXTURE.resolve(Path.of(".minos-m0", "scip-typescript", "index.scip"));

    @TempDir
    Path temp;

    /** The rules name a module as the architecture view renders it, and the counts are those of its graph. */
    @Test
    void aRuleWrittenFromTheArchitectureViewFindsTheDependencyOfItsGraph() throws Exception {
        importTheFixture("--module", "fixture-module");
        JsonNode graph = new ObjectMapper().readTree(cli("architecture", "demo", "--format", "json").output());
        JsonNode edge = graph.at("/moduleDependencies/0");
        String from = relativePath(graph, edge.get("sourceModuleId").asText());
        String to = relativePath(graph, edge.get("targetModuleId").asText());

        Result broken = check("{\"version\":1,\"forbidden\":[{\"from\":\"" + from + "\",\"to\":\"" + to + "\"}]}");

        assertEquals(1, broken.exit(), broken.error());
        assertEquals("", broken.error());
        JsonNode report = new ObjectMapper().readTree(broken.output());
        assertEquals("VIOLATIONS", report.get("verdict").asText());
        assertEquals(edge.get("dependencyCount"), report.at("/violations/0/dependencyCount"));
        assertEquals(edge.get("sampleDependencyIds"), report.at("/violations/0/sampleDependencyIds"));
        assertEquals(graph.get("limitations"), report.get("limitations"));
        assertFalse(broken.output().contains(temp.getFileName().toString()), broken.output());
        assertEquals(0, cli("architecture", "demo").exit(), "the architecture view judges nothing");
    }

    @Test
    void aGraphThatKeepsTheRulesIsNotAProofOfConformity() throws Exception {
        importTheFixture("--module", "fixture-module");

        Result clean = check("{\"version\":1,\"forbidden\":[{\"from\":\"packages/api\",\"to\":\"packages/app\"}],"
                + "\"acyclic\":true}");

        assertEquals(0, clean.exit(), clean.error());
        JsonNode report = new ObjectMapper().readTree(clean.output());
        assertEquals("NO_VIOLATION_OBSERVED", report.get("verdict").asText());
        assertEquals(2, report.get("rulesChecked").asInt());
        assertTrue(report.get("limitations").toString().contains("OCCURRENCE_REFERENCES_NOT_PROJECTED"), clean.output());
    }

    /** An import without --module records the modules of the project: the rules give a verdict. */
    @Test
    void anIndexImportedWithoutAModuleOptionGivesAVerdict() throws Exception {
        importTheFixture();

        Result broken = check("{\"version\":1,\"forbidden\":[{\"from\":\"packages/app\",\"to\":\"packages/api\"}]}");

        assertEquals(1, broken.exit(), broken.error());
        assertEquals("", broken.error());
        assertEquals("VIOLATIONS", new ObjectMapper().readTree(broken.output()).get("verdict").asText());
    }

    /** The project is out of reach during the import: nothing is discovered, and its symbols record no module. */
    @Test
    void anIndexWhoseSymbolsRecordNoModuleGivesNoVerdict() throws Exception {
        Path project = Files.createDirectories(temp.resolve("project"));
        Files.writeString(project.resolve("package.json"), "{}");
        assertEquals(0, cli("project", "add", project.toString(), "--name", "demo").exit());
        Path away = Files.move(project, temp.resolve("away"));
        Result imported = importScip("--format", "json");
        Files.move(away, project);
        assertTrue(new ObjectMapper().readTree(imported.output()).get("diagnostic").asText()
                .contains("modules were not assigned"), imported.output());

        Result refused = check("{\"version\":1,\"acyclic\":true}");

        assertEquals(1, refused.exit());
        assertEquals("", refused.output());
        assertTrue(refused.error().startsWith("error: architecture-check failed: module filter is unavailable on this "
                + "snapshot: none of its symbols records a module"), refused.error());
    }

    @Test
    void withoutValidRulesTheStorageIsNotOpened() throws Exception {
        assertEquals(2, cli("architecture-check", "demo").exit());
        assertEquals(1, check("{\"version\":2}").exit());

        assertFalse(Files.exists(home()));
    }

    private void importTheFixture(String... options) throws Exception {
        assertEquals(0, cli("project", "add", FIXTURE.toString(), "--name", "demo").exit());
        importScip(options);
    }

    private Result importScip(String... options) throws Exception {
        String[] arguments = new String[8 + options.length];
        System.arraycopy(new String[]{"import-scip", "demo", "--file", SCIP.toString(), "--provider", "scip-typescript",
                "--provider-version", "0.4.0"}, 0, arguments, 0, 8);
        System.arraycopy(options, 0, arguments, 8, options.length);
        Result imported = cli(arguments);
        assertEquals(0, imported.exit(), imported.error());
        return imported;
    }

    private static String relativePath(JsonNode graph, String moduleId) {
        for (JsonNode module : graph.get("modules")) {
            if (moduleId.equals(module.get("id").asText())) {
                return module.get("relativePath").asText();
            }
        }
        throw new AssertionError("module of the edge not found: " + graph);
    }

    private Result check(String rules) throws Exception {
        Path file = Files.writeString(temp.resolve("rules.json"), rules);
        return cli("architecture-check", "demo", "--rules", file.toString(), "--format", "json");
    }

    private Path home() {
        return temp.resolve("home");
    }

    private Result cli(String... arguments) throws Exception {
        StringBuilder output = new StringBuilder();
        StringBuilder error = new StringBuilder();
        return new Result(MinosLauncher.run(home(), arguments, output, error), output.toString(), error.toString());
    }

    private record Result(int exit, String output, String error) {
    }
}
