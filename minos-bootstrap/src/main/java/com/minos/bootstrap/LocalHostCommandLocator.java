package com.minos.bootstrap;

import com.minos.runtime.local.docker.DockerClientEnvironment;
import com.minos.runtime.local.process.CommandLocator;
import com.minos.runtime.HostCommandLocator;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Production implementation of the port: delegates as is to the primitives of the real host. */
final class LocalHostCommandLocator implements HostCommandLocator {

    @Override
    public Optional<Path> find(String command) {
        return CommandLocator.find(command);
    }

    @Override
    public List<String> invocation(Path executable, String... arguments) {
        return CommandLocator.invocation(executable, arguments);
    }

    @Override
    public Map<String, String> dockerClientEnvironment(Map<String, String> inherited) {
        return DockerClientEnvironment.build(inherited);
    }
}
