package com.minos.storage.postgresql.support;

import com.minos.diagnostics.PublicErrorMessages;

import java.io.IOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** Validates the PostgreSQL JDBC endpoint before credentials are ever handed to the driver. */
final class PostgresJdbcUrlPolicy {
    private static final String MANAGED_DOCKER_HOST = "minos-postgres";
    private static final String SSL_MODE_PARAMETER = "sslmode";
    private static final Set<String> ALLOWED_URL_PARAMETERS = Set.of("sslmode");
    static final Set<String> ALLOWED_SSL_MODES = Set.of(
            "disable", "allow", "prefer", "require", "verify-ca", "verify-full");

    private static final Pattern PLAIN_NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_]*");

    /** One parameter of the URL: its decoded value, and the name a refusal may give. */
    private record Parameter(String value, String publicName) { }

    private PostgresJdbcUrlPolicy() {
    }

    static void validate(String value, boolean managed) throws IOException {
        URI uri = parseJdbcUri(value);
        validateJdbcUriShape(uri);
        Map<String, Parameter> query = queryParameters(uri.getRawQuery());
        validateJdbcParameters(query);
        validateJdbcHostPolicy(uri.getHost(), sslMode(query), managed);
    }

    private static URI parseJdbcUri(String value) throws IOException {
        if (!value.startsWith("jdbc:postgresql://")) {
            // The prefix is not quoted: the public message policy withholds a text that holds a JDBC URL.
            throw new IOException("MINOS_POSTGRES_URL must start with the JDBC prefix of PostgreSQL");
        }
        try {
            return new URI(value.substring("jdbc:".length()));
        } catch (URISyntaxException exception) {
            // A fixed text without a cause: a refusal never repeats the address.
            throw new IOException("MINOS_POSTGRES_URL is invalid");
        }
    }

    private static void validateJdbcUriShape(URI uri) throws IOException {
        if (uri.getUserInfo() != null) {
            throw new IOException("MINOS_POSTGRES_URL must not contain user-info credentials");
        }
        if (uri.getRawFragment() != null) {
            throw new IOException("MINOS_POSTGRES_URL must not contain a fragment");
        }
        if (uri.getHost() == null || uri.getHost().isBlank()) {
            throw new IOException("MINOS_POSTGRES_URL must contain a host");
        }
        String database = uri.getRawPath();
        if (database == null || database.isBlank() || "/".equals(database)) {
            throw new IOException("MINOS_POSTGRES_URL must contain a database name");
        }
    }

    private static void validateJdbcParameters(Map<String, Parameter> query) throws IOException {
        for (Map.Entry<String, Parameter> parameter : query.entrySet()) {
            if (!ALLOWED_URL_PARAMETERS.contains(parameter.getKey())) {
                throw new IOException("MINOS_POSTGRES_URL contains unsupported parameter: "
                        + parameter.getValue().publicName());
            }
        }
        String sslMode = sslMode(query);
        if (sslMode != null && driverSslMode(sslMode).isEmpty()) {
            throw new IOException("MINOS_POSTGRES_URL contains an unsupported sslmode");
        }
    }

    private static String sslMode(Map<String, Parameter> query) {
        Parameter parameter = query.get(SSL_MODE_PARAMETER);
        return parameter == null ? null : parameter.value();
    }

    /**
     * The name a refusal gives: only a plain name followed by {@code =} is certain to be one. A name that looks like a
     * secret is withheld too, or the public message policy would withhold the whole refusal.
     */
    private static String publicName(String key, boolean hasValue) {
        return hasValue && PLAIN_NAME.matcher(key).matches() && !PublicErrorMessages.looksSensitive(key)
                ? key : "(name withheld)";
    }

    /**
     * The mode pgjdbc 42.7.x applies for this value, empty when the driver refuses it. Every TLS consumer of
     * the driver goes through {@code org.postgresql.jdbc.SslMode.of}, which matches the value with
     * {@link String#equalsIgnoreCase}: the policy recognizes a mode by the same comparison, so it never accepts a value
     * the driver reads as another mode (PostgresJdbcUrlPolicyDriverParityTest).
     */
    private static Optional<String> driverSslMode(String value) {
        return ALLOWED_SSL_MODES.stream().filter(mode -> mode.equalsIgnoreCase(value)).findFirst();
    }

    private static void validateJdbcHostPolicy(String host, String sslMode, boolean managed) throws IOException {
        if (managed) {
            if (!MANAGED_DOCKER_HOST.equalsIgnoreCase(host) && !loopbackHost(host)) {
                throw new IOException("managed PostgreSQL must use the MINOS Docker service or loopback");
            }
            return;
        }
        if (loopbackHost(host)) return;
        if (sslMode == null || !driverSslMode(sslMode).orElse("").equals("verify-full")) {
            throw new IOException("external PostgreSQL requires sslmode=verify-full");
        }
    }

    private static Map<String, Parameter> queryParameters(String rawQuery) throws IOException {
        Map<String, Parameter> values = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isBlank()) return values;
        for (String pair : rawQuery.split("&", -1)) {
            if (pair.isEmpty()) {
                throw new IOException("MINOS_POSTGRES_URL contains an empty query parameter name");
            }
            int separator = pair.indexOf('=');
            String rawKey = separator < 0 ? pair : pair.substring(0, separator);
            String rawValue = separator < 0 ? "" : pair.substring(separator + 1);
            try {
                // MINOS-AUD-B07: the parameter NAME is compared as the driver reads it, raw. pgjdbc recognizes only the
                // exact key "sslmode": it ignores "SSLMODE" and "ssl%6Dode" and silently falls back to "prefer". Decoding
                // or lower-casing the name here would accept a URL whose TLS mode the driver never applies. The VALUE is
                // decoded, as the driver decodes it.
                String key = rawKey;
                String decoded = URLDecoder.decode(rawValue, StandardCharsets.UTF_8);
                if (key.isEmpty()) {
                    throw new IOException("MINOS_POSTGRES_URL contains an empty query parameter name");
                }
                String publicName = publicName(key, separator >= 0);
                if (values.putIfAbsent(key, new Parameter(decoded, publicName)) != null) {
                    throw new IOException("MINOS_POSTGRES_URL contains duplicate parameter: " + publicName);
                }
            } catch (IllegalArgumentException exception) {
                throw new IOException("MINOS_POSTGRES_URL contains invalid query encoding", exception);
            }
        }
        return values;
    }

    private static boolean loopbackHost(String host) {
        // MINOS-AUD-B13: java.net.URI returns an IPv6 literal between brackets ("[::1]"). One pair is removed so the literal
        // is compared as an address; every form that is not listed below (mapped IPv4, zone, abbreviated) stays external.
        String normalized = unbracketed(host).toLowerCase(Locale.ROOT);
        if ("localhost".equals(normalized)
                || "::1".equals(normalized)
                || "0:0:0:0:0:0:0:1".equals(normalized)) {
            return true;
        }
        return ipv4LoopbackLiteral(normalized);
    }

    private static String unbracketed(String host) {
        if (host.length() > 2 && host.charAt(0) == '[' && host.charAt(host.length() - 1) == ']') {
            return host.substring(1, host.length() - 1);
        }
        return host;
    }

    private static boolean ipv4LoopbackLiteral(String host) {
        String[] octets = host.split("\\.", -1);
        if (octets.length != 4) return false;
        for (int index = 0; index < octets.length; index++) {
            String octet = octets[index];
            if (octet.isEmpty() || octet.length() > 3) return false;
            int value = 0;
            for (int character = 0; character < octet.length(); character++) {
                char digit = octet.charAt(character);
                if (digit < '0' || digit > '9') return false;
                value = value * 10 + (digit - '0');
            }
            if (value > 255 || (index == 0 && value != 127)) return false;
        }
        return true;
    }
}
