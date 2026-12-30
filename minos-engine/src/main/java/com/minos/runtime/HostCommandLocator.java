package com.minos.runtime;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Port: location and invocation of the executables of the host (PATH, PATHEXT, Windows script launchers). The
 * application layer, the surfaces and the assembly know this contract only; the production implementation, wired by
 * minos-bootstrap, queries the real host.
 */
public interface HostCommandLocator {

    /** The executable resolved for {@code command}, empty when the host has none. */
    Optional<Path> find(String command);

    /** The command line that starts {@code executable} with its arguments on the current host. */
    List<String> invocation(Path executable, String... arguments);

    /** The whole environment a {@code docker} client process receives, chosen from {@code inherited}. */
    Map<String, String> dockerClientEnvironment(Map<String, String> inherited);
}
