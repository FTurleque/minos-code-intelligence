package com.minos.testsupport;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.TestAbortedException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TestSymbolicLinksTest {

    private static final TestSymbolicLinks.LinkCreation REFUSED = (link, target) -> {
        throw new FileSystemException("link", "target", "a required privilege is not held by the client");
    };

    @Test
    void aRefusedLinkSkipsTheTestOnWindows(@TempDir Path temp) {
        assertThrows(TestAbortedException.class, () -> TestSymbolicLinks.createOrSkip(
                temp.resolve("link"), temp, "Windows 11", REFUSED));
        assertThrows(TestAbortedException.class, () -> TestSymbolicLinks.createOrSkip(
                temp.resolve("link"), temp, "Windows Server 2022", (link, target) -> {
                    throw new UnsupportedOperationException();
                }));
    }

    @Test
    void aRefusedLinkFailsTheTestEverywhereElse(@TempDir Path temp) {
        for (String os : new String[] {"Linux", "Mac OS X"}) {
            assertThrows(AssertionError.class, () -> TestSymbolicLinks.createOrSkip(
                    temp.resolve("link"), temp, os, REFUSED));
        }
    }

    @Test
    void anOccupiedLinkPathIsAFixtureErrorOnEverySystem(@TempDir Path temp) {
        assertThrows(UncheckedIOException.class, () -> TestSymbolicLinks.createOrSkip(
                temp.resolve("link"), temp, "Windows 11", (link, target) -> {
                    throw new FileAlreadyExistsException("link");
                }));
    }

    @Test
    void theSupportCheckLeavesNothingBehind(@TempDir Path temp) throws IOException {
        List<Path> probed = new ArrayList<>();
        assertDoesNotThrow(() -> TestSymbolicLinks.requireSupport(temp, "Linux",
                (link, target) -> probed.add(Files.createFile(link))));
        assertEquals(1, probed.size());
        assertDirectoryIsEmpty(temp);
    }

    @Test
    void aRefusedSupportCheckSkipsOnWindowsAndFailsElsewhere(@TempDir Path temp) throws IOException {
        assertThrows(TestAbortedException.class,
                () -> TestSymbolicLinks.requireSupport(temp, "Windows 11", REFUSED));
        assertThrows(AssertionError.class, () -> TestSymbolicLinks.requireSupport(temp, "Linux", REFUSED));
        assertDirectoryIsEmpty(temp);
    }

    @Test
    void aFixtureErrorOfTheSupportCheckIsNeverSkipped(@TempDir Path temp) throws IOException {
        assertThrows(UncheckedIOException.class, () -> TestSymbolicLinks.requireSupport(temp, "Windows 11",
                (link, target) -> {
                    throw new NoSuchFileException("link");
                }));
        assertThrows(UncheckedIOException.class,
                () -> TestSymbolicLinks.requireSupport(temp.resolve("absent"), "Windows 11", REFUSED));
        assertDirectoryIsEmpty(temp);
    }

    private static void assertDirectoryIsEmpty(Path directory) throws IOException {
        try (Stream<Path> entries = Files.list(directory)) {
            assertEquals(List.of(), entries.toList());
        }
    }

    @Test
    void aCreatedLinkReceivesTheGivenPaths(@TempDir Path temp) {
        List<Path> received = new ArrayList<>();
        assertDoesNotThrow(() -> TestSymbolicLinks.createOrSkip(temp.resolve("link"), temp, "Linux",
                (link, target) -> received.addAll(List.of(link, target))));
        assertEquals(List.of(temp.resolve("link"), temp), received);
    }
}
