package com.minos.testsupport;

import org.junit.jupiter.api.Assumptions;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Symbolic link of a test fixture. A link that cannot be created never lets the test pass: it is counted as skipped
 * on Windows, where creating one needs a privilege (administrator or developer mode), and fails everywhere else.
 */
public final class TestSymbolicLinks {

    private TestSymbolicLinks() {
    }

    public static void createOrSkip(Path link, Path target) {
        createOrSkip(link, target, System.getProperty("os.name", ""), Files::createSymbolicLink);
    }

    /** The system call, replaceable so that both refusals are tested on any host. */
    interface LinkCreation {
        void create(Path link, Path target) throws IOException;
    }

    static void createOrSkip(Path link, Path target, String osName, LinkCreation creation) {
        try {
            creation.create(link, target);
        } catch (FileAlreadyExistsException | NoSuchFileException fixtureError) {
            throw new UncheckedIOException("the test could not create its symbolic link", fixtureError);
        } catch (IOException | UnsupportedOperationException | SecurityException unavailable) {
            if (osName.toLowerCase(Locale.ROOT).startsWith("windows")) {
                Assumptions.abort("symbolic-link creation needs a privilege this Windows account lacks: "
                        + unavailable.getClass().getSimpleName());
            }
            throw new AssertionError("symbolic-link creation must succeed on " + osName, unavailable);
        }
    }
}
