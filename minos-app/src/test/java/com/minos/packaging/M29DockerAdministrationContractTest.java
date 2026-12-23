package com.minos.packaging;

import com.minos.adapter.scip.runtime.install.EmbeddedToolsCatalog;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class M29DockerAdministrationContractTest {

    @Test
    void composeSeparatesReadOnlyQueryPlaneFromWritableEphemeralAdminPlane() throws Exception {
        String compose = normalizedText(repoRoot().resolve("docker/compose-mcp.prod.yaml"));
        String query = section(compose, "  minos-mcp:", "  minos-admin:");
        String admin = section(compose, "  minos-admin:", "  minos-bootstrap:");
        String bootstrap = section(compose, "  minos-bootstrap:", "  minos-tools-bootstrap:");
        String toolsBootstrap = section(compose, "  minos-tools-bootstrap:", "  minos-provider-probe:");
        String providerProbe = section(compose, "  minos-provider-probe:", "\nvolumes:\n  minos-provider-tools:");

        assertTrue(query.contains("io.minos.runtime-plane: query"));
        assertTrue(query.contains("target: /var/lib/minos\n        read_only: true"));
        assertTrue(query.contains("target: /var/lib/minos/tools\n        read_only: true"));
        assertFalse(query.contains("target: /workspace/projects"),
                "no projects root is mounted: each exposed project has its own generated mount");
        assertTrue(query.contains("network_mode: none"));
        assertTrue(query.contains("MINOS_SEMANTIC_PROVIDER: \"${MINOS_SEMANTIC_PROVIDER:-disabled}\""),
                "query and admin planes must reopen the same persisted semantic-provider selection");
        assertFalse(query.contains("/run/minos-native"),
                "query-only MCP plane must not expose the provider native-extraction tmpfs");
        assertFalse(query.contains("COURSIER_CACHE:"),
                "query-only MCP plane must not expose provider runtime caches");

        assertTrue(admin.contains("io.minos.runtime-plane: admin"));
        assertTrue(admin.contains("target: /var/lib/minos"));
        assertFalse(admin.contains("target: /var/lib/minos\n        read_only: true"));
        assertTrue(admin.contains("target: /var/lib/minos/tools\n        read_only: true"));
        assertFalse(admin.contains("target: /workspace/projects"),
                "no projects root is mounted: each exposed project has its own generated mount");
        assertTrue(admin.contains("com.minos.cli.MinosLauncher"));
        assertTrue(admin.contains("MINOS_SEMANTIC_PROVIDER: \"${MINOS_SEMANTIC_PROVIDER:-disabled}\""));
        assertFalse(admin.contains("network_mode: none"),
                "ephemeral indexing must be able to resolve project build dependencies; only query/MCP is networkless");
        assertTrue(admin.contains("HOME: /var/lib/minos/cache/home"));
        assertTrue(admin.contains("COURSIER_CACHE: /var/lib/minos/cache/coursier"),
                "admin/indexing must materialize standalone Coursier resources only under writable MINOS state");
        assertTrue(admin.contains("MAVEN_OPTS: -Dmaven.repo.local=/var/lib/minos/cache/maven/repository"),
                "Maven dependency state must remain under writable MINOS state instead of the project tree/rootfs");
        assertTrue(admin.contains("JAVA_TOOL_OPTIONS: -Djava.io.tmpdir=/run/minos-native -Djna.tmpdir=/run/minos-native"),
                "scip-java-generated compiler shims and native extraction must use the bounded executable tmpfs");
        assertTrue(admin.contains("DOTNET_CLI_HOME: /var/lib/minos/cache/dotnet-home"));
        assertTrue(admin.contains("NUGET_PACKAGES: /var/lib/minos/cache/nuget"));
        assertTrue(admin.contains("/tmp:rw,nosuid,nodev,noexec,size=128m,mode=1777"));
        assertTrue(admin.contains("/run/minos-native:rw,nosuid,nodev,exec,size=16m,mode=1777"),
                "admin/indexing needs only a bounded exec tmpfs for provider native extraction");

        assertTrue(bootstrap.contains("com.minos.cli.DockerRuntimeBootstrap"));
        assertTrue(bootstrap.contains("command: [init-project-mounts, /workspace/projects]"));
        assertFalse(bootstrap.contains("MINOS_HOST_PROJECTS_ROOT"));
        assertFalse(bootstrap.contains("/run/minos-native"));
        assertFalse(bootstrap.contains("COURSIER_CACHE:"));
        assertTrue(toolsBootstrap.contains("cp -a /opt/minos/provider-tools/. /var/lib/minos/tools/"));
        assertTrue(toolsBootstrap.contains("user: \"0:0\""));
        assertFalse(toolsBootstrap.contains("chown"),
                "tools bootstrap must not require CAP_CHOWN after cap_drop: ALL");
        assertFalse(toolsBootstrap.contains("/run/minos-native"));
        assertFalse(toolsBootstrap.contains("COURSIER_CACHE:"));
        assertTrue(providerProbe.contains("user: \"10001:10001\""));
        assertTrue(providerProbe.contains("io.minos.runtime-plane: provider-probe"));
        assertTrue(providerProbe.contains("MINOS Docker offline provider probe SUCCESS"));
        assertTrue(providerProbe.contains("mvn --version"),
                "offline image probe must prove the Maven runtime required by scip-java");
        assertTrue(providerProbe.contains("scip_java_version=\"$$(scip-java --version 2>&1)\""),
                "probe must preserve scip-java diagnostics instead of hiding failures behind grep");
        assertTrue(providerProbe.contains("scip-java version 0.0.0-SNAPSHOT"),
                "standalone scip-java reports embedded build metadata rather than the Maven artifact version");
        assertFalse(providerProbe.contains("scip-java version 0.13.2"),
                "runtime probe must not claim a version string the standalone executable does not report");
        assertFalse(providerProbe.contains("cs launch org.scip-code:scip-java"),
                "offline provider probe must not require network-time Coursier resolution");
        assertTrue(providerProbe.contains("COURSIER_CACHE: /tmp/minos-coursier-cache"),
                "standalone bootstrap must have a writable ephemeral resource-materialization cache");
        assertTrue(providerProbe.contains("JAVA_TOOL_OPTIONS: -Djava.io.tmpdir=/run/minos-native -Djna.tmpdir=/run/minos-native"));
        assertTrue(providerProbe.contains("DOTNET_CLI_HOME: /tmp/minos-dotnet-home"));
        assertTrue(providerProbe.contains("NUGET_PACKAGES: /tmp/minos-nuget"));
        assertTrue(providerProbe.contains("/tmp:rw,nosuid,nodev,noexec,size=128m,mode=1777"));
        assertTrue(providerProbe.contains("/run/minos-native:rw,nosuid,nodev,exec,size=16m,mode=1777"));
        assertTrue(providerProbe.contains("scip-typescript/0.4.0"));
        assertTrue(providerProbe.contains("scip-python/0.6.6"));
        assertTrue(providerProbe.contains("scip-dotnet/0.2.14"));
        assertTrue(providerProbe.contains("scip-go/0.2.7"));
        assertTrue(providerProbe.contains("rust-analyzer 0.3.2989"));
        assertFalse(providerProbe.contains("2026-07-27|12c3381"),
                "runtime probe must verify the executable version, not provenance metadata absent from --version");

        for (String plane : new String[]{query, admin, bootstrap, toolsBootstrap, providerProbe}) {
            assertTrue(plane.contains("read_only: true"));
            assertTrue(plane.contains("cap_drop: [ALL]"));
            assertTrue(plane.contains("security_opt: [no-new-privileges:true]"));
        }
        for (String networklessPlane : new String[]{query, bootstrap, toolsBootstrap, providerProbe}) {
            assertTrue(networklessPlane.contains("network_mode: none"));
        }
        assertTrue(query.contains("MINOS_RUNTIME_LOCATION: docker"));
        assertTrue(admin.contains("MINOS_RUNTIME_LOCATION: docker"));
        assertTrue(bootstrap.contains("MINOS_RUNTIME_LOCATION: docker"));
    }

    @Test
    void packagedWorkflowBootstrapsAndProbesEveryAdvertisedProviderOffline() throws Exception {
        Path root = repoRoot();
        // The Install/Validate lifecycle logic this test verifies lives in mcp-lifecycle.ps1, the
        // portable core prod-mcp-release.ps1 (the Windows product entry point) delegates every
        // action to - see docker/scripts/mcp-lifecycle.ps1's own header comment.
        String workflow = normalizedText(root.resolve("docker/scripts/mcp-lifecycle.ps1"));
        String dockerfile = normalizedText(root.resolve("docker/Dockerfile.mcp.release"));
        String javaPlan = normalizedText(root.resolve(
                "minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/plan/ScipJavaProcessPlanFactory.java"));
        String polyglotRuntime = normalizedText(root.resolve(
                "minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/ManagedPolyglotScipRuntimeManager.java"));

        assertTrue(workflow.contains("'minos-tools-bootstrap'"));
        assertTrue(workflow.contains("'minos-provider-probe'"));
        assertTrue(workflow.contains("'tools', 'list', '--format', 'json'"));
        assertTrue(workflow.contains("'tools', 'verify', '--all', '--format', 'json'"));
        assertTrue(workflow.contains("provider-inventory.json"));
        assertTrue(workflow.contains("provider-binary-sha256.txt"));
        assertTrue(workflow.contains("formatVersion = 6"));
        assertTrue(workflow.contains("projectMounts = [ordered]@{"),
                "installation.json names the project mounts, never a projects root");
        assertTrue(workflow.contains("function Resolve-SemanticProvider"));
        assertTrue(workflow.contains("Allowed: disabled, local-hash"));
        assertTrue(workflow.contains("MINOS_SEMANTIC_PROVIDER=$ResolvedSemanticProvider"));
        assertTrue(workflow.contains("semanticProvider = $ResolvedSemanticProvider"));
        assertTrue(workflow.contains("'--volumes'"));

        assertTrue(dockerfile.matches("(?s).*FROM eclipse-temurin:[\\w.-]+@sha256:[0-9a-f]{64}.*"),
                "runtime base image must be pinned by tag and OCI digest (Dependabot follows the tag)");
        assertTrue(dockerfile.matches("(?s).*FROM rust:[\\w.-]+@sha256:[0-9a-f]{64} AS rust-toolchain.*"));
        assertTrue(dockerfile.matches("(?s).*FROM golang:[\\w.-]+@sha256:[0-9a-f]{64} AS go-toolchain.*"));
        assertTrue(dockerfile.matches("(?s).*FROM mcr\\.microsoft\\.com/dotnet/sdk:[\\w.-]+@sha256:[0-9a-f]{64} AS dotnet-toolchain.*"));
        assertTrue(dockerfile.contains("UBUNTU_APT_SNAPSHOT=20261213T000000Z"));
        assertTrue(dockerfile.contains("snapshot.ubuntu.com/ubuntu/${UBUNTU_APT_SNAPSHOT}"),
                "OS packages must resolve from one dated Ubuntu archive snapshot");
        assertTrue(dockerfile.contains("COURSIER_LAUNCHERS_COMMIT=15f36c167c30be237105f923151adaf177e7ee61"));
        // The pinned hashes are written once, in embedded-tools.json; the image must carry exactly those.
        EmbeddedToolsCatalog catalog = EmbeddedToolsCatalog.load();
        assertTrue(dockerfile.contains("COURSIER_LINUX_SHA256=" + catalog.artifact("coursier", "linux-x64").sha256()));
        assertTrue(dockerfile.contains("SCIP_CLANG_LINUX_SHA256=" + catalog.artifact("scip-clang", "linux-x64").sha256()));
        assertTrue(dockerfile.contains("RUST_ANALYZER_LINUX_GZ_SHA256=" + catalog.artifact("rust-analyzer", "linux-x64").sha256()));
        assertTrue(dockerfile.contains("MAVEN_VERSION=3.9.16"));
        assertTrue(dockerfile.contains("MAVEN_ZIP_SHA256=" + EmbeddedToolsCatalog.load().artifact("maven", "any").sha256()));
        assertTrue(dockerfile.contains("apache-maven-${MAVEN_VERSION}-bin.zip"));
        assertTrue(dockerfile.contains("${MAVEN_ZIP_SHA256}"));
        assertTrue(dockerfile.contains("curl --continue-at - --retry"),
                "a slow mirror must resume the Maven archive across retries instead of restarting it");
        assertFalse(dockerfile.contains("--retry-delay 5 --max-time 120"),
                "a 429 from Maven Central needs more than 25 seconds of retries");
        assertTrue(dockerfile.contains("sha256sum -c -"));
        assertFalse(dockerfile.contains("maven.sha512"),
                "Maven integrity must not depend on a checksum downloaded beside the payload");
        assertTrue(dockerfile.contains("mvn --version | grep -F \"Apache Maven ${MAVEN_VERSION}\""));
        assertTrue(dockerfile.contains("SCIP_TYPESCRIPT_VERSION=0.4.0"));
        assertTrue(dockerfile.contains("SCIP_JAVA_VERSION=0.13.2"));
        assertTrue(dockerfile.contains("SCIP_JAVA_STANDALONE_REPORTED_VERSION=0.0.0-SNAPSHOT"));
        assertTrue(dockerfile.contains("SCIP_PYTHON_VERSION=0.6.6"));
        assertTrue(dockerfile.contains("SCIP_CLANG_VERSION=0.4.0"));
        assertTrue(dockerfile.contains("SCIP_DOTNET_VERSION=0.2.14"));
        assertTrue(dockerfile.contains("SCIP_DOTNET_NUPKG_SHA256="
                + EmbeddedToolsCatalog.load().artifact("scip-dotnet-nupkg", "any").sha256()));
        assertTrue(dockerfile.contains("v3-flatcontainer/scip-dotnet/${SCIP_DOTNET_VERSION}"));
        assertTrue(dockerfile.contains("<packageSources><clear/><add key=\"minos-pinned\""));
        assertTrue(dockerfile.contains("--configfile /tmp/minos-nuget.config --no-cache --ignore-failed-sources"));
        assertTrue(dockerfile.contains("SCIP_GO_VERSION=0.2.7"));
        assertTrue(dockerfile.contains("GOPROXY=\"https://proxy.golang.org\""));
        assertTrue(dockerfile.contains("GOSUMDB=\"sum.golang.org\""));
        assertTrue(dockerfile.contains("GONOSUMDB=\"\""));
        assertTrue(dockerfile.contains("GOPRIVATE=\"\""));
        assertTrue(dockerfile.contains("GONOPROXY=\"\""));
        assertTrue(dockerfile.contains("RUST_ANALYZER_VERSION=0.3.2989"));
        assertTrue(dockerfile.contains("RUST_ANALYZER_RELEASE=2026-07-27"));
        assertTrue(dockerfile.contains("RUST_ANALYZER_COMMIT=12c3381"));
        assertTrue(dockerfile.contains("PATH=/usr/local/bin:/usr/local/cargo/bin:"),
                "standalone rust-analyzer must win PATH resolution over the rustup proxy");
        assertTrue(dockerfile.contains("grep -F \"rust-analyzer ${RUST_ANALYZER_VERSION}\""));
        assertFalse(dockerfile.contains("grep -E \"${RUST_ANALYZER_RELEASE}|${RUST_ANALYZER_COMMIT}\""),
                "rust-analyzer --version does not expose artifact release/commit provenance");
        assertTrue(dockerfile.contains("for repository in central "
                        + "https://maven-central.storage-download.googleapis.com/maven2; do"),
                "the scip-java graph must have a second repository: Maven Central answers 429 for minutes");
        assertTrue(dockerfile.contains("export COURSIER_REPOSITORIES=\"$repository\""),
                "each attempt resolves from one repository: with a list, Coursier downloads a jar only from the "
                        + "repository that served its POM and does not fall back");
        assertInOrder(dockerfile,
                "if cs fetch \"org.scip-code:scip-java:${SCIP_JAVA_VERSION}\" > /tmp/scip-java.classpath",
                "\"${SCIP_JAVA_CLASSPATH_SHA256}\" /tmp/scip-java-classpath.sha256 | sha256sum -c -",
                "cs launch \"org.scip-code:scip-java:${SCIP_JAVA_VERSION}\" --mode offline",
                "cs bootstrap \"org.scip-code:scip-java:${SCIP_JAVA_VERSION}\" --mode offline");
        assertTrue(dockerfile.contains("grep -F \"scip-java version ${SCIP_JAVA_VERSION}\" /tmp/scip-java-coordinate.version"),
                "build must verify the exact Maven coordinate before standalone packaging");
        assertTrue(dockerfile.contains("--standalone"));
        assertTrue(dockerfile.contains("--java-opt -Djna.tmpdir=/run/minos-native"),
                "standalone launcher must isolate JNA extraction from the noexec general temp directory");
        assertTrue(dockerfile.contains("mkdir -p /run/minos-native"));
        assertTrue(dockerfile.contains("-o /usr/local/bin/scip-java"));
        assertTrue(dockerfile.contains("grep -F \"scip-java version ${SCIP_JAVA_STANDALONE_REPORTED_VERSION}\" /tmp/scip-java-standalone.version"));
        assertTrue(dockerfile.contains("/usr/local/bin/scip-java"));
        assertTrue(dockerfile.contains("Coursier standalone bootstrap"));
        assertTrue(dockerfile.contains("\\\"reportedVersion\\\":\\\"${SCIP_JAVA_STANDALONE_REPORTED_VERSION}\\\""));
        assertTrue(dockerfile.contains("artifact provenance is Maven coordinate org.scip-code:scip-java:${SCIP_JAVA_VERSION}"));
        assertTrue(dockerfile.contains("Coursier transitive graph is not repository-lockfile-backed"),
                "provider evidence must remain capability-honest about unresolved transitive-locking limits");
        assertTrue(dockerfile.contains("produced binary hash is retained as build evidence"));
        assertTrue(dockerfile.contains("real Maven indexing executes from a writable MINOS staging tree"));
        assertFalse(dockerfile.contains("COURSIER_CACHE=/opt/minos/coursier-cache"),
                "runtime image must not depend on a packaged mutable Coursier cache for scip-java");
        assertTrue(dockerfile.contains("provider-evidence/provider-inventory.json"));
        assertTrue(dockerfile.contains("\\\"aptSnapshot\\\": \\\"${UBUNTU_APT_SNAPSHOT}\\\""));
        assertTrue(dockerfile.contains("\\\"release\\\":\\\"${RUST_ANALYZER_RELEASE}\\\""));
        assertTrue(dockerfile.contains("\\\"commit\\\":\\\"${RUST_ANALYZER_COMMIT}\\\""));
        assertTrue(dockerfile.contains("chmod -R a+rX /opt/minos/provider-tools"),
                "provider payload must remain readable/executable by uid 10001 without ownership mutation");
        assertTrue(dockerfile.contains("libicu-dev"),
                ".NET must run with ICU installed instead of silently enabling invariant globalization");
        assertFalse(dockerfile.contains("DOTNET_SYSTEM_GLOBALIZATION_INVARIANT"),
                "S4 must not hide missing .NET runtime dependencies behind invariant globalization");

        assertTrue(javaPlan.contains("CommandLocator.find(\"scip-java\")"));
        assertTrue(javaPlan.contains("standaloneCommand"));
        assertTrue(javaPlan.contains("prepareWritableWorkspace"));
        assertTrue(javaPlan.contains("STAGING_EXCLUDED_ROOT_FILES"));
        assertTrue(javaPlan.contains("Set.of(\"mvnw\", \"mvnw.cmd\")"));
        assertTrue(javaPlan.contains("executionRoot"));
        assertTrue(javaPlan.contains("target/scip-targetroot"));
        assertTrue(polyglotRuntime.contains("output.contains(ScipIndexerCatalog.RUST_ANALYZER_SCIP_VERSION)"));
        assertFalse(polyglotRuntime.contains("!output.contains(ScipIndexerCatalog.RUST_ANALYZER_SCIP_RELEASE)"));
        assertFalse(polyglotRuntime.contains("!output.contains(ScipIndexerCatalog.RUST_ANALYZER_SCIP_COMMIT)"));
        assertTrue(polyglotRuntime.contains("artifact provenance release"));
    }

    @Test
    void providerProcessPlansKeepGeneratedIndexesOutOfProjectRoots() throws Exception {
        Path root = repoRoot();
        Path runtime = root.resolve("minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/plan");

        // Executable-backed plans now inherit run-directory resolution from a single skeleton, so the
        // invariant is enforced there once instead of being restated in every provider factory.
        String skeleton = normalizedText(runtime.resolve("AbstractScipProcessPlanFactory.java"));
        assertTrue(skeleton.contains(
                        "Objects.requireNonNull(runDirectory, \"runDirectory\").toAbsolutePath().normalize()"),
                "shared SCIP plan skeleton must normalise the caller-provided run directory");
        assertTrue(skeleton.contains("runRoot.resolve(\"index.scip\")"),
                "shared SCIP plan skeleton must emit index.scip under the run directory");
        assertFalse(skeleton.contains("root.resolve(\"index.scip\")"),
                "shared SCIP plan skeleton must never emit index.scip into the project root");

        for (String factory : new String[]{
                "ScipTypeScriptProcessPlanFactory.java",
                "ScipJavaProcessPlanFactory.java",
                "ScipClangProcessPlanFactory.java",
                "ScipDotnetProcessPlanFactory.java",
                "ScipGoProcessPlanFactory.java",
                "RustAnalyzerScipProcessPlanFactory.java"
        }) {
            String source = normalizedText(runtime.resolve(factory));
            assertTrue(source.contains("extends AbstractScipProcessPlanFactory") || source.contains("runDirectory"),
                    factory + " must inherit the shared run-directory skeleton or resolve the run directory itself");
            assertFalse(source.contains("root.resolve(\"index.scip\")"),
                    factory + " must never emit index.scip into the project root");
            assertFalse(source.contains("projectRoot.resolve(\"index.scip\")"),
                    factory + " must never emit index.scip into the project root");
        }
        String javaPlan = normalizedText(root.resolve(
                "minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/plan/ScipJavaProcessPlanFactory.java"));
        assertTrue(javaPlan.contains("prepareWritableWorkspace"));
        assertTrue(javaPlan.contains("STAGING_EXCLUDED_DIRECTORIES"));
        assertTrue(javaPlan.contains("STAGING_EXCLUDED_ROOT_FILES"));
        String rust = normalizedText(root.resolve(
                "minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/plan/RustAnalyzerScipProcessPlanFactory.java"));
        assertTrue(rust.contains("CARGO_TARGET_DIR"));
    }

    @Test
    void s3AndS4RunnersRemainExactHeadBlockingGates() throws Exception {
        Path root = repoRoot();
        String s3 = normalizedText(root.resolve("scripts/m29/run-s3.ps1"));
        String s4 = normalizedText(root.resolve("scripts/m29/run-s4.ps1"));

        assertTrue(s3.contains("M29-S3 exact-head mismatch"));
        assertTrue(s3.contains("'index', 'm29-s3-fixture'"));
        assertFalse(s3.contains("'index', 'm29-s3-fixture', '--dry-run'"));
        assertTrue(s3.contains("Invoke-McpHandshake"));

        assertTrue(s4.contains("M29-S4 exact-head mismatch"));
        assertTrue(s4.contains("'tools', 'verify', '--all'"));
        assertTrue(s4.contains("provider-inventory.json"));
        assertTrue(s4.contains("provider-binary-sha256.txt"));
        assertTrue(s4.contains("FAIL_OR_BLOCKED"));
    }

    // configure-m30-docker-services.ps1 copies the connected template over the ACTIVE runtime
    // compose file, after which prod-mcp-release.ps1 keeps running the base workflow services
    // (Install/Validate call minos-data-bootstrap, minos-tools-bootstrap, minos-provider-probe,
    // minos-bootstrap and minos-admin against it). So the connected profile must define every
    // service the base profile does; it only adds the managed PostgreSQL/Ollama sidecars.
    // minos-data-bootstrap was missing, and every install run after selecting managed
    // PostgreSQL/Ollama failed with "no such service: minos-data-bootstrap".
    @Test
    void noShippedComposeFileMountsAProjectsRoot() throws Exception {
        for (String file : List.of("docker/compose-mcp.prod.yaml", "docker/compose-mcp.connected.yaml")) {
            String compose = normalizedText(repoRoot().resolve(file));

            assertFalse(compose.contains("MINOS_PROJECTS_DIR"), file);
            assertFalse(compose.contains("MINOS_HOST_PROJECTS_ROOT"), file);
            assertFalse(compose.contains("target: /workspace/projects"), file);
            assertFalse(compose.contains("configure-project-paths"), file);
        }
    }

    @Test
    void connectedProfileDefinesEveryBaseProfileService() throws Exception {
        String base = normalizedText(repoRoot().resolve("docker/compose-mcp.prod.yaml"));
        String connected = normalizedText(repoRoot().resolve("docker/compose-mcp.connected.yaml"));

        List<String> baseServices = serviceNames(base);
        assertTrue(baseServices.contains("minos-data-bootstrap"),
                "base profile parsing failed to find its own services: " + baseServices);

        List<String> connectedServices = serviceNames(connected);
        List<String> missing = baseServices.stream().filter(s -> !connectedServices.contains(s)).toList();
        assertTrue(missing.isEmpty(),
                "connected profile omits base profile services " + missing
                        + " -- the base Docker workflow runs them against whichever compose file is active");
    }

    // The administration plane runs no provider: SEC-0074 refuses indexing there before any child process. The
    // comments of the shipped files say what the plane does, and the probe service, whose comment is true, is
    // not concerned.
    private static final List<String> COMPOSE_FILES =
            List.of("docker/compose-mcp.prod.yaml", "docker/compose-mcp.connected.yaml");
    private static final String DOCKERFILE = "docker/Dockerfile.mcp.release";
    private static final String INDEXING_REFUSED = "indexing is refused";
    private static final Pattern PROVIDER_LAUNCH_CLAIM = Pattern.compile("(?i)\\blaunch(?:es)?\\b.*\\bproviders?\\b");
    private static final Pattern DEPENDENCY_PLANE_CLAIM = Pattern.compile(
            "(?is)\\b(?:indexing|dependency\\s+resolution)\\b[^.;]*\\bhandled\\s+by\\b[^.;]*\\badmin\\s+plane");
    private static final String LAUNCHER_COMMENT = "Build a standalone scip-java launcher";
    private static final String ADMIN_COMMENT_ABOVE_IMAGE = "(?m)^ {4}# Administration image: .*$\\n( {4}image:)";

    @Test
    void theShippedFilesDoNotPresentTheAdministrationPlaneAsLaunchingProviders() throws Exception {
        List<String> violations = new ArrayList<>();
        for (String file : COMPOSE_FILES) {
            violations.addAll(administrationServiceViolations(file, normalizedText(repoRoot().resolve(file))));
        }
        violations.addAll(launcherCommentViolations(DOCKERFILE, normalizedText(repoRoot().resolve(DOCKERFILE))));
        assertTrue(violations.isEmpty(), "the administration plane runs no provider, yet: " + violations);
    }

    @Test
    void aCommentThatAnnouncesTheLaunchOfProvidersIsRefusedAndNamedByFileAndLine() throws Exception {
        for (String file : COMPOSE_FILES) {
            String compose = normalizedText(repoRoot().resolve(file));
            String claim = "    # Administration image: indexing and tools list/verify launch the providers and their toolchains.";
            String mutated = compose.replaceFirst(ADMIN_COMMENT_ABOVE_IMAGE, claim + "\n$1");
            assertTrue(Pattern.compile(ADMIN_COMMENT_ABOVE_IMAGE).matcher(compose).find(),
                    file + ": the comment above image: of minos-admin was not found");
            List<String> violations = administrationServiceViolations(file, mutated);
            assertTrue(violations.size() == 2 && violations.get(0).startsWith(file + ":")
                            && violations.get(0).contains("launches providers"),
                    "expected a violation naming " + file + " and its line, found " + violations);
            String silent = compose.replaceFirst(ADMIN_COMMENT_ABOVE_IMAGE,
                    "    # Administration image: indexing is refused here.\n$1");
            assertTrue(administrationServiceViolations(file, silent).isEmpty(), file);
        }
    }

    @Test
    void theProbeServiceIsNotConcernedByTheAdministrationServiceRule() throws Exception {
        for (String file : COMPOSE_FILES) {
            String compose = normalizedText(repoRoot().resolve(file));
            assertTrue(compose.contains("\n  minos-provider-probe:\n"), file + ": the probe service is missing");
            String mutated = compose.replaceFirst("(?m)^ {4}# Administration image: probes .*$",
                    "    # Administration image: launches the providers to probe them.");
            assertNotEquals(compose, mutated, file + ": the comment of the probe service was not found");
            assertTrue(administrationServiceViolations(file, mutated).stream()
                            .noneMatch(violation -> violation.contains("launches providers")),
                    file);
        }
    }

    @Test
    void theLauncherCommentOfTheDockerfileDoesNotSayTheAdministrationPlaneIndexes() throws Exception {
        String dockerfile = normalizedText(repoRoot().resolve(DOCKERFILE));
        assertTrue(dockerfile.contains(LAUNCHER_COMMENT), "the scip-java launcher passage is missing");
        String claim = """
                # Project dependency resolution for the real Maven build is a separate indexing concern handled by
                # the ephemeral admin plane; the persistent MCP query plane remains networkless.
                """;
        String mutated = dockerfile.replaceFirst("(?m)^# is therefore recorded in provider evidence[^\\n]*\\n", "$0" + claim);
        List<String> violations = launcherCommentViolations(DOCKERFILE, mutated);
        assertTrue(violations.stream().anyMatch(v -> v.startsWith(DOCKERFILE + ":") && v.contains("administration plane indexes")),
                "expected a violation naming the Dockerfile and its line, found " + violations);
    }

    private static void assertInOrder(String text, String... parts) {
        int from = 0;
        for (String part : parts) {
            int at = text.indexOf(part, from);
            assertTrue(at >= 0, "missing, or not after the previous step: " + part);
            from = at + part.length();
        }
    }

    private static List<String> administrationServiceViolations(String file, String compose) {
        List<String> violations = new ArrayList<>();
        String[] lines = compose.split("\n", -1);
        int start = -1;
        for (int i = 0; i < lines.length && start < 0; i++) {
            if (lines[i].equals("  minos-admin:")) {
                start = i;
            }
        }
        if (start < 0) {
            violations.add(file + ": the service minos-admin is missing");
            return violations;
        }
        int end = lines.length;
        for (int i = start + 1; i < lines.length; i++) {
            if (SERVICE_KEY.matcher(lines[i]).matches()
                    || (!lines[i].isBlank() && !lines[i].startsWith(" ") && !lines[i].startsWith("#"))) {
                end = i;
                break;
            }
        }
        boolean refused = false;
        for (int i = start + 1; i < end; i++) {
            String comment = lines[i].trim();
            if (!comment.startsWith("#")) {
                continue;
            }
            if (PROVIDER_LAUNCH_CLAIM.matcher(comment).find()) {
                violations.add(file + ":" + (i + 1) + ": the comment of minos-admin says it launches providers");
            }
            refused |= comment.toLowerCase(Locale.ROOT).contains(INDEXING_REFUSED);
        }
        if (!refused) {
            violations.add(file + ":" + (start + 1) + ": the comments of minos-admin do not say that " + INDEXING_REFUSED);
        }
        return violations;
    }

    private static List<String> launcherCommentViolations(String file, String dockerfile) {
        List<String> violations = new ArrayList<>();
        String[] lines = dockerfile.split("\n", -1);
        int start = -1;
        for (int i = 0; i < lines.length && start < 0; i++) {
            if (lines[i].contains(LAUNCHER_COMMENT)) {
                start = i;
            }
        }
        if (start < 0) {
            violations.add(file + ": the scip-java launcher passage is missing");
            return violations;
        }
        StringBuilder block = new StringBuilder();
        for (int i = start; i < lines.length && lines[i].startsWith("#"); i++) {
            block.append(lines[i]).append('\n');
        }
        Matcher claim = DEPENDENCY_PLANE_CLAIM.matcher(block);
        if (claim.find()) {
            int line = start + 1 + (int) block.substring(0, claim.start()).chars().filter(c -> c == '\n').count();
            violations.add(file + ":" + line + ": the launcher passage says the administration plane indexes");
        }
        String flat = block.toString().toLowerCase(Locale.ROOT).replace("# ", "").replaceAll("\\s+", " ");
        if (!flat.contains(INDEXING_REFUSED)) {
            violations.add(file + ":" + (start + 1) + ": the launcher passage does not say that " + INDEXING_REFUSED);
        }
        return violations;
    }

    // Service keys are the two-space-indented mapping keys inside `services:`, stopping at the
    // next top-level block (networks:/volumes:) so those siblings are never mistaken for services.
    private static List<String> serviceNames(String compose) {
        String body = compose;
        int servicesAt = body.indexOf("\nservices:\n");
        if (servicesAt >= 0) {
            body = body.substring(servicesAt + "\nservices:\n".length());
        }
        List<String> names = new ArrayList<>();
        for (String line : body.split("\n")) {
            if (!line.isBlank() && !line.startsWith(" ") && !line.startsWith("#")) {
                break;
            }
            Matcher matcher = SERVICE_KEY.matcher(line);
            if (matcher.matches()) {
                names.add(matcher.group(1));
            }
        }
        return names;
    }

    private static final Pattern SERVICE_KEY = Pattern.compile("^ {2}([a-z][a-z0-9-]*):\\s*$");

    private static String normalizedText(Path path) throws IOException {
        return Files.readString(path).replace("\r\n", "\n").replace('\r', '\n');
    }

    private static String section(String content, String start, String end) {
        int from = content.indexOf(start);
        int to = content.indexOf(end, from + start.length());
        assertTrue(from >= 0, "missing section " + start);
        assertTrue(to > from, "missing following section " + end);
        return content.substring(from, to);
    }

    private static Path repoRoot() throws IOException {
        Path candidate = Path.of("").toAbsolutePath().normalize();
        for (int i = 0; i < 5 && candidate != null; i++, candidate = candidate.getParent()) {
            if (Files.isRegularFile(candidate.resolve("pom.xml"))
                    && Files.isRegularFile(candidate.resolve("docker/compose-mcp.prod.yaml"))) {
                return candidate;
            }
        }
        throw new IOException("repository root not found from " + Path.of("").toAbsolutePath());
    }
}
