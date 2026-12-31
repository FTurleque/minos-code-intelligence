package com.minos.storage;

import com.minos.diagnostics.StorageOpenCause;
import com.minos.diagnostics.StorageOpenFailure;
import com.minos.domain.registry.ProjectPathMapping;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

import static com.minos.domain.Preconditions.requireText;

/** Storage selection and provider-neutral configuration resolved from durable MINOS settings. */
public record StorageBackendConfiguration(
        String backend,
        Path home,
        String postgresUrl,
        String postgresUser,
        String postgresPassword,
        String postgresSchema,
        boolean postgresManaged
) {
    public static final String BACKEND_ENV = "MINOS_STORAGE_BACKEND";
    public static final String BACKEND_PROPERTY = "minos.storage.backend";
    public static final String POSTGRES_URL_ENV = "MINOS_POSTGRES_URL";
    public static final String POSTGRES_URL_PROPERTY = "minos.postgres.url";
    public static final String POSTGRES_USER_ENV = "MINOS_POSTGRES_USER";
    public static final String POSTGRES_USER_PROPERTY = "minos.postgres.user";
    public static final String POSTGRES_PASSWORD_ENV = "MINOS_POSTGRES_PASSWORD";
    public static final String POSTGRES_PASSWORD_PROPERTY = "minos.postgres.password";
    public static final String POSTGRES_PASSWORD_FILE_ENV = "MINOS_POSTGRES_PASSWORD_FILE";
    public static final String POSTGRES_PASSWORD_FILE_PROPERTY = "minos.postgres.passwordFile";
    public static final String POSTGRES_SCHEMA_ENV = "MINOS_POSTGRES_SCHEMA";
    public static final String POSTGRES_SCHEMA_PROPERTY = "minos.postgres.schema";
    public static final String POSTGRES_MANAGED_ENV = "MINOS_POSTGRES_MANAGED";
    public static final String POSTGRES_MANAGED_PROPERTY = "minos.postgres.managed";
    private static final String REDACTED_POSTGRES_URL = "jdbc:postgresql:<redacted>";

    public StorageBackendConfiguration {
        backend = requireBackend(backend);
        home = Objects.requireNonNull(home, "home").toAbsolutePath().normalize();
        postgresSchema = normalizeSchema(postgresSchema);
    }

    /** Compatibility constructor for callers configuring an external PostgreSQL backend. */
    public StorageBackendConfiguration(
            String backend,
            Path home,
            String postgresUrl,
            String postgresUser,
            String postgresPassword,
            String postgresSchema
    ) {
        this(backend, home, postgresUrl, postgresUser, postgresPassword, postgresSchema, false);
    }

    public static StorageBackendConfiguration resolve(Path home) throws IOException {
        return resolve(MinosRuntimeSettings.load(home));
    }

    static StorageBackendConfiguration resolve(
            Path home,
            Map<String, String> environment,
            Properties properties
    ) throws IOException {
        return resolve(MinosRuntimeSettings.testing(home, new Properties(), environment, properties));
    }

    public static StorageBackendConfiguration resolve(MinosRuntimeSettings settings) throws IOException {
        Objects.requireNonNull(settings, "settings");
        String backend = settings.value(BACKEND_PROPERTY, BACKEND_ENV);
        if (backend == null || backend.isBlank()) backend = "local";
        String password = postgresPassword(settings);
        StorageBackendConfiguration configuration = new StorageBackendConfiguration(
                backend,
                settings.home(),
                settings.value(POSTGRES_URL_PROPERTY, POSTGRES_URL_ENV),
                settings.value(POSTGRES_USER_PROPERTY, POSTGRES_USER_ENV),
                password,
                settings.value(POSTGRES_SCHEMA_PROPERTY, POSTGRES_SCHEMA_ENV),
                parseBoolean(settings.value(POSTGRES_MANAGED_PROPERTY, POSTGRES_MANAGED_ENV), "PostgreSQL managed flag")
        );
        requireManagedPostgresqlReachable(configuration, settings);
        return configuration;
    }

    /**
     * The configured password, or null when none is. The failure is classified here because the settings reader does
     * not know which secret it reads; its text, which may give the name of the file, stays in the chained cause. The
     * refusal of a value that is not a path quotes that value: it is not chained, a fixed text replaces it.
     */
    private static String postgresPassword(MinosRuntimeSettings settings) throws StorageOpenFailure {
        try {
            return settings.secret(
                    POSTGRES_PASSWORD_PROPERTY,
                    POSTGRES_PASSWORD_ENV,
                    POSTGRES_PASSWORD_FILE_PROPERTY,
                    POSTGRES_PASSWORD_FILE_ENV
            );
        } catch (InvalidPathException notAPath) {
            throw new StorageOpenFailure(StorageOpenCause.POSTGRES_CREDENTIAL_FILE_UNAVAILABLE,
                    new IllegalArgumentException("configured MINOS secret file is not a valid path"));
        } catch (IOException unavailable) {
            throw new StorageOpenFailure(StorageOpenCause.POSTGRES_CREDENTIAL_FILE_UNAVAILABLE, unavailable);
        }
    }

    /**
     * A managed PostgreSQL without connection settings is the one the installer runs inside the MINOS Docker
     * runtime: its URL names a host of the managed Docker network and lives only in the Docker data folder. A
     * native launcher cannot reach it, so it is refused with the remedy instead of failing later on a missing
     * URL. It never falls back to local storage, which would silently hide the PostgreSQL index.
     */
    private static void requireManagedPostgresqlReachable(
            StorageBackendConfiguration configuration,
            MinosRuntimeSettings settings
    ) throws IOException {
        if (!configuration.postgresql() || !configuration.postgresManaged()) return;
        String url = configuration.postgresUrl();
        if (url != null && !url.isBlank()) return;
        if (settings.runtimeLocation() == ProjectPathMapping.RuntimeLocation.DOCKER) return;
        throw new IOException("managed PostgreSQL storage is reachable only from the MINOS Docker runtime "
                + "(MINOS_RUNTIME_LOCATION=docker) and this launcher has no PostgreSQL connection settings; "
                + "use the Docker MCP backend, or set minos.storage.backend=local in config/minos.properties "
                + "of this MINOS home (or rerun the MINOS installer) to use local storage");
    }

    public boolean postgresql() {
        return "postgresql".equals(backend);
    }

    private static String requireBackend(String value) {
        requireText(value, "storage backend");
        String normalized = value.trim().toLowerCase(Locale.ROOT);
        if (!normalized.equals("local") && !normalized.equals("postgresql")) {
            throw new IllegalArgumentException("unsupported storage backend: " + value);
        }
        return normalized;
    }

    private static String normalizeSchema(String value) {
        String normalized = value == null || value.isBlank() ? "minos" : value.trim();
        if (!normalized.matches("[A-Za-z_][A-Za-z0-9_]{0,62}")) {
            throw new IllegalArgumentException("PostgreSQL schema must be a safe SQL identifier");
        }
        return normalized;
    }

    private static boolean parseBoolean(String value, String label) {
        if (value == null || value.isBlank()) return false;
        if ("true".equalsIgnoreCase(value.trim())) return true;
        if ("false".equalsIgnoreCase(value.trim())) return false;
        throw new IllegalArgumentException(label + " must be true or false");
    }

    /** Never exposes the password or the raw JDBC URL: the record may end up in logs and exception messages. */
    @Override
    public String toString() {
        return "StorageBackendConfiguration[backend=" + backend
                + ", home=" + home
                + ", postgresUrl=" + safePostgresUrl(postgresUrl)
                + ", postgresUser=" + postgresUser
                + ", postgresPassword=" + (postgresPassword == null ? "null" : "***")
                + ", postgresSchema=" + postgresSchema
                + ", postgresManaged=" + postgresManaged
                + "]";
    }

    /** Safe diagnostic string excludes passwords, URL user-info and every JDBC query parameter. */
    public String safeDescription() {
        if (!postgresql()) return "backend=local home=" + home;
        return "backend=postgresql url=" + safePostgresUrl(postgresUrl)
                + " user=" + String.valueOf(postgresUser)
                + " schema=" + postgresSchema
                + " managed=" + postgresManaged;
    }

    static String safePostgresUrl(String value) {
        if (value == null || value.isBlank()) return String.valueOf(value);
        String raw = value.trim();
        if (!raw.startsWith("jdbc:postgresql://")) return REDACTED_POSTGRES_URL;
        try {
            URI uri = new URI(raw.substring("jdbc:".length()));
            String host = uri.getHost();
            if (host == null || host.isBlank()) return REDACTED_POSTGRES_URL;
            StringBuilder safe = new StringBuilder("jdbc:postgresql://");
            // MINOS-AUD-B13: java.net.URI already returns an IPv6 literal between brackets; add them only when absent.
            if (host.indexOf(':') >= 0 && !host.startsWith("[")) safe.append('[').append(host).append(']');
            else safe.append(host);
            if (uri.getPort() >= 0) safe.append(':').append(uri.getPort());
            String path = uri.getRawPath();
            if (path != null && !path.isBlank()) safe.append(path);
            return safe.toString();
        } catch (URISyntaxException exception) {
            return REDACTED_POSTGRES_URL;
        }
    }
}
