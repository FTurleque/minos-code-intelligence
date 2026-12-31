package com.minos.testsupport;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Runs a main class of the test class path in a child JVM whose heap and duration are bounded. Nothing of the host
 * reaches it: its environment is built from scratch, since a variable read by the JVM could replace the heap asked
 * for, and its home directories are in the directory of the test. Its output goes to a file, so that waiting for its
 * end is what the deadline bounds; a child still running then is killed.
 */
public final class BoundedChildJvm {

    private BoundedChildJvm() {
    }

    /** What the child wrote, once it ended with the code zero. */
    public static String run(Path scratch, String maxHeap, Duration deadline, Class<?> main, String... arguments)
            throws IOException, InterruptedException {
        Path home = Files.createDirectories(scratch.resolve("home"));
        Path output = scratch.resolve("child.log");
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-Xmx" + maxHeap, "-XX:+UseSerialGC", "-XX:+ExitOnOutOfMemoryError",
                "-Duser.home=" + home, "-Dminos.home=" + home.resolve("minos"), "-Djava.io.tmpdir=" + home,
                "-cp", System.getProperty("java.class.path"), main.getName()));
        command.addAll(List.of(arguments));

        ProcessBuilder builder = new ProcessBuilder(command)
                .directory(scratch.toFile())
                .redirectErrorStream(true)
                .redirectOutput(output.toFile());
        Map<String, String> environment = builder.environment();
        // A process of Windows needs the system root to start; it is not a setting of the JVM.
        String systemRoot = System.getenv("SystemRoot");
        environment.clear();
        if (systemRoot != null) environment.put("SystemRoot", systemRoot);
        environment.put("HOME", home.toString());
        environment.put("USERPROFILE", home.toString());

        Process child = builder.start();
        boolean ended = child.waitFor(deadline.toSeconds(), TimeUnit.SECONDS);
        if (!ended) {
            child.destroyForcibly().waitFor();
        }
        String written = Files.readString(output, StandardCharsets.UTF_8);
        if (!ended) throw new AssertionError("the child JVM was still running after " + deadline + ": " + written);
        if (child.exitValue() != 0) {
            throw new AssertionError("the child JVM ended with " + child.exitValue() + ": " + written);
        }
        return written;
    }
}
