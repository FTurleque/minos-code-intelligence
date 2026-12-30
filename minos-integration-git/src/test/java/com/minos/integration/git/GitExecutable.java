package com.minos.integration.git;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The {@code git} executable of the host, run without its system and user configuration. It is the reference that MINOS
 * and JGit are compared to: when it is absent or too old the test fails, because a skipped comparison proves nothing.
 */
final class GitExecutable {

    private static final boolean WINDOWS = File.separatorChar == '\\';
    /** 2026-01-01T00:00:00Z; every command is one minute after the previous one, so that no two commits tie. */
    private static final long FIRST_SECOND = 1_767_225_600L;

    private final Path executable;
    private final Path home;
    private final Path configuration;
    private final Duration limit;
    private int commands;

    /** {@code home} is an empty directory of the test that stands for the one of the user. */
    static GitExecutable of(Path home) throws IOException {
        return of(home, Duration.ofMinutes(1));
    }

    /** {@code limit} bounds every command. */
    static GitExecutable of(Path home, Duration limit) throws IOException {
        return new GitExecutable(locate(System.getenv("PATH")), home, limit);
    }

    private GitExecutable(Path executable, Path home, Duration limit) throws IOException {
        this.executable = executable;
        this.home = Files.createDirectories(home);
        this.limit = limit;
        // No background maintenance: it would rewrite the objects and references a test looks at.
        this.configuration = Files.writeString(home.resolve("isolated.gitconfig"),
                "[gc]\n\tauto = 0\n[maintenance]\n\tauto = false\n");
    }

    static Path locate(String searchPath) {
        for (String directory : (searchPath == null ? "" : searchPath).split(File.pathSeparator)) {
            if (directory.isBlank()) continue;
            Path candidate = Path.of(directory, WINDOWS ? "git.exe" : "git");
            if (Files.isRegularFile(candidate) && Files.isExecutable(candidate)) return candidate.toAbsolutePath();
        }
        throw new AssertionError("no git executable on the PATH: install Git 2.29 or later, this test is never skipped");
    }

    /** Creates a repository in {@code format} ({@code sha1} or {@code sha256}), whatever the default of Git is. */
    Path init(Path root, String format) throws Exception {
        run(Files.createDirectories(root), "init", "--quiet", "--initial-branch=main", "--object-format=" + format);
        return root;
    }

    void commit(Path root, String file) throws Exception {
        Files.writeString(root.resolve(file), "content of " + file + "\n");
        run(root, "add", "--", file);
        run(root, "commit", "--quiet", "--message", "add " + file);
    }

    String head(Path root) throws Exception {
        return run(root, "rev-parse", "HEAD").strip();
    }

    String run(Path directory, String... arguments) throws Exception {
        List<String> command = new ArrayList<>(List.of(executable.toString()));
        command.addAll(List.of(arguments));
        ProcessBuilder builder = new ProcessBuilder(command).directory(directory.toFile()).redirectErrorStream(true);
        String systemRoot = System.getenv("SystemRoot");
        String date = "@" + (FIRST_SECOND + 60L * commands++) + " +0000";
        Map<String, String> environment = builder.environment();
        environment.clear();
        if (systemRoot != null) environment.put("SystemRoot", systemRoot);
        environment.putAll(Map.of(
                "PATH", executable.getParent().toString(),
                "HOME", home.toString(),
                "LC_ALL", "C",
                "GIT_CONFIG_NOSYSTEM", "1",
                // A Git that creates reftable repositories by default would leave no packed-refs file.
                "GIT_DEFAULT_REF_FORMAT", "files",
                "GIT_CONFIG_GLOBAL", configuration.toString()));
        environment.putAll(Map.of(
                "GIT_AUTHOR_NAME", "Dev", "GIT_AUTHOR_EMAIL", "dev@example.invalid", "GIT_AUTHOR_DATE", date,
                "GIT_COMMITTER_NAME", "Dev", "GIT_COMMITTER_EMAIL", "dev@example.invalid", "GIT_COMMITTER_DATE", date));
        String name = "git " + String.join(" ", arguments);
        // A file, not a pipe: reading a pipe to its end would wait for the process without any limit.
        Path file = home.resolve("output-" + commands + ".txt");
        Process process = builder.redirectOutput(file.toFile()).start();
        if (!process.waitFor(limit.toMillis(), TimeUnit.MILLISECONDS)) {
            boolean stopped = stop(process, file);
            throw new AssertionError(name + " did not end within " + limit
                    + (stopped ? " and was stopped" : " and could not be stopped"));
        }
        String output = Files.readString(file);
        assertEquals(0, process.exitValue(), name + ": " + output);
        return output;
    }

    /** Stops the process and its children; Windows keeps the output file locked for a moment after they end. */
    private static boolean stop(Process process, Path output) throws InterruptedException {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        boolean stopped = process.destroyForcibly().waitFor(10, TimeUnit.SECONDS);
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
        while (true) {
            try {
                Files.deleteIfExists(output);
                return stopped;
            } catch (IOException locked) {
                if (System.nanoTime() >= deadline) return false;
                Thread.sleep(10);
            }
        }
    }
}
