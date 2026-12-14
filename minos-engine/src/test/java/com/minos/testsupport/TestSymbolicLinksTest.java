package com.minos.testsupport;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.opentest4j.TestAbortedException;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileAlreadyExistsException;
import java.nio.file.FileSystemException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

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
    void aCreatedLinkReceivesTheGivenPaths(@TempDir Path temp) {
        List<Path> received = new ArrayList<>();
        assertDoesNotThrow(() -> TestSymbolicLinks.createOrSkip(temp.resolve("link"), temp, "Linux",
                (link, target) -> received.addAll(List.of(link, target))));
        assertEquals(List.of(temp.resolve("link"), temp), received);
    }
}
