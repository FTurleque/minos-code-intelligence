package com.minos.app;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The two ways the transport starts the docker client, observed from a real child process that stands for it: the
 * child reports by its exit code what it received, and writes nothing.
 */
class DockerClientProcessEnvironmentTest {

    private static final String FORWARDED = "DOCKER_CONTEXT";
    private static final String WITHHELD = "MINOS_CLIENT_FIXTURE";
    private static final int CHOSEN = 10;
    private static final int DAEMON_SETTING_MISSING = 11;
    private static final int WITHHELD_NAME_RECEIVED = 12;

    private final DockerMcpTransport.SystemProcessExecutor processes =
            new DockerMcpTransport.SystemProcessExecutor(inherited());

    @Test
    void aProbeReceivesTheChosenEnvironment() throws Exception {
        assertEquals(CHOSEN, processes.probe(client(), Duration.ofSeconds(60)).exitCode());
    }

    @Test
    void aSessionReceivesTheChosenEnvironment() throws Exception {
        assertEquals(CHOSEN, processes.attach(client()));
    }

    private static Map<String, String> inherited() {
        Map<String, String> inherited = new HashMap<>(System.getenv());
        inherited.put(FORWARDED, "fixture");
        inherited.put(WITHHELD, "fixture");
        return inherited;
    }

    private static List<String> client() throws URISyntaxException {
        String java = File.separatorChar == '\\' ? "java.exe" : "java";
        Path classes = Path.of(Client.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        return List.of(Path.of(System.getProperty("java.home"), "bin", java).toString(),
                "-cp", classes.toString(), Client.class.getName());
    }

    /** Stands for the docker client. */
    static final class Client {
        public static void main(String[] arguments) {
            Map<String, String> environment = System.getenv();
            int exitCode = CHOSEN;
            if (!"fixture".equals(environment.get(FORWARDED))) exitCode = DAEMON_SETTING_MISSING;
            if (environment.containsKey(WITHHELD)) exitCode = WITHHELD_NAME_RECEIVED;
            System.exit(exitCode);
        }
    }
}
