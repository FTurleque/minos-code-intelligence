package com.minos.storage;

import com.minos.diagnostics.StorageOpenCause;
import com.minos.diagnostics.StorageOpenFailure;
import com.minos.testsupport.TestSymbolicLinks;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StorageBackendConfigurationTest {
    private static final String MANAGED_LOOPBACK_URL = "jdbc:postgresql://127.0.0.1:5432/minos";
    private static final Path HOME = Path.of("target/test-minos-home");

    /**
     * The native MINOS home written by a 1.3.0 installation with PostgreSQL managed by Docker: the managed backend
     * is selected but its connection settings live only in the Docker data folder.
     */
    private static Properties managedPostgresqlWithoutUrl() {
        Properties file = new Properties();
        file.setProperty(StorageBackendConfiguration.BACKEND_PROPERTY, "postgresql");
        file.setProperty(StorageBackendConfiguration.POSTGRES_MANAGED_PROPERTY, "true");
        return file;
    }

    @Test
    void aManagedPostgresqlWithoutUrlIsRefusedOutsideDockerWithTheRemedy() {
        MinosRuntimeSettings settings = MinosRuntimeSettings.testing(
                HOME, managedPostgresqlWithoutUrl(), Map.of(), new Properties());

        IOException refusal = assertThrows(IOException.class, () -> StorageBackendConfiguration.resolve(settings));

        assertTrue(refusal.getMessage().contains("MINOS_RUNTIME_LOCATION=docker"), refusal.getMessage());
        assertTrue(refusal.getMessage().contains("minos.storage.backend=local"), refusal.getMessage());
        assertFalse(refusal.getMessage().contains(HOME.toAbsolutePath().toString()), "no absolute path");
    }

    @Test
    void theSameConfigurationIsResolvedInsideDocker() throws IOException {
        MinosRuntimeSettings settings = MinosRuntimeSettings.testing(
                HOME, managedPostgresqlWithoutUrl(), Map.of("MINOS_RUNTIME_LOCATION", "docker"), new Properties());

        StorageBackendConfiguration value = StorageBackendConfiguration.resolve(settings);

        assertTrue(value.postgresql());
        assertTrue(value.postgresManaged());
    }

    @Test
    void aManagedPostgresqlWithAUrlIsResolvedOutsideDocker() throws IOException {
        Properties file = managedPostgresqlWithoutUrl();
        file.setProperty(StorageBackendConfiguration.POSTGRES_URL_PROPERTY, MANAGED_LOOPBACK_URL);
        MinosRuntimeSettings settings = MinosRuntimeSettings.testing(HOME, file, Map.of(), new Properties());

        StorageBackendConfiguration value = StorageBackendConfiguration.resolve(settings);

        assertTrue(value.postgresManaged());
        assertEquals(MANAGED_LOOPBACK_URL, value.postgresUrl());
    }

    @Test
    void anUnknownRuntimeLocationIsRefusedForAManagedPostgresqlWithoutUrl() {
        MinosRuntimeSettings settings = MinosRuntimeSettings.testing(
                HOME, managedPostgresqlWithoutUrl(), Map.of("MINOS_RUNTIME_LOCATION", "podman"), new Properties());

        IllegalArgumentException refusal = assertThrows(IllegalArgumentException.class,
                () -> StorageBackendConfiguration.resolve(settings));

        assertTrue(refusal.getMessage().contains("podman"), refusal.getMessage());
    }

    @Test
    void defaultsToHistoricalLocalBackend() throws IOException {
        StorageBackendConfiguration value = StorageBackendConfiguration.resolve(
                Path.of("target/test-minos-home"), Map.of(), new Properties());
        assertEquals("local", value.backend());
        assertFalse(value.postgresql());
        assertEquals("minos", value.postgresSchema());
        assertFalse(value.postgresManaged());
    }

    @Test
    void resolvesPostgresqlWithoutLeakingPasswordInDiagnostics() throws IOException {
        Properties properties = new Properties();
        properties.setProperty(StorageBackendConfiguration.BACKEND_PROPERTY, "postgresql");
        properties.setProperty(StorageBackendConfiguration.POSTGRES_URL_PROPERTY,
                "jdbc:postgresql://localhost:5432/minos?sslmode=verify-full&token=url-secret");
        properties.setProperty(StorageBackendConfiguration.POSTGRES_USER_PROPERTY, "minos_user");
        properties.setProperty(StorageBackendConfiguration.POSTGRES_PASSWORD_PROPERTY, "super-secret-value");
        properties.setProperty(StorageBackendConfiguration.POSTGRES_SCHEMA_PROPERTY, "minos_ci");

        StorageBackendConfiguration value = StorageBackendConfiguration.resolve(
                Path.of("target/test-minos-home"), Map.of(), properties);

        assertTrue(value.postgresql());
        assertEquals("minos_ci", value.postgresSchema());
        assertFalse(value.safeDescription().contains("super-secret-value"));
        assertFalse(value.safeDescription().contains("url-secret"));
        assertFalse(value.safeDescription().contains("sslmode"));
        assertEquals(
                "backend=postgresql url=jdbc:postgresql://localhost:5432/minos user=minos_user schema=minos_ci managed=false",
                value.safeDescription());
    }

    /** The diagnostic never adds a second pair of brackets to a host that already has them (`[[::1]]`). */
    @Test
    void anIpv6HostCarriesASinglePairOfBracketsInTheDiagnostics() throws IOException {
        assertEquals("jdbc:postgresql://[::1]:5432/minos",
                StorageBackendConfiguration.safePostgresUrl("jdbc:postgresql://[::1]:5432/minos"));
        assertEquals("jdbc:postgresql://[2001:db8::1]/minos",
                StorageBackendConfiguration.safePostgresUrl(
                        "jdbc:postgresql://[2001:db8::1]/minos?sslmode=verify-full&token=url-secret"));
        assertEquals("jdbc:postgresql://db.example.com:5432/minos",
                StorageBackendConfiguration.safePostgresUrl("jdbc:postgresql://db.example.com:5432/minos?x=1"));

        Properties properties = new Properties();
        properties.setProperty(StorageBackendConfiguration.BACKEND_PROPERTY, "postgresql");
        properties.setProperty(StorageBackendConfiguration.POSTGRES_URL_PROPERTY,
                "jdbc:postgresql://[::1]:5432/minos?token=url-secret");
        properties.setProperty(StorageBackendConfiguration.POSTGRES_USER_PROPERTY, "minos_user");
        properties.setProperty(StorageBackendConfiguration.POSTGRES_PASSWORD_PROPERTY, "super-secret-value");
        StorageBackendConfiguration value = StorageBackendConfiguration.resolve(
                Path.of("target/test-minos-home"), Map.of(), properties);

        assertTrue(value.safeDescription().contains("url=jdbc:postgresql://[::1]:5432/minos "),
                value.safeDescription());
        assertFalse(value.safeDescription().contains("[["));
        assertFalse(value.safeDescription().contains("url-secret"));
        assertFalse(value.safeDescription().contains("super-secret-value"));
    }

    @Test
    void toStringNeverExposesPostgresPassword() throws IOException {
        Properties properties = new Properties();
        properties.setProperty(StorageBackendConfiguration.BACKEND_PROPERTY, "postgresql");
        properties.setProperty(StorageBackendConfiguration.POSTGRES_URL_PROPERTY,
                "jdbc:postgresql://localhost:5432/minos?sslmode=verify-full&token=url-secret");
        properties.setProperty(StorageBackendConfiguration.POSTGRES_USER_PROPERTY, "minos_user");
        properties.setProperty(StorageBackendConfiguration.POSTGRES_PASSWORD_PROPERTY, "super-secret-value");
        properties.setProperty(StorageBackendConfiguration.POSTGRES_SCHEMA_PROPERTY, "minos_ci");

        StorageBackendConfiguration value = StorageBackendConfiguration.resolve(
                Path.of("target/test-minos-home"), Map.of(), properties);
        StorageBackendConfiguration same = StorageBackendConfiguration.resolve(
                Path.of("target/test-minos-home"), Map.of(), properties);

        assertEquals("super-secret-value", value.postgresPassword());
        assertFalse(value.toString().contains("super-secret-value"), "toString leaks the password");
        assertFalse(value.toString().contains("url-secret"), "toString leaks the URL secret");
        String exceptionMessage = new IllegalStateException("bad config: " + value).getMessage();
        assertFalse(exceptionMessage.contains("super-secret-value"));
        assertTrue(value.toString().contains("backend=postgresql"));
        assertEquals(
                "backend=postgresql url=jdbc:postgresql://localhost:5432/minos user=minos_user schema=minos_ci managed=false",
                value.safeDescription());
        assertEquals(value, same);
        assertEquals(value.hashCode(), same.hashCode());
    }

    @Test
    void resolvesManagedPostgresqlFlagStrictly() throws IOException {
        Properties properties = new Properties();
        properties.setProperty(StorageBackendConfiguration.BACKEND_PROPERTY, "postgresql");
        properties.setProperty(StorageBackendConfiguration.POSTGRES_MANAGED_PROPERTY, "true");
        properties.setProperty(StorageBackendConfiguration.POSTGRES_URL_PROPERTY, MANAGED_LOOPBACK_URL);
        StorageBackendConfiguration value = StorageBackendConfiguration.resolve(
                Path.of("target/test-minos-home"), Map.of(), properties);
        assertTrue(value.postgresManaged());

        properties.setProperty(StorageBackendConfiguration.POSTGRES_MANAGED_PROPERTY, "sometimes");
        assertThrows(IllegalArgumentException.class, () -> StorageBackendConfiguration.resolve(
                Path.of("target/test-minos-home"), Map.of(), properties));
    }

    @Test
    void resolvesPasswordFromFileWithoutPuttingItInMainConfiguration() throws IOException {
        Path home = Files.createTempDirectory("minos-storage-settings-");
        Path secret = home.resolve("secrets/postgres.password");
        Files.createDirectories(secret.getParent());
        Files.writeString(secret, "file-secret\n");
        Properties file = new Properties();
        file.setProperty(StorageBackendConfiguration.BACKEND_PROPERTY, "postgresql");
        file.setProperty(StorageBackendConfiguration.POSTGRES_PASSWORD_FILE_PROPERTY, "secrets/postgres.password");
        MinosRuntimeSettings settings = MinosRuntimeSettings.testing(home, file, Map.of(), new Properties());

        StorageBackendConfiguration value = StorageBackendConfiguration.resolve(settings);

        assertEquals("file-secret", value.postgresPassword());
        assertFalse(value.safeDescription().contains("file-secret"));
    }

    /**
     * A minos.properties saved by Windows PowerShell 5.1 (Out-File -Encoding utf8) starts with a byte order mark,
     * which must not hide the first property: minos.storage.backend=postgresql must not turn into local storage.
     * The bytes EF BB BF are written explicitly.
     */
    @Test
    void aSettingsFileWithALeadingByteOrderMarkStillSelectsPostgresql() throws IOException {
        Path home = Files.createTempDirectory("minos-storage-bom-");
        Path config = home.resolve(MinosRuntimeSettings.CONFIG_DIRECTORY).resolve(MinosRuntimeSettings.CONFIG_FILE);
        Files.createDirectories(config.getParent());
        byte[] bom = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};
        byte[] body = (StorageBackendConfiguration.BACKEND_PROPERTY + "=postgresql\r\n"
                + StorageBackendConfiguration.POSTGRES_MANAGED_PROPERTY + "=true\r\n"
                + StorageBackendConfiguration.POSTGRES_URL_PROPERTY + "=" + MANAGED_LOOPBACK_URL + "\r\n")
                .getBytes(java.nio.charset.StandardCharsets.UTF_8);
        byte[] content = new byte[bom.length + body.length];
        System.arraycopy(bom, 0, content, 0, bom.length);
        System.arraycopy(body, 0, content, bom.length, body.length);
        Files.write(config, content);

        StorageBackendConfiguration value = StorageBackendConfiguration.resolve(MinosRuntimeSettings.load(home));

        assertTrue(value.postgresql(), "the first property of a file with a byte order mark must not be lost");
        assertTrue(value.postgresManaged());
    }

    @Test
    void aRelativeSecretWithALeadingByteOrderMarkIsReadWithoutIt() throws IOException {
        Path home = Files.createTempDirectory("minos-storage-bom-secret-");
        Path secret = home.resolve("secrets/postgres.password");
        Files.createDirectories(secret.getParent());
        byte[] bytes = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF, 'f', 'i', 'l', 'e', '-', 's', 'e', 'c', 'r', 'e', 't', '\n'};
        Files.write(secret, bytes);
        Properties file = new Properties();
        file.setProperty(StorageBackendConfiguration.BACKEND_PROPERTY, "postgresql");
        file.setProperty(StorageBackendConfiguration.POSTGRES_PASSWORD_FILE_PROPERTY, "secrets/postgres.password");

        StorageBackendConfiguration value = StorageBackendConfiguration.resolve(
                MinosRuntimeSettings.testing(home, file, Map.of(), new Properties()));

        assertEquals("file-secret", value.postgresPassword());
    }

    @Test
    void rejectsRelativeSecretPathTraversalOutsideMinosHome() throws IOException {
        Path parent = Files.createTempDirectory("minos-secret-traversal-");
        Path home = Files.createDirectories(parent.resolve("home"));
        Path outside = parent.resolve("outside.password");
        Files.writeString(outside, "outside-secret\n");
        Properties file = postgresPasswordFile(home.relativize(outside).toString());
        MinosRuntimeSettings settings = MinosRuntimeSettings.testing(home, file, Map.of(), new Properties());

        String detail = passwordFileRefusal(settings).getCause().getMessage();

        assertTrue(detail.contains("must stay inside MINOS_HOME"), detail);
        assertTrue(detail.endsWith(": outside.password"), detail);
        assertFalse(detail.contains(parent.toString()), detail);
    }

    @Test
    void rejectsRelativeSecretSymlinkThatEscapesMinosHomeWhenSupported() throws IOException {
        Path parent = Files.createTempDirectory("minos-secret-symlink-");
        Path home = Files.createDirectories(parent.resolve("home"));
        Path secretDirectory = Files.createDirectories(home.resolve("secrets"));
        Path outside = parent.resolve("outside.password");
        Files.writeString(outside, "outside-secret\n");
        Path link = secretDirectory.resolve("postgres.password");
        TestSymbolicLinks.createOrSkip(link, outside);
        Properties file = postgresPasswordFile("secrets/postgres.password");
        MinosRuntimeSettings settings = MinosRuntimeSettings.testing(home, file, Map.of(), new Properties());

        String detail = passwordFileRefusal(settings).getCause().getMessage();

        assertTrue(detail.contains("escapes MINOS_HOME through a symbolic link"), detail);
        assertTrue(detail.endsWith(": postgres.password"), detail);
        assertFalse(detail.contains(home.toString()), detail);
    }

    @Test
    void rejectsRelativeSecretThroughSymlinkedAncestorEvenWhenTargetStaysInsideHome() throws IOException {
        Path home = Files.createTempDirectory("minos-secret-ancestor-link-");
        Path physicalSecretDirectory = Files.createDirectories(home.resolve("physical-secrets"));
        Files.writeString(physicalSecretDirectory.resolve("postgres.password"), "inside-secret\n");
        Path linkedDirectory = home.resolve("secrets");
        TestSymbolicLinks.createOrSkip(linkedDirectory, physicalSecretDirectory);
        Properties file = postgresPasswordFile("secrets/postgres.password");
        MinosRuntimeSettings settings = MinosRuntimeSettings.testing(home, file, Map.of(), new Properties());

        assertThrows(IOException.class, () -> StorageBackendConfiguration.resolve(settings));
    }

    @Test
    void allowsExplicitAbsoluteSecretFileOutsideMinosHome() throws IOException {
        Path parent = Files.createTempDirectory("minos-secret-absolute-");
        Path home = Files.createDirectories(parent.resolve("home"));
        Path outside = parent.resolve("mounted-secret.password").toAbsolutePath();
        Files.writeString(outside, "mounted-secret\n");
        Properties file = postgresPasswordFile(outside.toString());
        MinosRuntimeSettings settings = MinosRuntimeSettings.testing(home, file, Map.of(), new Properties());

        StorageBackendConfiguration value = StorageBackendConfiguration.resolve(settings);

        assertEquals("mounted-secret", value.postgresPassword());
    }

    /** The code is the same for every defect: the operator corrects them at the same place. */
    @Test
    void everyDefectOfThePasswordFileHasTheSameCodeAndAPublicMessageWithoutTheFile() throws IOException {
        Path parent = Files.createTempDirectory("minos-password-file-defects-");
        Path home = Files.createDirectories(parent.resolve("home"));
        Path files = Files.createDirectories(home.resolve("files"));
        Files.writeString(files.resolve("empty"), " \n");
        Files.createDirectories(files.resolve("directory"));
        Files.writeString(files.resolve("oversized"), "x".repeat(64 * 1024 + 1));
        Files.write(files.resolve("malformed"), new byte[]{'f', 'i', 'x', (byte) 0xc3, (byte) 0x28});
        Files.writeString(parent.resolve("outside"), "fixture-value\n");
        Map<String, String> defects = new LinkedHashMap<>();
        for (String name : new String[]{"absent", "empty", "directory", "oversized", "malformed"}) {
            defects.put("relative " + name, "files/" + name);
            defects.put("absolute " + name, files.resolve(name).toAbsolutePath().toString());
        }
        defects.put("relative path that leaves MINOS_HOME", "../outside");
        defects.put("value that is not a path", "files/not\0a-path");

        defects.forEach((defect, path) -> {
            StorageOpenFailure failure = passwordFileRefusal(MinosRuntimeSettings.testing(
                    home, postgresPasswordFile(path), Map.of(), new Properties()));

            assertEquals("unable to initialize MINOS PostgreSQL backend (POSTGRES_CREDENTIAL_FILE_UNAVAILABLE)",
                    failure.getMessage(), defect);
            assertNotNull(failure.getCause(), defect);
            for (Throwable cause = failure.getCause(); cause != null; cause = cause.getCause()) {
                String text = String.valueOf(cause.getMessage());
                assertFalse(text.contains(parent.toString()) || text.contains("a-path"), defect + " is named by " + cause);
            }
        });
    }

    @Test
    void onlyAPasswordFileThatIsNotAPathIsAnInvalidSetting() throws IOException {
        Path home = Files.createTempDirectory("minos-password-file-setting-");

        Throwable notAPath = passwordFileRefusal(MinosRuntimeSettings.testing(
                home, postgresPasswordFile("files/not\0a-path"), Map.of(), new Properties())).getCause();
        Throwable absent = passwordFileRefusal(MinosRuntimeSettings.testing(
                home, postgresPasswordFile("files/absent"), Map.of(), new Properties())).getCause();

        assertEquals(IllegalArgumentException.class, notAPath.getClass());
        assertEquals("configured MINOS secret file is not a valid path", notAPath.getMessage());
        assertFalse(absent instanceof IllegalArgumentException, "the setting is valid, the file is not there");
    }

    @Test
    void aDirectPasswordPrevailsOverAnUnusablePasswordFile() throws IOException {
        Path home = Files.createTempDirectory("minos-password-precedence-");
        Properties file = postgresPasswordFile("files/absent");
        file.setProperty(StorageBackendConfiguration.POSTGRES_PASSWORD_PROPERTY, "fixture-value");

        StorageBackendConfiguration value = StorageBackendConfiguration.resolve(
                MinosRuntimeSettings.testing(home, file, Map.of(), new Properties()));

        assertEquals("fixture-value", value.postgresPassword());
    }

    @Test
    void rejectsMalformedUtf8InRelativeSecretFile() throws IOException {
        Path home = Files.createTempDirectory("minos-secret-malformed-relative-");
        Path secret = home.resolve("secrets/postgres.password");
        Files.createDirectories(secret.getParent());
        Files.write(secret, new byte[]{(byte) 0xc3, (byte) 0x28});
        MinosRuntimeSettings settings = MinosRuntimeSettings.testing(
                home, postgresPasswordFile("secrets/postgres.password"), Map.of(), new Properties());

        assertThrows(IOException.class, () -> StorageBackendConfiguration.resolve(settings));
    }

    @Test
    void rejectsMalformedUtf8InExplicitAbsoluteSecretFile() throws IOException {
        Path parent = Files.createTempDirectory("minos-secret-malformed-absolute-");
        Path home = Files.createDirectories(parent.resolve("home"));
        Path secret = parent.resolve("mounted-secret.password").toAbsolutePath();
        Files.write(secret, new byte[]{(byte) 0xc3, (byte) 0x28});
        MinosRuntimeSettings settings = MinosRuntimeSettings.testing(
                home, postgresPasswordFile(secret.toString()), Map.of(), new Properties());

        assertThrows(IOException.class, () -> StorageBackendConfiguration.resolve(settings));
    }

    @Test
    void fileSettingsRemainScopedToEachHomeAndNeverMutateJvmProperties() throws IOException {
        String property = "minos.test.homeScopedSetting";
        String environment = "MINOS_TEST_HOME_SCOPED_SETTING";
        String previous = System.getProperty(property);
        try {
            System.clearProperty(property);
            Path firstHome = Files.createTempDirectory("minos-settings-home-a-");
            Path secondHome = Files.createTempDirectory("minos-settings-home-b-");
            writeSetting(firstHome, property, "alpha");
            writeSetting(secondHome, property, "beta");

            MinosRuntimeSettings first = MinosRuntimeSettings.load(firstHome);
            MinosRuntimeSettings second = MinosRuntimeSettings.load(secondHome);

            assertEquals("alpha", first.value(property, environment));
            assertEquals("beta", second.value(property, environment));
            assertNull(System.getProperty(property), "loading file settings must not mutate JVM-global state");
        } finally {
            if (previous == null) System.clearProperty(property);
            else System.setProperty(property, previous);
        }
    }

    @Test
    void rejectsUnsafeSqlSchemaIdentifiers() {
        Properties properties = new Properties();
        properties.setProperty(StorageBackendConfiguration.POSTGRES_SCHEMA_PROPERTY, "minos;drop schema public");
        assertThrows(IllegalArgumentException.class, () -> StorageBackendConfiguration.resolve(
                Path.of("target/test-minos-home"), Map.of(), properties));
    }

    private static StorageOpenFailure passwordFileRefusal(MinosRuntimeSettings settings) {
        StorageOpenFailure failure = assertThrows(StorageOpenFailure.class,
                () -> StorageBackendConfiguration.resolve(settings));
        assertEquals(StorageOpenCause.POSTGRES_CREDENTIAL_FILE_UNAVAILABLE, failure.openCause());
        return failure;
    }

    private static Properties postgresPasswordFile(String path) {
        Properties file = new Properties();
        file.setProperty(StorageBackendConfiguration.BACKEND_PROPERTY, "postgresql");
        file.setProperty(StorageBackendConfiguration.POSTGRES_PASSWORD_FILE_PROPERTY, path);
        return file;
    }

    private static void writeSetting(Path home, String property, String value) throws IOException {
        Path config = home.resolve(MinosRuntimeSettings.CONFIG_DIRECTORY).resolve(MinosRuntimeSettings.CONFIG_FILE);
        Files.createDirectories(config.getParent());
        Files.writeString(config, property + "=" + value + "\n");
    }
}
