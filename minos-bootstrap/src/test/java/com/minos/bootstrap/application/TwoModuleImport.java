package com.minos.bootstrap.application;

import com.minos.application.LocalProjectOperations;
import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationTestAccess;
import com.minos.application.ProjectOperations.IndexImportResult;
import com.minos.discovery.ModuleAssignmentRule;
import com.minos.discovery.ProjectDiscoveryService;
import com.minos.discovery.ProjectIgnorePolicy;
import com.minos.domain.Symbol;
import org.scip_code.scip.Document;
import org.scip_code.scip.Index;
import org.scip_code.scip.Occurrence;
import org.scip_code.scip.PositionEncoding;
import org.scip_code.scip.SingleLineRange;
import org.scip_code.scip.SymbolInformation;
import org.scip_code.scip.SymbolRole;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A project of two modules, {@code packages/api} and {@code packages/web}, and a SCIP artifact that covers both, a
 * file outside of them and an external symbol. It is imported through the operations of an application.
 */
final class TwoModuleImport {

    static final String PROVIDER = "scip-typescript";
    static final String VERSION = "0.4.0";

    final Path root;
    final Path artifact;

    TwoModuleImport(Path directory) throws IOException {
        root = Files.createDirectories(directory.resolve("project"));
        write("packages/api/package.json", "{\"name\":\"api\"}\n");
        write("packages/api/src/Greeting.ts", "export class Greeting {}\n");
        write("packages/web/package.json", "{\"name\":\"web\"}\n");
        write("packages/web/src/App.ts", "export class App {}\n");
        write("tools/Script.ts", "export class Script {}\n");
        artifact = directory.resolve("index.scip");
        writeArtifact("Greeting");
    }

    /** Writes the artifact again; {@code apiSymbol} names the class of the first module. */
    void writeArtifact(String apiSymbol) throws IOException {
        // An external symbol has no document: its language comes from its signature.
        SymbolInformation.Builder external = information(rawSymbol("lib.d.ts", "Library"), "Library").toBuilder();
        external.getSignatureDocumentationBuilder().setLanguage("typescript").setText("class Library");
        Index index = Index.newBuilder()
                .addDocuments(document("packages/api/src/Greeting.ts", apiSymbol))
                .addDocuments(document("packages/web/src/App.ts", "App"))
                .addDocuments(document("tools/Script.ts", "Script"))
                .addExternalSymbols(external)
                .build();
        try (OutputStream output = Files.newOutputStream(artifact)) {
            index.writeTo(output);
        }
    }

    UUID register(MinosApplication application) throws IOException {
        return MinosApplicationTestAccess.projectRegistry(application).registerProject(root, "demo").id();
    }

    IndexImportResult importInto(MinosApplication application, String moduleId, String snapshotId) throws IOException {
        // The caller owns the application: these operations close nothing.
        LocalProjectOperations operations = new LocalProjectOperations(application);
        return operations.importScip("demo", artifact, PROVIDER, VERSION, moduleId, snapshotId);
    }

    /** The module of each symbol of the active snapshot, by symbol name; the value is null without a module. */
    static Map<String, String> modules(MinosApplication application, UUID projectId) throws IOException {
        Map<String, String> modules = new HashMap<>();
        for (Symbol symbol : MinosApplicationTestAccess.snapshotStore(application)
                .loadActiveKnowledge(projectId).orElseThrow().symbols()) {
            modules.put(symbol.name(), symbol.moduleId());
        }
        return modules;
    }

    /** What the discovered modules give: the file of {@code tools} and the external symbol have none. */
    static Map<String, String> attributed(UUID projectId) {
        Map<String, String> modules = withoutModule();
        modules.put("Greeting", ModuleAssignmentRule.moduleId(projectId.toString(), Path.of("packages/api")));
        modules.put("App", ModuleAssignmentRule.moduleId(projectId.toString(), Path.of("packages/web")));
        return modules;
    }

    static Map<String, String> withoutModule() {
        return imposed(null);
    }

    static Map<String, String> imposed(String moduleId) {
        Map<String, String> modules = new HashMap<>();
        for (String name : List.of("Greeting", "App", "Script", "Library")) modules.put(name, moduleId);
        return modules;
    }

    /** A discovery that fails on the root of the project, with its absolute path in the message. */
    static ProjectDiscoveryService failingDiscovery() {
        return new ProjectDiscoveryService(List.of((Path projectRoot, Path directory, ProjectIgnorePolicy policy) -> {
            throw new IllegalStateException("unreadable " + projectRoot.toAbsolutePath());
        }), List.of(), List.of(), List.of());
    }

    private void write(String path, String content) throws IOException {
        Path file = root.resolve(path);
        Files.createDirectories(file.getParent());
        Files.writeString(file, content);
    }

    private static String rawSymbol(String file, String name) {
        return "scip-typescript npm demo 1.0.0 `" + file + "`/" + name + "#";
    }

    private static SymbolInformation information(String rawSymbol, String name) {
        return SymbolInformation.newBuilder().setSymbol(rawSymbol).setDisplayName(name)
                .setKind(SymbolInformation.Kind.Class).build();
    }

    private static Document document(String path, String name) {
        String rawSymbol = rawSymbol(path, name);
        return Document.newBuilder().setLanguage("typescript").setRelativePath(path)
                .setPositionEncoding(PositionEncoding.UTF16CodeUnitOffsetFromLineStart)
                .addSymbols(information(rawSymbol, name))
                .addOccurrences(Occurrence.newBuilder().setSymbol(rawSymbol)
                        .setSymbolRoles(SymbolRole.Definition_VALUE)
                        .setSingleLineRange(SingleLineRange.newBuilder()
                                .setLine(0).setStartCharacter(13).setEndCharacter(13 + name.length())))
                .build();
    }
}
