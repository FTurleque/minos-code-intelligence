package com.minos.app.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.minos.application.MinosApplication;
import com.minos.application.MinosApplicationComposer;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Class-level architecture rules over the compiled production classes of every module of the reactor.
 *
 * <p>The module policy itself is decided by ADR 0022, ADR 0042 (A2 roles) and ADR 0044 (one package, one
 * module), and enforced at POM and source level by {@code scripts/architecture/check-module-boundaries.py}.
 * Maven only checks declared edges; it does not see a class that uses a module it reaches transitively, and the
 * source check does not see compiled classes. These tests check the same decisions on the bytecode. ADR 0042
 * (point 7) names ArchUnit as an accepted way to complete the existing guards.
 *
 * <p>Every rule runs on an import that is first proven complete: each module's output directory must exist and
 * every {@code .class} file in it must be imported, so a stale or empty build cannot make a rule pass vacuously.
 * The working directory is the reactor root (Surefire {@code workingDirectory} of minos-app).
 */
class ModuleArchitectureTest {

    /**
     * The module boundary policy, read from its single source scripts/architecture/module-boundaries.json (AUD-ARC-04,
     * ADR 0068), the file check-module-boundaries.py reads too: no table of this test repeats it.
     */
    private static final ModuleBoundaryPolicy POLICY = ModuleBoundaryPolicy.load(Path.of(""));

    /** Output directory of each module's production classes; minos-app writes to the reactor root target/. */
    private static final Map<String, Path> OUTPUTS = new LinkedHashMap<>();

    static {
        for (String module : POLICY.modules()) {
            OUTPUTS.put(module, POLICY.family("assembly").contains(module)
                    ? Path.of("target", "classes") : Path.of(module, "target", "classes"));
        }
    }

    /** The allowed internal dependencies of each module (ADR 0022 / ADR 0042, A2), from the policy. */
    private static final Map<String, Set<String>> ALLOWED = POLICY.allowed();

    private static final Set<String> ADAPTERS = POLICY.family("adapter");
    private static final Set<String> SURFACES = POLICY.family("surface");
    /**
     * ADR 0068 (A2): a contract module translates an application result into a versioned external contract (ADR 0020);
     * it sits between minos-application and the surfaces, which may use it.
     */
    private static final Set<String> CONTRACT_MODULES = POLICY.family("contract");

    /**
     * A11 on the bytecode (AUD-ARC-01, ADR 0068 § 6.3): per surface and per contract module, the top-level minos-engine
     * types its compiled classes depend on, with the number of its top-level classes that depend on each, read from
     * engineTypesUsedBySurfaceBytecode of the policy. The source view of the same debt is engineTypesNamedBySurface of
     * the same file; the bytecode also sees the calls chained on an engine result, which name no type, and misses a type
     * used only as a type argument. A change that removes a use updates both entries; they only shrink.
     */
    private static final Map<String, Map<String, Integer>> ENGINE_TYPES_USED_BY_SURFACE_BYTECODE =
            POLICY.engineTypesUsedBySurfaceBytecode();

    private static final String GROUP_PREFIX = "com.minos.";

    private static final Map<String, Set<String>> CLASSES_BY_MODULE = new LinkedHashMap<>();
    private static final Map<String, String> MODULE_BY_CLASS = new HashMap<>();
    private static JavaClasses all;

    @BeforeAll
    static void importEveryModule() {
        ClassFileImporter importer = new ClassFileImporter();
        for (Map.Entry<String, Path> output : OUTPUTS.entrySet()) {
            Path directory = output.getValue();
            assertTrue(Files.isDirectory(directory),
                    output.getKey() + ": no compiled classes at " + directory.toAbsolutePath()
                            + " (build the reactor before the architecture tests)");
            Set<String> names = importer.importPath(directory).stream()
                    .map(JavaClass::getName)
                    .collect(Collectors.toCollection(TreeSet::new));
            CLASSES_BY_MODULE.put(output.getKey(), names);
            for (String name : names) {
                String previous = MODULE_BY_CLASS.put(name, output.getKey());
                if (previous != null) {
                    throw new AssertionError(name + " is compiled by both " + previous + " and " + output.getKey());
                }
            }
        }
        all = importer.importPaths(OUTPUTS.values().toArray(Path[]::new));
    }

    @Test
    void everyModuleIsImportedCompletely() {
        for (Map.Entry<String, Path> output : OUTPUTS.entrySet()) {
            long classFiles = countClassFiles(output.getValue());
            int imported = CLASSES_BY_MODULE.get(output.getKey()).size();
            assertTrue(classFiles > 0, output.getKey() + ": empty output directory " + output.getValue());
            assertEquals(classFiles, imported,
                    output.getKey() + ": " + classFiles + " class files on disk, " + imported + " imported");
        }
        assertEquals(MODULE_BY_CLASS.size(), all.size(), "combined import differs from the per-module imports");
    }

    /** ADR 0044 §1 on the bytecode: a package is compiled by exactly one module (no split package). */
    @Test
    void everyPackageBelongsToOneModule() {
        Map<String, Set<String>> modulesByPackage = new TreeMap<>();
        for (JavaClass javaClass : all) {
            modulesByPackage.computeIfAbsent(javaClass.getPackageName(), ignored -> new TreeSet<>())
                    .add(MODULE_BY_CLASS.get(javaClass.getName()));
        }
        Map<String, Set<String>> split = modulesByPackage.entrySet().stream()
                .filter(entry -> entry.getValue().size() > 1)
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a, TreeMap::new));
        assertTrue(split.isEmpty(), "split packages: " + split);
    }

    /**
     * ADR 0042 (A2): no adapter reaches the application layer, the composition root, a contract module, a surface or
     * the assembly.
     */
    @Test
    void adaptersDoNotReachBackIntoUpperLayers() {
        Set<String> upper = union(union(Set.of("minos-application", "minos-bootstrap", "minos-app"), SURFACES),
                CONTRACT_MODULES);
        for (String adapter : ADAPTERS) {
            noClasses().that(inModules(Set.of(adapter)))
                    .should().dependOnClassesThat(inModules(upper))
                    .because("ADR 0042 (A2): an adapter implements engine/domain ports and never reaches back")
                    .check(all);
        }
    }

    /** ADR 0042 (A2): the application layer only knows ports, never an adapter, the root, a contract or a surface. */
    @Test
    void applicationOnlyKnowsPorts() {
        noClasses().that(inModules(Set.of("minos-application")))
                .should().dependOnClassesThat(inModules(union(union(union(ADAPTERS, SURFACES), CONTRACT_MODULES),
                        Set.of("minos-bootstrap", "minos-app"))))
                .because("ADR 0042 (A2): minos-application only knows ports")
                .check(all);
    }

    /**
     * ADR 0042 (A2): surfaces reach the composition root at runtime only (Maven scope runtime/test), never at
     * compile time; on the bytecode, no surface class references a bootstrap class or an adapter class.
     */
    @Test
    void surfacesDoNotCompileAgainstTheCompositionRootOrAdapters() {
        noClasses().that(inModules(SURFACES))
                .should().dependOnClassesThat(inModules(union(ADAPTERS, Set.of("minos-bootstrap", "minos-app"))))
                .because("ADR 0042 (A2): surfaces open the application through MinosApplication.open")
                .check(all);
    }

    /**
     * ADR 0068 (A2): a contract module uses no surface, no adapter, neither the engine nor the composition root nor the
     * assembly: only the domain and the application.
     */
    @Test
    void contractModulesSitBelowTheSurfaces() {
        noClasses().that(inModules(CONTRACT_MODULES))
                .should().dependOnClassesThat(inModules(union(union(SURFACES, ADAPTERS),
                        Set.of("minos-engine", "minos-bootstrap", "minos-app"))))
                .because("ADR 0068 (A2): a contract module depends only on minos-domain and minos-application")
                .check(all);
    }

    /** ADR 0068 (A2): no surface uses another surface; a translation shared by surfaces is a contract module. */
    @Test
    void noSurfaceUsesAnotherSurface() {
        for (String surface : SURFACES) {
            noClasses().that(inModules(Set.of(surface)))
                    .should().dependOnClassesThat(inModules(minus(SURFACES, Set.of(surface))))
                    .because("ADR 0068 (A2): a surface depends on no other surface")
                    .check(all);
        }
    }

    /**
     * ADR 0068 section 4 (rules R1, R2 and D4 on the bytecode): the composition root, the SCIP provider and the local
     * storage backend never use the PostgreSQL backend nor its driver, even through a type they do not name (a
     * {@code var}, an inherited member, a return type). minos-storage holds both backends; only these packages keep
     * PostgreSQL optional.
     */
    @Test
    void onlyThePostgresqlBackendUsesPostgresql() {
        noClasses().that().resideInAnyPackage("com.minos.bootstrap..", "com.minos.adapter.scip..", "com.minos.storage.local..")
                .should().dependOnClassesThat().resideInAnyPackage("com.minos.storage.postgresql..", "org.postgresql..")
                .because("ADR 0068 section 4: the PostgreSQL backend is optional and discovered by ServiceLoader")
                .check(all);
    }

    /**
     * ADR 0068 section 4 (the storage package rules of check-module-boundaries.py on the bytecode): the PostgreSQL
     * backend reaches the local backend's file formats only through the shared codec and path-mapping packages.
     */
    @Test
    void thePostgresqlBackendDoesNotUseTheLocalBackend() {
        noClasses().that().resideInAPackage("com.minos.storage.postgresql..")
                .should().dependOnClassesThat().resideInAPackage("com.minos.storage.local..")
                .because("ADR 0068 section 4: the two storage backends meet only through com.minos.storage.codec "
                        + "and com.minos.storage.home")
                .check(all);
    }

    /**
     * ADR 0068 section 4: the snapshot codec and the MINOS_HOME path mapping, shared by both storage backends, use
     * neither backend, nor the PostgreSQL driver, nor JDBC ({@code java.sql}, {@code javax.sql}).
     */
    @Test
    void theSharedStoragePackagesUseNoBackend() {
        noClasses().that().resideInAnyPackage("com.minos.storage.codec..", "com.minos.storage.home..")
                .should().dependOnClassesThat().resideInAnyPackage("com.minos.storage.local..",
                        "com.minos.storage.postgresql..", "org.postgresql..", "java.sql..", "javax.sql..")
                .because("ADR 0068 section 4: the shared storage packages sit below both backends")
                .check(all);
    }

    /**
     * ADR 0082 (points 5 and 8): the exploration surface reads the index through the application services. It uses
     * no storage adapter, no JDBC and no other surface, and it is the only module that uses the JDK HTTP server.
     */
    @Test
    void theExplorationSurfaceUsesNoStorageAdapterAndOwnsTheHttpServer() {
        noClasses().that().resideInAPackage("com.minos.explorer..")
                .should().dependOnClassesThat().resideInAnyPackage("com.minos.storage..", "org.postgresql..",
                        "java.sql..", "javax.sql..", "com.minos.cli..", "com.minos.mcp..", "com.minos.api..",
                        "com.minos.nexus..")
                .because("ADR 0082: the exploration surface depends on no storage adapter, on no other surface and "
                        + "on no contract module")
                .check(all);
        noClasses().that().resideOutsideOfPackage("com.minos.explorer..")
                .should().dependOnClassesThat().resideInAnyPackage("com.sun.net.httpserver..")
                .orShould().dependOnClassesThat().haveFullyQualifiedName("java.net.ServerSocket")
                .orShould().dependOnClassesThat().haveFullyQualifiedName("java.nio.channels.ServerSocketChannel")
                .orShould().dependOnClassesThat()
                .haveFullyQualifiedName("java.nio.channels.AsynchronousServerSocketChannel")
                .because("ADR 0082 point 8: no other module listens on the network")
                .check(all);
    }

    /**
     * ADR 0082 point 1: the exploration surface starts by its command only. Nothing in the reactor reaches it
     * but the route the assembly registers for {@code minos explorer serve}: no other command, and not the MCP
     * server, can open its port.
     */
    @Test
    void onlyTheExplorerRouteOfTheAssemblyStartsTheExplorationSurface() {
        noClasses().that().resideOutsideOfPackage("com.minos.explorer..")
                .and().doNotHaveFullyQualifiedName("com.minos.app.ExplorerLaunchRouteProvider")
                .should().dependOnClassesThat().resideInAPackage("com.minos.explorer..")
                .because("ADR 0082 point 1: the surface exists only when minos explorer serve starts it")
                .check(all);
        noClasses().that().resideOutsideOfPackage("com.minos.cli..")
                .and().doNotHaveFullyQualifiedName("com.minos.app.ExplorerLaunchRouteProvider")
                .should().dependOnClassesThat().haveFullyQualifiedName("com.minos.cli.ExplorerLaunchRoute")
                .because("ADR 0082 point 1: the explorer route is called by the launcher only")
                .check(all);
    }

    /** ADR 0022: the domain depends on no other module, and the engine only on the domain. */
    @Test
    void coreModulesStayAtTheBottom() {
        Set<String> modules = OUTPUTS.keySet();
        noClasses().that(inModules(Set.of("minos-domain")))
                .should().dependOnClassesThat(inModules(minus(modules, Set.of("minos-domain"))))
                .check(all);
        noClasses().that(inModules(Set.of("minos-engine")))
                .should().dependOnClassesThat(inModules(minus(modules, Set.of("minos-engine", "minos-domain"))))
                .check(all);
    }

    /**
     * ADR 0068: a module's classes only use classes of the modules it declares. The table bounds the edges declared
     * in the POMs; without this rule Maven would also let a class use a module reached transitively (for example an
     * adapter calling {@code com.minos.domain.Preconditions} through minos-engine). Every module is evaluated before
     * the test fails, so the report lists all undeclared module uses at once.
     */
    @Test
    void everyModuleOnlyUsesItsAllowedModules() {
        Map<String, Map<String, Integer>> undeclared = new TreeMap<>();
        List<String> details = new ArrayList<>();
        for (String module : OUTPUTS.keySet()) {
            Set<String> forbidden = minus(OUTPUTS.keySet(), union(ALLOWED.get(module), Set.of(module)));
            for (JavaClass javaClass : all) {
                if (!module.equals(MODULE_BY_CLASS.get(javaClass.getName()))) {
                    continue;
                }
                for (Dependency dependency : javaClass.getDirectDependenciesFromSelf()) {
                    String target = MODULE_BY_CLASS.get(dependency.getTargetClass().getName());
                    if (target != null && forbidden.contains(target)) {
                        undeclared.computeIfAbsent(module, ignored -> new TreeMap<>()).merge(target, 1, Integer::sum);
                        details.add(dependency.getDescription());
                    }
                }
            }
        }
        System.out.println("undeclared module uses (module -> used module = dependencies): " + undeclared);
        assertTrue(undeclared.isEmpty(), "undeclared module uses " + undeclared + "\n" + String.join("\n", details));
    }

    /**
     * AUD-ARC-14, ADR 0042: only the facade reads its ports. No production class other than MinosApplication (and its
     * nested classes) calls a non-public method of MinosApplication whose return type involves a class of the engine
     * module or MinosApplicationComposer; the collaborators of the local operations are assembled by the facade. The
     * engine module is read from the policy: the core module that depends on another core module.
     */
    @Test
    void onlyTheFacadeReadsItsPorts() {
        Set<String> core = POLICY.family("core");
        List<String> engineModules = core.stream()
                .filter(module -> ALLOWED.get(module).stream().anyMatch(core::contains))
                .toList();
        assertEquals(1, engineModules.size(), "one core module must depend on another core module: " + engineModules);
        String engine = engineModules.get(0);
        String facade = MinosApplication.class.getName();
        String compositionRoot = MinosApplicationComposer.class.getName();
        Set<String> violations = new TreeSet<>();
        for (JavaClass javaClass : all) {
            String caller = javaClass.getName();
            if (caller.equals(facade) || caller.startsWith(facade + "$")) {
                continue;
            }
            for (JavaMethodCall call : javaClass.getMethodCallsFromSelf()) {
                if (!call.getTargetOwner().getName().equals(facade)) {
                    continue;
                }
                for (JavaMethod method : call.getTarget().resolveMember().stream().toList()) {
                    if (method.getModifiers().contains(JavaModifier.PUBLIC)) {
                        continue;
                    }
                    boolean port = method.getReturnType().getAllInvolvedRawTypes().stream()
                            .map(JavaClass::getName)
                            .anyMatch(type -> engine.equals(MODULE_BY_CLASS.get(type)) || type.equals(compositionRoot));
                    if (port) {
                        violations.add(caller + " calls MinosApplication." + method.getName() + "()");
                    }
                }
            }
        }
        assertTrue(violations.isEmpty(), "only MinosApplication reads its ports; assemble the collaborators in the "
                + "facade (ADR 0042): " + String.join("; ", violations));
    }

    /**
     * A11 on the bytecode: each surface and each contract module depends only on the minos-engine types of its
     * ENGINE_TYPES_USED_BY_SURFACE_BYTECODE list, each from the listed number of top-level classes.
     */
    @Test
    void surfacesUseOnlyListedEngineTypes() {
        Map<String, Map<String, Set<String>>> observed = new TreeMap<>();
        for (JavaClass javaClass : all) {
            String surface = MODULE_BY_CLASS.get(javaClass.getName());
            if (!SURFACES.contains(surface) && !CONTRACT_MODULES.contains(surface)) {
                continue;
            }
            for (Dependency dependency : javaClass.getDirectDependenciesFromSelf()) {
                String target = dependency.getTargetClass().getName();
                if ("minos-engine".equals(MODULE_BY_CLASS.get(target))) {
                    observed.computeIfAbsent(surface, ignored -> new TreeMap<>())
                            .computeIfAbsent(topLevel(target).substring(GROUP_PREFIX.length()), ignored -> new TreeSet<>())
                            .add(topLevel(javaClass.getName()));
                }
            }
        }
        List<String> problems = ratchetProblems(ENGINE_TYPES_USED_BY_SURFACE_BYTECODE, observed);
        assertTrue(problems.isEmpty(), "A11 bytecode ratchet (ADR 0068 section 6.3: a surface reaches the engine through "
                + "application ports; ENGINE_TYPES_USED_BY_SURFACE_BYTECODE only shrinks): " + String.join("; ", problems));
    }

    /** The comparison of the A11 bytecode ratchet refuses a new type, a changed count and a dead entry. */
    @Test
    void theBytecodeRatchetRefusesANewTypeAChangedCountAndADeadEntry() {
        Map<String, Map<String, Integer>> listed = Map.of("minos-cli", Map.of("hosted.HostedRole", 1, "io.Gone", 1));
        Map<String, Map<String, Set<String>>> observed = Map.of("minos-cli", Map.of(
                "hosted.HostedRole", Set.of("com.minos.cli.A", "com.minos.cli.B"),
                "hosted.HostedTenantState", Set.of("com.minos.cli.A")));

        List<String> problems = ratchetProblems(listed, observed);

        assertEquals(3, problems.size(), problems::toString);
        assertTrue(problems.stream().anyMatch(problem -> problem.contains("hosted.HostedTenantState")
                && problem.contains("absent from")), problems::toString);
        assertTrue(problems.stream().anyMatch(problem -> problem.contains("hosted.HostedRole")
                && problem.contains("listed for 1") && problem.contains("used by 2")), problems::toString);
        assertTrue(problems.stream().anyMatch(problem -> problem.contains("io.Gone")
                && problem.contains("no longer used")), problems::toString);
        assertTrue(ratchetProblems(Map.of("minos-cli", Map.of("hosted.HostedRole", 2)),
                Map.of("minos-cli", Map.of("hosted.HostedRole", Set.of("com.minos.cli.A", "com.minos.cli.B"))))
                .isEmpty());
    }

    private static List<String> ratchetProblems(Map<String, Map<String, Integer>> listed,
                                                Map<String, Map<String, Set<String>>> observed) {
        List<String> problems = new ArrayList<>();
        for (String surface : new TreeSet<>(SURFACES)) {
            Map<String, Integer> expected = listed.getOrDefault(surface, Map.of());
            Map<String, Set<String>> used = observed.getOrDefault(surface, Map.of());
            for (Map.Entry<String, Set<String>> type : new TreeMap<>(used).entrySet()) {
                Integer count = expected.get(type.getKey());
                Set<String> classes = new TreeSet<>(type.getValue());
                if (count == null) {
                    problems.add(surface + ": " + classes + " use " + type.getKey()
                            + ", absent from ENGINE_TYPES_USED_BY_SURFACE_BYTECODE");
                } else if (count != classes.size()) {
                    problems.add(surface + ": entry " + type.getKey() + " is listed for " + count
                            + " class(es) and used by " + classes.size() + " " + classes
                            + (classes.size() > count ? "; a new use goes through an application port"
                                    : "; write " + classes.size() + " (the ratchet only shrinks)"));
                }
            }
            for (String type : new TreeSet<>(expected.keySet())) {
                if (!used.containsKey(type)) {
                    problems.add(surface + ": entry " + type + " is no longer used; remove it (the ratchet only shrinks)");
                }
            }
        }
        return problems;
    }

    private static String topLevel(String className) {
        int nested = className.indexOf('$');
        return nested < 0 ? className : className.substring(0, nested);
    }

    private static DescribedPredicate<JavaClass> inModules(Set<String> modules) {
        // JDK and third-party classes belong to no module of the reactor (immutable sets reject contains(null)).
        return DescribedPredicate.describe("belong to " + new TreeSet<>(modules), javaClass -> {
            String module = MODULE_BY_CLASS.get(javaClass.getName());
            return module != null && modules.contains(module);
        });
    }

    private static long countClassFiles(Path directory) {
        try (Stream<Path> files = Files.walk(directory)) {
            return files.filter(file -> file.getFileName().toString().endsWith(".class")).count();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static Set<String> union(Set<String> left, Set<String> right) {
        Set<String> result = new TreeSet<>(left);
        result.addAll(right);
        return result;
    }

    private static Set<String> minus(Set<String> left, Set<String> right) {
        Set<String> result = new TreeSet<>(left);
        result.removeAll(right);
        return result;
    }
}
