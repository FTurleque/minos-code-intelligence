package com.minos.integration.git;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Creates the special files of a test on a Unix system, with the {@code mkfifo} of the system, never of the PATH. */
final class NamedPipes {

    private NamedPipes() {
    }

    static void create(Path pipe) throws Exception {
        Path mkfifo = Stream.of(Path.of("/usr/bin/mkfifo"), Path.of("/bin/mkfifo"))
                .filter(Files::isExecutable)
                .findFirst()
                .orElseThrow(() -> new AssertionError("no mkfifo in /usr/bin nor in /bin; this test is never skipped"));
        assertEquals(0, new ProcessBuilder(mkfifo.toString(), pipe.toString()).inheritIO().start().waitFor());
    }
}
