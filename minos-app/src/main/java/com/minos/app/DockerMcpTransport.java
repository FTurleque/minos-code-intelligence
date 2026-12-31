package com.minos.app;

import com.minos.application.MinosApplicationComposers;

import com.minos.cli.McpToolSelection;
import com.minos.cli.support.CliExitCodes;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Docker STDIO transport used only after the Docker backend has been selected explicitly. */
final class DockerMcpTransport {

    private static final int MAX_PROBE_OUTPUT_BYTES = 64 * 1024;
    private static final int PROBE_READ_BUFFER_BYTES = 4096;
    /**
     * Reads the container identifier and the image label that lists the accepted tool choices; no quote, so that no
     * shell rule applies to it.
     */
    private static final String ACCEPTED_TOOLS_FORMAT = "{{.Id}} {{index .Config.Labels `io.minos.mcp.tools`}}";
    /** The probe also carries the error stream of docker: anything more than this one line is refused. */
    private static final Pattern ACCEPTED_TOOLS = Pattern.compile("([0-9a-f]{64}) (.+)");

    interface ProcessExecutor {
        ProcessResult probe(List<String> command, Duration timeout) throws IOException, InterruptedException;
        int attach(List<String> command) throws IOException, InterruptedException;
    }

    @FunctionalInterface
    interface DockerExecutableResolver {
        Path resolve() throws IOException;
    }

    record ProcessResult(int exitCode, String output) { }

    private final ProcessExecutor processes;
    private final DockerExecutableResolver dockerExecutableResolver;

    DockerMcpTransport() {
        this(new SystemProcessExecutor(System.getenv()), DockerMcpTransport::resolveDockerExecutable);
    }

    /** Test seam: fake executors receive the historical logical command name without touching PATH. */
    DockerMcpTransport(ProcessExecutor processes) {
        this(processes, () -> Path.of("docker"));
    }

    DockerMcpTransport(ProcessExecutor processes, DockerExecutableResolver dockerExecutableResolver) {
        this.processes = Objects.requireNonNull(processes, "processes");
        this.dockerExecutableResolver = Objects.requireNonNull(dockerExecutableResolver, "dockerExecutableResolver");
    }

    int run(McpBackendConfiguration configuration, McpToolSelection tools) throws IOException, InterruptedException {
        Objects.requireNonNull(configuration, "configuration");
        if (configuration.backend() != McpBackend.DOCKER) {
            throw new IllegalArgumentException("Docker MCP transport requires backend=docker");
        }

        Path docker = Objects.requireNonNull(dockerExecutableResolver.resolve(), "docker executable");
        ProcessResult daemon = processes.probe(
                dockerCommand(docker, "version", "--format", "{{.Server.Version}}"),
                configuration.dockerProbeTimeout());
        if (daemon.exitCode() != 0 || daemon.output().isBlank()) {
            throw new IOException("Docker backend selected but Docker daemon is unavailable"
                    + diagnosticSuffix(daemon.output()));
        }

        String containerName = validatedContainerName(configuration.dockerContainerName());
        ProcessResult container = processes.probe(
                dockerCommand(docker, "inspect", "--format", "{{.State.Running}}", containerName),
                configuration.dockerProbeTimeout());
        if (container.exitCode() != 0 || !"true".equalsIgnoreCase(container.output().trim())) {
            throw new IOException("Docker backend selected but MINOS container is not running: "
                    + containerName + diagnosticSuffix(container.output()));
        }

        boolean complete = tools == McpToolSelection.ALL;
        String target = complete ? containerName
                : requireAcceptedTools(docker, containerName, configuration.dockerProbeTimeout(), tools);
        List<String> session = new ArrayList<>(List.of("exec", "-i", target,
                "java", "-cp", "/opt/minos/minos.jar", "com.minos.mcp.MinosMcpServer"));
        if (!complete) {
            session.addAll(List.of("--tools", tools.value()));
        }
        int exitCode = processes.attach(dockerCommand(docker, session.toArray(String[]::new)));
        if (exitCode != 0 && exitCode != 130) {
            throw new IOException("Docker MCP STDIO session failed with exit code " + exitCode);
        }
        return exitCode == 130 ? CliExitCodes.SUCCESS : exitCode;
    }

    /**
     * An older server ignores its arguments and would publish the complete catalogue to a client that asked for less:
     * the image has to declare the choice, or the session is refused.
     *
     * @return the identifier of the container that declares the choice: its name may be given to another one meanwhile
     */
    private String requireAcceptedTools(Path docker, String containerName, Duration timeout, McpToolSelection tools)
            throws IOException, InterruptedException {
        ProcessResult label = processes.probe(
                dockerCommand(docker, "inspect", "--format", ACCEPTED_TOOLS_FORMAT, containerName), timeout);
        Matcher declared = ACCEPTED_TOOLS.matcher(label.output());
        if (label.exitCode() != 0 || !declared.matches()
                || Arrays.stream(declared.group(2).split(",")).map(String::trim).noneMatch(tools.value()::equals)) {
            throw new IOException("container " + containerName + " cannot expose the reduced tool list of --tools "
                    + tools.value() + ": recreate the container from a current MINOS image");
        }
        return declared.group(1);
    }

    /** ADR 0042: host command lookup and invocation through the composition root (real host). */
    private static List<String> dockerCommand(Path executable, String... arguments) {
        return MinosApplicationComposers.resolve().hostCommandLocator().invocation(executable, arguments);
    }

    private static Path resolveDockerExecutable() throws IOException {
        return MinosApplicationComposers.resolve().hostCommandLocator().find("docker")
                .orElseThrow(() -> new IOException("Docker backend selected but Docker executable is unavailable"));
    }

    private static String diagnosticSuffix(String output) {
        if (output == null || output.isBlank()) return "";
        String compact = output.replace('\r', ' ').replace('\n', ' ').trim();
        return compact.isEmpty() ? "" : ": " + compact;
    }

    /** Defence-in-depth validation matching the configuration contract. */
    private static String validatedContainerName(String name) {
        if (name == null || !name.matches("[A-Za-z0-9][A-Za-z0-9_.-]+")) {
            throw new IllegalArgumentException("invalid Docker container name: " + name);
        }
        return name;
    }

    /** Starts the real client; {@code inherited} is the environment of MINOS, from which the one of the client is chosen. */
    static final class SystemProcessExecutor implements ProcessExecutor {
        private final Map<String, String> inherited;

        SystemProcessExecutor(Map<String, String> inherited) {
            this.inherited = Map.copyOf(inherited);
        }

        /** The client never receives the environment of MINOS as it is. */
        private ProcessBuilder clientProcess(List<String> command) {
            Map<String, String> chosen =
                    MinosApplicationComposers.resolve().hostCommandLocator().dockerClientEnvironment(inherited);
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.environment().clear();
            builder.environment().putAll(chosen);
            return builder;
        }

        @Override
        public ProcessResult probe(List<String> command, Duration timeout) throws IOException, InterruptedException {
            requireAbsoluteExecutable(command);
            ProcessBuilder builder = clientProcess(command);
            builder.redirectErrorStream(true);
            Process process;
            try {
                process = builder.start();
            } catch (IOException exception) {
                throw new IOException("Docker backend selected but Docker executable cannot be started", exception);
            }
            try (ByteArrayOutputStream output = new ByteArrayOutputStream(MAX_PROBE_OUTPUT_BYTES)) {
                AtomicReference<IOException> readerFailure = new AtomicReference<>();
                Thread reader = Thread.ofPlatform()
                        .daemon(true)
                        .name("minos-docker-probe-output")
                        .start(() -> {
                            try {
                                drainBounded(process.getInputStream(), output);
                            } catch (IOException exception) {
                                readerFailure.set(exception);
                            }
                        });
                try {
                    boolean completed = process.waitFor(timeout.toMillis(), TimeUnit.MILLISECONDS);
                    if (!completed) {
                        process.destroyForcibly();
                        process.waitFor();
                        throw new IOException("Docker backend probe timed out after " + timeout.toMillis() + " ms");
                    }
                    joinReaderBounded(process, reader);
                    IOException readFailure = readerFailure.get();
                    if (readFailure != null) {
                        throw new IOException("Docker backend probe output could not be read", readFailure);
                    }
                    return new ProcessResult(process.exitValue(), output.toString(StandardCharsets.UTF_8).trim());
                } catch (InterruptedException exception) {
                    process.destroyForcibly();
                    Thread.currentThread().interrupt();
                    throw exception;
                }
            }
        }

        private static void joinReaderBounded(Process process, Thread reader)
                throws IOException, InterruptedException {
            reader.join(5_000L);
            if (!reader.isAlive()) return;
            try {
                process.getInputStream().close();
            } catch (IOException ignored) {
                // The process may already have closed its direct pipe.
            }
            reader.join(5_000L);
            if (reader.isAlive()) throw new IOException("Docker backend probe output drain did not terminate");
        }

        private static void drainBounded(InputStream source, ByteArrayOutputStream captured) throws IOException {
            try (InputStream input = source) {
                byte[] buffer = new byte[PROBE_READ_BUFFER_BYTES];
                int retained = 0;
                int read;
                while ((read = input.read(buffer)) != -1) {
                    if (retained < MAX_PROBE_OUTPUT_BYTES) {
                        int keep = Math.min(read, MAX_PROBE_OUTPUT_BYTES - retained);
                        captured.write(buffer, 0, keep);
                        retained += keep;
                    }
                    // Bytes beyond the capture limit are deliberately drained and discarded so the
                    // child cannot block on a full stdout pipe or grow MINOS memory without bound.
                }
            }
        }

        @Override
        public int attach(List<String> command) throws IOException, InterruptedException {
            requireAbsoluteExecutable(command);
            Process process;
            try {
                process = clientProcess(command).inheritIO().start();
            } catch (IOException exception) {
                throw new IOException("Docker backend selected but Docker MCP session cannot be started", exception);
            }
            try {
                return process.waitFor();
            } catch (InterruptedException exception) {
                process.destroyForcibly();
                Thread.currentThread().interrupt();
                throw exception;
            }
        }

        private static void requireAbsoluteExecutable(List<String> command) throws IOException {
            if (command == null || command.isEmpty() || command.getFirst() == null) {
                throw new IOException("Docker process command is empty");
            }
            Path configured = Path.of(command.getFirst());
            Path executable = configured.toAbsolutePath().normalize();
            if (!configured.isAbsolute() || !Files.isRegularFile(executable)) {
                throw new IOException("Docker process executable must be an existing absolute file");
            }
        }
    }
}
