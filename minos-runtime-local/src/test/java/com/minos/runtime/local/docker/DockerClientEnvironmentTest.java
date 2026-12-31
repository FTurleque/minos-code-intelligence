package com.minos.runtime.local.docker;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DockerClientEnvironmentTest {

    @Test
    void theClientReceivesWhatItNeedsToReachItsDaemon() {
        Map<String, String> needed = named(List.of(
                "PATH", "TEMP", "TMP", "TMPDIR", "HOME", "USER", "LOGNAME",
                "DOCKER_HOST", "DOCKER_CONTEXT", "DOCKER_CONFIG", "DOCKER_CERT_PATH", "DOCKER_TLS", "DOCKER_TLS_VERIFY",
                "DOCKER_API_VERSION", "SSH_AUTH_SOCK", "XDG_RUNTIME_DIR",
                "HTTP_PROXY", "HTTPS_PROXY", "NO_PROXY", "ALL_PROXY",
                "http_proxy", "https_proxy", "no_proxy", "all_proxy"));

        assertEquals(needed, DockerClientEnvironment.build(needed));
    }

    @Test
    void nothingElseIsForwarded() {
        Map<String, String> inherited = named(List.of(
                "PATH", "UNRELATED", "JAVA_TOOL_OPTIONS", "MINOS_HOME", "MINOS_TEAM_TOKEN", "GITHUB_ACTIONS",
                "EXAMPLE_PASSWORD", "EXAMPLE_SECRET", "EXAMPLE_API_KEY", "EXAMPLE_CREDENTIAL",
                "DOCKER_AUTH_CONFIG", "DOCKER_CUSTOM_HEADERS", "DOCKER_PASSWORD"));

        assertEquals(Map.of("PATH", "value of PATH"), DockerClientEnvironment.build(inherited));
    }

    @Test
    void anEmptyEnvironmentStaysEmpty() {
        assertEquals(Map.of(), DockerClientEnvironment.build(Map.of()));
    }

    private static Map<String, String> named(List<String> names) {
        Map<String, String> environment = new LinkedHashMap<>();
        names.forEach(name -> environment.put(name, "value of " + name));
        return environment;
    }
}
