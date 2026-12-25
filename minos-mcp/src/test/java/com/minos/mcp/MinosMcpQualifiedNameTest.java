package com.minos.mcp;

import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.domain.CodeEntityRef;
import com.minos.domain.CodeEntityType;
import com.minos.domain.InformationNature;
import com.minos.domain.OccurrenceRole;
import com.minos.domain.Origin;
import com.minos.domain.OriginType;
import com.minos.domain.PositionEncoding;
import com.minos.domain.Relationship;
import com.minos.domain.RelationshipKind;
import com.minos.domain.ResolutionStatus;
import com.minos.domain.ResolvedSymbolReference;
import com.minos.domain.Symbol;
import com.minos.domain.SymbolIdentityQuality;
import com.minos.domain.SymbolKind;
import com.minos.domain.SymbolLocation;
import com.minos.domain.SymbolOccurrence;
import com.minos.registry.RegisteredProject;
import io.modelcontextprotocol.server.McpServerFeatures.SyncToolSpecification;
import io.modelcontextprotocol.spec.McpSchema.CallToolResult;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A tool that designates a symbol takes its id or its exact qualified name. The real backend answers over a real
 * snapshot, behind a proxy that records the operations it runs: a refused call must run none.
 */
class MinosMcpQualifiedNameTest {

    private static final Origin ORIGIN = new Origin("fixture", "TEST", "1", "run-1", OriginType.OTHER);
    private static final String EXACTLY_ONE = "error: pass exactly one of symbolId and qualifiedName";
    private static final String NO_SYMBOL = "error: no symbol has this qualified name; use minos_find_symbols";
    private static final String SERVICE = "com.example.GreetingService";
    private static final String OVERLOADED = "com.example.GreetingService.greet";
    private static final String EXTERNAL_ONLY = "org.library.Logger";
    private static final String LOCAL_AND_EXTERNAL = "com.example.Shared";

    @TempDir
    static Path home;

    private static MinosApplication application;
    private final List<String> operations = new ArrayList<>();
    private MinosMcpTools tools;

    @BeforeAll
    static void openAnIndexedProject() throws Exception {
        application = MinosApplication.open(home.resolve("app"));
        RegisteredProject project = MinosApplicationTestAccess.projectRegistry(application).registerProject(
                Files.createDirectories(home.resolve("project")), "demo");
        MinosApplicationTestAccess.snapshotStore(application).publish(project.id(), "snapshot-1",
                List.of(symbol(project, "service", SERVICE, false), symbol(project, "caller", "com.example.Caller", false),
                        symbol(project, "greet-1", OVERLOADED, false), symbol(project, "greet-2", OVERLOADED, false),
                        symbol(project, "logger", EXTERNAL_ONLY, true),
                        symbol(project, "shared", LOCAL_AND_EXTERNAL, false),
                        symbol(project, "shared-external", LOCAL_AND_EXTERNAL, true)),
                List.of(usage(project, "service"), usage(project, "shared")),
                List.of(new Relationship("relationship-1", project.id().toString(), ref("caller"), ref("service"), null,
                        RelationshipKind.CALLS, null, ResolutionStatus.RESOLVED, InformationNature.FACTUAL, null,
                        ORIGIN, List.of())));
    }

    @BeforeEach
    void recordTheOperations() {
        tools = new MinosMcpTools(recording(new MinosApplicationMcpBackend(application)));
    }

    @AfterAll
    static void closeTheApplication() throws Exception {
        application.close();
    }

    @Test
    void aUniqueQualifiedNameGivesTheAnswerOfTheIdentifier() {
        String byName = served("minos_find_usages", "qualifiedName", SERVICE);

        assertEquals(served("minos_find_usages", "symbolId", "service"), byName);
        assertTrue(byName.startsWith("{\"count\":1,"), byName);
    }

    @Test
    void everyToolThatPublishesASymbolIdAnswersTheSameByQualifiedName() {
        for (String tool : symbolTools()) {
            assertEquals(served(tool, "symbolId", "service"), served(tool, "qualifiedName", SERVICE), tool);
        }
    }

    @Test
    void everyToolThatPublishesASymbolIdPublishesTheQualifiedNameAndRequiresNeither() {
        List<String> symbolTools = symbolTools();

        assertFalse(symbolTools.isEmpty());
        for (SyncToolSpecification specification : tools.specifications()) {
            String name = specification.tool().name();
            if (!symbolTools.contains(name)) continue;
            Map<?, ?> properties = (Map<?, ?>) specification.tool().inputSchema().get("properties");
            assertTrue(properties.containsKey("qualifiedName"), name);
            assertEquals(List.of("project"), specification.tool().inputSchema().get("required"), name);
            for (String property : List.of("symbolId", "qualifiedName")) {
                String description = String.valueOf(((Map<?, ?>) properties.get(property)).get("description"));
                assertTrue(description.contains("exactly one of symbolId and qualifiedName"), name + ": " + description);
            }
            assertTrue(specification.tool().description().contains("qualifiedName"), name);
        }
    }

    @Test
    void bothArgumentsAreRefusedWithoutRunningTheTool() {
        for (String tool : symbolTools()) {
            assertEquals(EXACTLY_ONE,
                    refused(tool, Map.of("project", "demo", "symbolId", "service", "qualifiedName", SERVICE)), tool);
        }
        assertEquals(List.of(), operations);
    }

    @Test
    void noneOfTheTwoArgumentsIsRefusedWithoutRunningTheTool() {
        for (String tool : symbolTools()) {
            assertEquals(EXACTLY_ONE, refused(tool, Map.of("project", "demo")), tool);
        }
        assertEquals(List.of(), operations);
    }

    @Test
    void aNullArgumentIsAnAbsentArgument() {
        Map<String, Object> arguments = new HashMap<>(Map.of("project", "demo", "qualifiedName", SERVICE));
        arguments.put("symbolId", null);

        CallToolResult result = McpToolCalls.call(tools, "minos_find_usages", arguments);

        assertFalse(McpToolCalls.isError(result), McpToolCalls.text(result));
    }

    @Test
    void anUnknownNameIsRefusedWithoutItsValue() {
        String text = refused("minos_impact", Map.of("project", "demo", "qualifiedName", "com.example.Missing"));

        assertEquals(NO_SYMBOL, text);
        assertFalse(text.contains("com.example.Missing"), text);
        assertEquals(List.of(), operations);
    }

    @Test
    void anOverloadedNameIsRefusedWithTheNumberOfSymbols() {
        String text = refused("minos_find_callers", Map.of("project", "demo", "qualifiedName", OVERLOADED));

        assertEquals("error: 2 symbols have this qualified name; use minos_find_symbols and pass a symbolId", text);
        assertEquals(List.of(), operations);
    }

    @Test
    void aNameCarriedByAnExternalSymbolOnlyIsRefusedAsUnknown() {
        assertEquals(NO_SYMBOL,
                refused("minos_find_usages", Map.of("project", "demo", "qualifiedName", EXTERNAL_ONLY)));
        assertEquals(List.of(), operations);
    }

    @Test
    void aNameSharedWithAnExternalSymbolDesignatesTheLocalOne() {
        String byName = served("minos_find_usages", "qualifiedName", LOCAL_AND_EXTERNAL);

        assertEquals(served("minos_find_usages", "symbolId", "shared"), byName);
        assertTrue(byName.startsWith("{\"count\":1,"), byName);
    }

    /** The identifier keeps its errors, and the other arguments are checked before the name is looked up. */
    @Test
    void theOtherArgumentErrorsKeepTheirText() {
        assertEquals("error: missing required MCP argument: symbolId",
                refused("minos_impact", Map.of("project", "demo", "symbolId", " ")));
        assertEquals("error: MCP argument qualifiedName must be a non-blank string",
                refused("minos_impact", Map.of("project", "demo", "qualifiedName", 12)));
        assertEquals("error: MCP argument limit must be between 1 and 1000",
                refused("minos_find_usages", Map.of("project", "demo", "qualifiedName", "com.example.Missing", "limit", 0)));
        assertEquals(List.of(), operations);
    }

    private List<String> symbolTools() {
        return tools.specifications().stream()
                .filter(spec -> ((Map<?, ?>) spec.tool().inputSchema().get("properties")).containsKey("symbolId"))
                .map(spec -> spec.tool().name()).toList();
    }

    private String served(String tool, String argument, String value) {
        CallToolResult result = McpToolCalls.call(tools, tool, Map.of("project", "demo", argument, value));
        assertFalse(McpToolCalls.isError(result), tool + ": " + McpToolCalls.text(result));
        return McpToolCalls.text(result);
    }

    private String refused(String tool, Map<String, Object> arguments) {
        CallToolResult result = McpToolCalls.call(tools, tool, arguments);
        assertTrue(McpToolCalls.isError(result), tool + ": " + McpToolCalls.text(result));
        return McpToolCalls.text(result);
    }

    /** Records every operation but the lookup of a qualified name, which precedes the operation. */
    private MinosMcpBackend recording(MinosMcpBackend backend) {
        return (MinosMcpBackend) Proxy.newProxyInstance(MinosMcpBackend.class.getClassLoader(),
                new Class<?>[]{MinosMcpBackend.class}, (proxy, method, arguments) -> {
                    if (!"symbolIdOf".equals(method.getName())) operations.add(method.getName());
                    try {
                        return method.invoke(backend, arguments);
                    } catch (InvocationTargetException failure) {
                        throw failure.getCause();
                    }
                });
    }

    private static CodeEntityRef ref(String symbolId) {
        return new CodeEntityRef(CodeEntityType.SYMBOL, symbolId);
    }

    private static SymbolOccurrence usage(RegisteredProject project, String symbolId) {
        return new SymbolOccurrence("occurrence-" + symbolId, project.id().toString(),
                new ResolvedSymbolReference(symbolId),
                new SymbolLocation("src/Caller.java", 3, 0, 3, 4, PositionEncoding.UTF16_CODE_UNITS),
                Set.of(OccurrenceRole.REFERENCE), ResolutionStatus.RESOLVED, ORIGIN, Set.of());
    }

    private static Symbol symbol(RegisteredProject project, String id, String qualifiedName, boolean external) {
        return new Symbol(id, "key:" + id, SymbolIdentityQuality.STRUCTURAL_FALLBACK, project.id().toString(), null,
                external ? null : "src/" + id + ".java", null, SymbolKind.CLASS,
                qualifiedName.substring(qualifiedName.lastIndexOf('.') + 1), qualifiedName, null, "java", null,
                ResolutionStatus.RESOLVED, ORIGIN, external, false, Set.of());
    }
}
