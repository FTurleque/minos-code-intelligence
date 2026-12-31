package com.minos.packaging;

import com.minos.storage.StorageBackend;
import com.minos.storage.StorageBackendConfiguration;
import com.minos.storage.StorageBackendProvider;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The distributed JAR inside a Java host (ADR 0042, point 6): an isolated class loader holds the JAR, and the context
 * class loader of the thread, the platform one, sees no class of MINOS. Every discovery must stay in the isolated loader.
 *
 * <p>Each test creates its own host and judges its first opening: JDBC looks for drivers once per JVM, and a driver
 * already loaded by the same loader would hide a wrong lookup. MINOS is called by reflection only, and the loader of what
 * it returns is checked, because the same classes are also on the classpath of this test.</p>
 */
class ShadedJarEmbeddedHostIT {

    private static final String POSTGRESQL_PROVIDER = "com.minos.storage.postgresql.PostgresStorageBackendProvider";
    private static final String BACKEND_SERVICE = "META-INF/services/com.minos.storage.StorageBackendProvider";

    @TempDir Path temp;

    @Test
    void theLocalApiOpensANewHomeListsNothingAndReleasesIt() throws Exception {
        Path home = temp.resolve("minos-home");
        try (Host host = Host.of(jar())) {
            Object composer = host.type("com.minos.application.MinosApplicationComposers").getMethod("resolve").invoke(null);
            assertEquals("com.minos.bootstrap.DefaultMinosApplicationComposer", composer.getClass().getName());
            assertSame(host.loader, composer.getClass().getClassLoader());

            Class<?> apiType = host.type("com.minos.api.LocalMinosApi");
            try (AutoCloseable api = (AutoCloseable) apiType.getConstructor(Path.class).newInstance(home)) {
                assertEquals(List.of(), apiType.getMethod("listProjects").invoke(api));
                assertTrue(Files.isDirectory(home.resolve("registry")), "the local backend must have opened the home");
            }
        }
        // Windows refuses to delete a file that is still open or locked.
        deleteTree(home);
        assertFalse(Files.exists(home));
    }

    @Test
    void thePostgresqlBackendReportsTheRefusalOfTheDriverOfTheJar() throws Exception {
        // A bound socket that does not listen keeps its port closed, and reserved, for the whole attempt.
        try (Host host = Host.of(jar()); Socket closedPort = new Socket()) {
            closedPort.bind(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0));
            String port = Integer.toString(closedPort.getLocalPort());

            Throwable failure = host.openingFailure("postgresql", temp.resolve("home"),
                    "jdbc:postgresql://127.0.0.1:" + port + "/minos");

            assertEquals("unable to initialize MINOS PostgreSQL backend (POSTGRES_UNREACHABLE)", failure.getMessage());
            // The code alone is not a proof: a missing driver has the same SQL state as a closed port.
            Throwable cause = failure.getCause();
            assertNotNull(cause);
            assertEquals("org.postgresql.util.PSQLException", cause.getClass().getName(), cause.toString());
            assertSame(host.loader, cause.getClass().getClassLoader(), "the driver must be the one of the JAR");
        }
    }

    @Test
    void theAccessControlOfTheJarIsTheOnlyOneDiscovered() throws Exception {
        try (Host host = Host.of(jar())) {
            Method current = host.type("com.minos.io.PlatformAccessControlDiscovery").getDeclaredMethod("current");
            current.setAccessible(true);
            Object accessControl = current.invoke(null);

            // With none or several registered, the discovery answers with a refusing implementation of its own.
            assertEquals("com.minos.runtime.local.acl.WindowsIcaclsAccessControl", accessControl.getClass().getName());
            assertSame(host.loader, accessControl.getClass().getClassLoader());
        }
    }

    @Test
    void theJarDeclaresOnePathIdentityProvider() throws Exception {
        try (Host host = Host.of(jar())) {
            Class<?> port = host.type("com.minos.orchestration.ExecutionPathIdentityProvider");
            List<? extends Class<?>> providers = ServiceLoader.load(port, host.loader).stream()
                    .map(ServiceLoader.Provider::type).toList();

            assertEquals(List.of("com.minos.runtime.local.sandbox.WindowsExecutionPathIdentityProvider"),
                    providers.stream().map(Class::getName).toList());
            assertSame(host.loader, providers.getFirst().getClassLoader());
        }
    }

    @Test
    @EnabledOnOs(OS.WINDOWS)
    void thePathIdentityIsCapturedByTheProviderOfTheJar() throws Exception {
        Path project = Files.createDirectories(temp.resolve("project"));
        try (Host host = Host.of(jar())) {
            Class<?> authorizationType =
                    host.type("com.minos.orchestration.IndexingRuntimePorts$ExecutionPathAuthorization");
            Optional<?> authorization = (Optional<?>) authorizationType
                    .getMethod("tryCapture", Path.class, Path.class).invoke(null, project, project);

            assertTrue(authorization.isPresent(), "the host must not hide the path identity provider of the JAR");
            Optional<?> identity = (Optional<?>) authorizationType.getMethod("projectFileKey")
                    .invoke(authorization.orElseThrow());
            // The prefix is the one of the provider; the identities of the JDK start with "nio:" or "unix:".
            assertTrue(identity.orElseThrow().toString().startsWith("windows:"), identity.toString());
        }
    }

    @Test
    void aJarWithoutItsProviderRefusesPostgresqlAndOpensNoOtherBackend() throws Exception {
        Path home = temp.resolve("home");
        try (Host host = Host.without(BACKEND_SERVICE, jar())) {
            Throwable failure = host.openingFailure("postgresql", home, null);

            assertInstanceOf(IOException.class, failure);
            assertEquals("MINOS storage backend provider is not available: postgresql", failure.getMessage());
            assertFalse(Files.exists(home), "no local storage may be opened instead");
            assertTheLocalBackendOpens(host, home);
        }
    }

    @Test
    void aProviderAddedBesideTheJarIsRefusedByNameAndTheLocalBackendStillOpens() throws Exception {
        Path home = temp.resolve("home");
        try (Host host = Host.of(jar(), classpathEntryWithASecondProvider().toUri().toURL())) {
            Throwable failure = host.openingFailure("postgresql", home, null);

            assertInstanceOf(IOException.class, failure);
            assertEquals("MINOS storage backend postgresql has more than one provider: "
                    + SecondPostgresqlProvider.class.getName() + ", " + POSTGRESQL_PROVIDER, failure.getMessage());
            assertFalse(failure.getMessage().contains(temp.toString()), failure.getMessage());
            assertFalse(Files.exists(home), "no local storage may be opened instead");
            assertTheLocalBackendOpens(host, home);
        }
    }

    private static void assertTheLocalBackendOpens(Host host, Path home) throws Exception {
        try (AutoCloseable backend = (AutoCloseable) host.openStorage("local", home, null)) {
            assertEquals("com.minos.storage.local.LocalStorageBackend", backend.getClass().getName());
            assertSame(host.loader, backend.getClass().getClassLoader());
        }
        assertTrue(Files.isDirectory(home), "the local backend must have created its home");
    }

    /** A directory that declares a second provider of the identifier {@code postgresql}; the JAR is not modified. */
    private Path classpathEntryWithASecondProvider() throws IOException {
        Path entry = temp.resolve("extension");
        Path declaration = entry.resolve(BACKEND_SERVICE);
        Files.createDirectories(declaration.getParent());
        Files.writeString(declaration, SecondPostgresqlProvider.class.getName() + "\n");
        String classFile = SecondPostgresqlProvider.class.getName().replace('.', '/') + ".class";
        Path copy = entry.resolve(classFile);
        Files.createDirectories(copy.getParent());
        try (InputStream input = getClass().getClassLoader().getResourceAsStream(classFile)) {
            assertNotNull(input);
            Files.copy(input, copy);
        }
        return entry;
    }

    private static void deleteTree(Path root) throws IOException {
        List<Path> entries;
        try (Stream<Path> tree = Files.walk(root)) {
            entries = tree.sorted(Comparator.reverseOrder()).toList();
        }
        for (Path entry : entries) Files.delete(entry);
    }

    private static URL jar() throws IOException {
        Path shadedJar = Path.of(System.getProperty("minos.shaded.jar")).toAbsolutePath().normalize();
        assertTrue(Files.isRegularFile(shadedJar), () -> "missing shaded JAR: " + shadedJar);
        return shadedJar.toUri().toURL();
    }

    /** Second provider of the identifier {@code postgresql}, copied beside the JAR by the duplicate test. */
    public static final class SecondPostgresqlProvider implements StorageBackendProvider {
        @Override public String id() { return "postgresql"; }

        @Override public StorageBackend open(StorageBackendConfiguration configuration) {
            throw new AssertionError("a duplicate provider must never be opened");
        }
    }

    /** A Java application that loads MINOS in its own class loader; closing it restores the thread and frees the JAR. */
    private static final class Host implements AutoCloseable {
        private final URLClassLoader loader;
        private final ClassLoader previous = Thread.currentThread().getContextClassLoader();

        private Host(URLClassLoader loader) {
            this.loader = loader;
            Thread.currentThread().setContextClassLoader(ClassLoader.getPlatformClassLoader());
        }

        static Host of(URL... classpath) {
            return new Host(new URLClassLoader(classpath, ClassLoader.getPlatformClassLoader()));
        }

        /** A host whose loader finds no resource named {@code hidden}. */
        static Host without(String hidden, URL... classpath) {
            return new Host(new URLClassLoader(classpath, ClassLoader.getPlatformClassLoader()) {
                @Override
                public URL findResource(String name) {
                    return hidden.equals(name) ? null : super.findResource(name);
                }

                @Override
                public Enumeration<URL> findResources(String name) throws IOException {
                    return hidden.equals(name) ? Collections.emptyEnumeration() : super.findResources(name);
                }
            });
        }

        Class<?> type(String name) throws ClassNotFoundException {
            Class<?> type = Class.forName(name, true, loader);
            assertSame(loader, type.getClassLoader(), "the classpath of the test must not hide the JAR");
            return type;
        }

        Object openStorage(String backend, Path home, String url) throws Exception {
            Class<?> configurationType = type("com.minos.storage.StorageBackendConfiguration");
            Object configuration = configurationType
                    .getConstructor(String.class, Path.class, String.class, String.class, String.class, String.class)
                    .newInstance(backend, home, url, "minos", "fixture-value", null);
            return type("com.minos.application.StorageBackends").getMethod("open", configurationType)
                    .invoke(null, configuration);
        }

        Throwable openingFailure(String backend, Path home, String url) {
            return assertThrows(InvocationTargetException.class, () -> openStorage(backend, home, url)).getCause();
        }

        @Override
        public void close() throws IOException {
            Thread.currentThread().setContextClassLoader(previous);
            loader.close();
        }
    }
}
