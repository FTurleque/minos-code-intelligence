package com.minos.runtime.local.docker;

import com.minos.runtime.local.process.InstallationProcessEnvironment;
import com.minos.runtime.local.process.ProviderProcessEnvironment;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Builds the environment of every {@code docker} client process MINOS starts.
 *
 * <p>The base is the provider allowlist, applied by {@link ProviderProcessEnvironment#sanitize(Map, Map)}. This class
 * adds what the client reads to find its daemon, its configuration and a proxy. The single secret pattern of MINOS
 * applies on top of both lists.</p>
 *
 * <p>The proxy settings are forwarded as they are, value included: the pattern reads names, never values.</p>
 */
public final class DockerClientEnvironment {

    /**
     * The settings of the client, by exact name: a {@code DOCKER_} prefix would also admit the variables that carry
     * registry credentials or request headers. {@code SSH_AUTH_SOCK} serves an {@code ssh://} daemon,
     * {@code XDG_RUNTIME_DIR} a rootless one.
     */
    private static final Set<String> CLIENT_KEYS = Set.of(
            "DOCKER_HOST", "DOCKER_CONTEXT", "DOCKER_CONFIG", "DOCKER_CERT_PATH", "DOCKER_TLS", "DOCKER_TLS_VERIFY",
            "DOCKER_API_VERSION", "SSH_AUTH_SOCK", "XDG_RUNTIME_DIR");

    private DockerClientEnvironment() {
    }

    /** Returns the environment of a {@code docker} command, built from {@code inherited}. */
    public static Map<String, String> build(Map<String, String> inherited) {
        Objects.requireNonNull(inherited, "inherited");
        Map<String, String> client = new LinkedHashMap<>();
        inherited.forEach((name, value) -> {
            if (name != null && value != null && isClientKey(name)) {
                client.put(name, value);
            }
        });
        return ProviderProcessEnvironment.sanitize(inherited, client);
    }

    /**
     * Names are compared without case on every system: Windows ignores it, and a proxy variable is read in both cases
     * elsewhere.
     */
    private static boolean isClientKey(String candidate) {
        return Stream.of(CLIENT_KEYS, InstallationProcessEnvironment.HOME_KEYS, InstallationProcessEnvironment.PROXY_KEYS)
                .flatMap(Set::stream)
                .anyMatch(name -> name.equalsIgnoreCase(candidate));
    }
}
