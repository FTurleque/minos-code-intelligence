package com.minos.storage;

import com.minos.diagnostics.StorageOpenCause;
import com.minos.diagnostics.StorageOpenFailure;
import com.minos.testsupport.TestSymbolicLinks;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

/**
 * An absolute secret path is an explicit operator escape hatch for a mounted secret store: the file is
 * read from one no-follow open, a link is refused, and no failure -- an exception message ends up in a
 * log -- names the path of the secret.
 */
class AbsoluteSecretFileTest {

    /** The message is built from a code: the text of the refusal is in the chained causes, which a journal may keep. */
    private static void assertNamesNoPath(IOException failure, Path directory) {
        assertNotNull(failure.getCause(), "the text of the refusal is kept in the cause");
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            assertFalse(String.valueOf(cause.getMessage()).contains(directory.toString()), "a path is named by " + cause);
        }
    }

    private static StorageBackendConfiguration resolve(Path home, Path secret) throws IOException {
        Properties file = new Properties();
        file.setProperty(StorageBackendConfiguration.BACKEND_PROPERTY, "postgresql");
        file.setProperty(StorageBackendConfiguration.POSTGRES_PASSWORD_FILE_PROPERTY, secret.toString());
        return StorageBackendConfiguration.resolve(MinosRuntimeSettings.testing(home, file, Map.of(), new Properties()));
    }

    @Test
    void anAbsoluteSecretIsRead(@TempDir Path temp) throws Exception {
        Path secret = Files.writeString(temp.resolve("mounted.password"), "mounted-secret\n");

        assertEquals("mounted-secret", resolve(temp.resolve("home"), secret).postgresPassword());
    }

    /** MINOS-AUD-B08 : un BOM en tete (Windows PowerShell 5.1) s'ajoutait au mot de passe, que PostgreSQL refusait. */
    @Test
    void anAbsoluteSecretWithALeadingByteOrderMarkIsReadWithoutIt(@TempDir Path temp) throws Exception {
        byte[] bytes = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 's', '3', 'c', 'r', 'e', 't', '\r', '\n'};
        Path secret = temp.resolve("bom.password");
        Files.write(secret, bytes);

        assertEquals("s3cret", resolve(temp.resolve("home"), secret).postgresPassword());
    }

    @Test
    void aMissingAbsoluteSecretFailsWithoutNamingItsPath(@TempDir Path temp) {
        Path secret = temp.resolve("absent.password");

        IOException failure = assertThrows(IOException.class, () -> resolve(temp.resolve("home"), secret));

        assertNamesNoPath(failure, temp);
        assertEquals("configured MINOS secret file does not exist", failure.getCause().getMessage());
    }

    @Test
    void anEmptyAbsoluteSecretFailsWithoutNamingItsPath(@TempDir Path temp) throws Exception {
        Path secret = Files.writeString(temp.resolve("empty.password"), "  \n");

        IOException failure = assertThrows(IOException.class, () -> resolve(temp.resolve("home"), secret));

        assertNamesNoPath(failure, temp);
        assertEquals("configured MINOS secret file is empty", failure.getCause().getMessage());
    }

    /** A Kubernetes secret volume: key -> ..data/key, ..data -> a timestamped directory. */
    @Test
    void aLeafLinkToARegularSecretFileIsFollowedForTheOperatorDesignatedPath(@TempDir Path temp) throws Exception {
        Path generation = Files.createDirectories(temp.resolve("..2026_10_01"));
        Files.writeString(generation.resolve("password"), "mounted-secret\n");
        Path data = temp.resolve("..data");
        TestSymbolicLinks.createOrSkip(data, generation.getFileName());
        Path key = temp.resolve("password");
        TestSymbolicLinks.createOrSkip(key, Path.of("..data", "password"));

        assertEquals("mounted-secret", resolve(temp.resolve("home"), key).postgresPassword());
        assertEquals(data.getFileName().toString(), "..data");
    }

    @Test
    void aLeafLinkToADirectoryOrToNothingIsRefusedWithoutNamingAnyPath(@TempDir Path temp) throws Exception {
        Path directory = Files.createDirectories(temp.resolve("a-directory"));
        Path toDirectory = temp.resolve("to-directory");
        TestSymbolicLinks.createOrSkip(toDirectory, directory);
        Path dangling = temp.resolve("dangling");
        TestSymbolicLinks.createOrSkip(dangling, temp.resolve("nothing"));

        for (Path link : new Path[]{toDirectory, dangling}) {
            IOException failure = assertThrows(IOException.class, () -> resolve(temp.resolve("home"), link));
            assertNamesNoPath(failure, temp);
        }
    }

    @Test
    void anAbsoluteSecretThatIsADirectoryIsRefusedWithoutNamingItsPath(@TempDir Path temp) {
        IOException failure = assertThrows(IOException.class, () -> resolve(temp.resolve("home"), temp));

        assertNamesNoPath(failure, temp);
    }

    @Test
    @EnabledOnOs(OS.LINUX)
    void aSecretTheAccountMayNotReadHasTheCodeOfAnUnavailableFile(@TempDir Path temp) throws Exception {
        Path secret = Files.writeString(temp.resolve("denied.password"), "fixture-value\n");
        Files.setPosixFilePermissions(secret, Set.of());
        assumeFalse(Files.isReadable(secret), "this account reads every file (root)");

        StorageOpenFailure failure = assertThrows(StorageOpenFailure.class, () -> resolve(temp.resolve("home"), secret));

        assertEquals(StorageOpenCause.POSTGRES_CREDENTIAL_FILE_UNAVAILABLE, failure.openCause());
        assertEquals("configured MINOS secret file is not readable", failure.getCause().getMessage());
    }
}
