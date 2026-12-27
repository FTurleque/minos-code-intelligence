package com.minos.io;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;

/** Records each read of a confined open, and performs it for real. */
final class CountingPathReads implements ConfinedFileOpener.PathReads {

    private final List<Path> attributes = new ArrayList<>();
    private final List<Path> realPaths = new ArrayList<>();

    @Override
    public BasicFileAttributes attributes(Path path) throws IOException {
        attributes.add(path);
        return ConfinedFileOpener.PLATFORM_READS.attributes(path);
    }

    @Override
    public Path realPath(Path path) throws IOException {
        realPaths.add(path);
        return ConfinedFileOpener.PLATFORM_READS.realPath(path);
    }

    List<Path> attributes() {
        return List.copyOf(attributes);
    }

    List<Path> realPaths() {
        return List.copyOf(realPaths);
    }

    void forgetAttributes() {
        attributes.clear();
    }
}
