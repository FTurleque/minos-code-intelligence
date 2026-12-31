package com.minos.storage.postgresql.support;

import com.minos.diagnostics.StorageOpenFailure;
import com.minos.storage.StorageBackendConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.lang.reflect.InvocationTargetException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * The PostgreSQL driver is the one of the class loader that loaded MINOS (ADR 0042, point 6). MINOS and the driver
 * live in an isolated loader, as in a Java host, and the thread context class loader sees neither; no server is needed.
 *
 * <p>The code {@code POSTGRES_UNREACHABLE} proves nothing here: {@code DriverManager} reports a missing driver with the
 * same SQL state as a refused connection. The class of the failure and its loader do. Each test judges the first
 * opening of a new loader, because a driver that is already loaded there would hide the defect.</p>
 */
class PostgresDriverLoadingTest {

    private static final String DRIVER = "org.postgresql.Driver";

    @TempDir Path home;

    @Test
    void theFirstConnectionUsesTheDriverOfTheLoaderOfMinos() throws Exception {
        try (URLClassLoader minos = isolatedMinos()) {
            assertRefusedByTheDriverOf(minos, firstConnectionFailure(minos));
        }
    }

    /** Positive control of the harness: this one passes even when the driver is looked up by {@code DriverManager}. */
    @Test
    void aDriverAlreadyLoadedByTheLoaderOfMinosReportsTheSameRefusal() throws Exception {
        try (URLClassLoader minos = isolatedMinos()) {
            Class.forName(DRIVER, true, minos);
            assertRefusedByTheDriverOf(minos, firstConnectionFailure(minos));
        }
    }

    @Test
    void aDriverThatDoesNotRecognizeTheUrlIsNotAnUnreachableServer() throws Exception {
        String url = "jdbc:postgresql://127.0.0.1:5432/minos";
        StorageBackendConfiguration configuration =
                new StorageBackendConfiguration("postgresql", home, url, "minos", "fixture-value", null);
        try (PostgresConnectionFactory connections = new PostgresConnectionFactory(configuration, 1,
                Duration.ofSeconds(1), 1, 1, (jdbcUrl, properties) -> null, System::nanoTime)) {
            StorageOpenFailure failure = assertThrows(StorageOpenFailure.class,
                    () -> new PostgresSchemaMigrator(connections).migrate());

            assertEquals("unable to initialize MINOS PostgreSQL backend (POSTGRES_OPEN_FAILED)", failure.getMessage());
            SQLException refusal = assertInstanceOf(SQLException.class, failure.getCause());
            assertEquals("the PostgreSQL driver returned no connection", refusal.getMessage());
            assertEquals(0, connections.poolStats().physical(), "no connection may be counted");
        }
    }

    @Test
    void theDriverReceivesTheUrlAndThePropertiesOfTheConfiguration() throws Exception {
        String url = "jdbc:postgresql://127.0.0.1:5432/minos";
        StorageBackendConfiguration configuration =
                new StorageBackendConfiguration("postgresql", home, url, "minos", "fixture-value", "team");
        Map<String, Object> received = new HashMap<>();
        try (PostgresConnectionFactory connections = new PostgresConnectionFactory(configuration, 1,
                Duration.ofSeconds(1), 7, 9, (jdbcUrl, properties) -> {
                    received.put("url", jdbcUrl);
                    properties.forEach((name, value) -> received.put((String) name, value));
                    return null;
                }, System::nanoTime)) {
            assertThrows(SQLException.class, connections::openDedicatedConnection);
        }

        assertEquals(Map.of("url", url, "user", "minos", "password", "fixture-value", "currentSchema", "team,public",
                "connectTimeout", "7", "socketTimeout", "9", "tcpKeepAlive", "true", "ApplicationName", "MINOS"), received);
    }

    private static void assertRefusedByTheDriverOf(ClassLoader minos, Throwable failure) {
        assertEquals("org.postgresql.util.PSQLException", failure.getClass().getName(), failure.toString());
        assertSame(minos, failure.getClass().getClassLoader(), "the driver must be the one MINOS was loaded with");
        assertFalse(failure.getMessage().contains("No suitable driver"), failure.getMessage());
        assertEquals("08001", ((SQLException) failure).getSQLState());
    }

    /** What the pool of {@code minos} reports for a closed local port, under a context loader that sees no driver. */
    private Throwable firstConnectionFailure(ClassLoader minos) throws Exception {
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        thread.setContextClassLoader(ClassLoader.getPlatformClassLoader());
        // A bound socket that does not listen keeps its port closed, and reserved, for the whole attempt.
        try (Socket closedPort = new Socket()) {
            closedPort.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
            String url = "jdbc:postgresql://127.0.0.1:" + closedPort.getLocalPort() + "/minos";
            Class<?> configurationType = minos.loadClass(StorageBackendConfiguration.class.getName());
            Object configuration = configurationType
                    .getConstructor(String.class, Path.class, String.class, String.class, String.class, String.class)
                    .newInstance("postgresql", home, url, "minos", "fixture-value", null);
            Class<?> factoryType = minos.loadClass(PostgresConnectionFactory.class.getName());
            assertSame(minos, factoryType.getClassLoader());
            try (AutoCloseable connections = (AutoCloseable) factoryType.getConstructor(configurationType)
                    .newInstance(configuration)) {
                return assertThrows(InvocationTargetException.class,
                        () -> factoryType.getMethod("openDedicatedConnection").invoke(connections)).getCause();
            }
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    /** A loader with the storage module, the engine, the domain and the driver, whose parent sees none of them. */
    private static URLClassLoader isolatedMinos() throws ClassNotFoundException {
        URL[] classpath = List.of(PostgresConnectionFactory.class, StorageBackendConfiguration.class,
                        StorageOpenFailure.class, Class.forName(DRIVER)).stream()
                .map(type -> type.getProtectionDomain().getCodeSource().getLocation())
                .distinct()
                .toArray(URL[]::new);
        return new URLClassLoader(classpath, ClassLoader.getPlatformClassLoader());
    }
}
