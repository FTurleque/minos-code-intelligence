package com.minos.packaging;

import com.minos.cli.McpToolSelection;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/**
 * Every image that starts the MCP server declares the tool choices it accepts: {@code minos mcp --tools core} refuses a
 * container without this label. The rule is a pure function of the text, run on the files and on mutated copies.
 */
class DockerMcpToolChoiceLabelContractTest {

    private static final String LABEL = "io.minos.mcp.tools";
    private static final String RELEASE = "docker/Dockerfile.mcp.release";
    private static final String STANDALONE = "docker/Dockerfile.mcp";
    private static final String CHOICES = Arrays.stream(McpToolSelection.values()).map(McpToolSelection::value)
            .collect(Collectors.joining(","));
    private static final Pattern DECLARATION = Pattern.compile("(?<![\\w.])" + Pattern.quote(LABEL) + "=\"([^\"]*)\"");

    @Test
    void everyImageThatStartsTheServerDeclaresTheAcceptedChoices() throws Exception {
        assertEquals("all,core", CHOICES);
        assertEquals(List.of(), violations(text(RELEASE), "query", "admin"));
        assertEquals(List.of(), violations(text(STANDALONE), ""));
    }

    @Test
    void aStageThatLosesItsLabelIsRefusedByName() throws Exception {
        String release = text(RELEASE);
        for (String stage : List.of("query", "admin")) {
            assertEquals(List.of(stage + ": declares [] instead of " + CHOICES),
                    violations(inStage(release, stage, LABEL, "io.minos.other"), "query", "admin"));
            assertEquals(List.of(stage + ": declares [all] instead of " + CHOICES),
                    violations(inStage(release, stage, "=\"" + CHOICES + "\"", "=\"all\""), "query", "admin"));
        }
        assertEquals(List.of(": declares [] instead of " + CHOICES),
                violations(text(STANDALONE).replace(LABEL, "io.minos.other"), ""));
    }

    @Test
    void aCommentIsNotALabel() throws Exception {
        String commented = text(STANDALONE).replaceAll("(?m)^(?=.*" + Pattern.quote(LABEL) + "=)", "# ");

        assertEquals(List.of(": declares [] instead of " + CHOICES), violations(commented, ""));
    }

    /** The named stages (the empty name is the last, unnamed one) that do not declare exactly the accepted choices. */
    private static List<String> violations(String dockerfile, String... names) {
        List<String> violations = new ArrayList<>();
        for (String name : names) {
            String text = M29DockerQueryImageContractTest.stages(dockerfile).stream()
                    .filter(stage -> stage.name().equals(name)).reduce((first, last) -> last).orElseThrow().text();
            List<String> values = new ArrayList<>();
            Matcher matcher = DECLARATION.matcher(text.lines().filter(line -> !line.stripLeading().startsWith("#"))
                    .collect(Collectors.joining("\n")));
            while (matcher.find()) values.add(matcher.group(1));
            if (!values.equals(List.of(CHOICES))) {
                violations.add(name + ": declares " + values + " instead of " + CHOICES);
            }
        }
        return violations;
    }

    private static String inStage(String dockerfile, String stage, String target, String replacement) {
        String text = M29DockerQueryImageContractTest.stages(dockerfile).stream()
                .filter(candidate -> candidate.name().equals(stage)).findFirst().orElseThrow().text();
        String mutated = text.replace(target, replacement);
        assertNotEquals(text, mutated, stage + " has nothing to mutate");
        return dockerfile.replace(text, mutated);
    }

    private static String text(String relative) throws IOException {
        for (Path base = Path.of("").toAbsolutePath(); base != null; base = base.getParent()) {
            if (Files.isRegularFile(base.resolve(relative))) {
                return Files.readString(base.resolve(relative)).replace("\r\n", "\n");
            }
        }
        throw new IOException("not found: " + relative);
    }
}
