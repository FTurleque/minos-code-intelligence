package com.minos.integration.git;

import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.channels.ServerSocketChannel;
import java.nio.file.Files;
import java.nio.file.Path;

/** A file that is neither an ordinary one, nor a directory, nor a link: Java can make one on every system, a socket. */
final class StoredApart {

    private StoredApart() {
    }

    static void create(Path place) throws IOException {
        // The address of a socket is short: it is made elsewhere, then moved.
        Path directory = Files.createTempDirectory("c39");
        Path file = directory.resolve("s");
        try (ServerSocketChannel socket = ServerSocketChannel.open(StandardProtocolFamily.UNIX)) {
            socket.bind(UnixDomainSocketAddress.of(file));
        }
        Files.move(file, place);
        Files.delete(directory);
    }
}
