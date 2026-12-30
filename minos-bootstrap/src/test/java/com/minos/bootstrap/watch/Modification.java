package com.minos.bootstrap.watch;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * One change a user or an editor makes. {@code expected} holds the portable paths a detector may name for it; no path
 * belongs to two modifications, so a late signal of one can never pass for the signal of another.
 */
record Modification(Kind kind, Path target, Path destination, Set<String> expected) {

    enum Kind {
        /** Content added at the end of a file. */
        APPEND(true),
        /** Content of another value and of the same length. */
        SAME_SIZE(true),
        CREATE(false),
        DELETE(true),
        RENAME(true),
        /** A temporary file moved over the target, as many editors save. */
        REPLACE(true),
        /** A directory created with a file already in it. */
        NEW_DIRECTORY(false),
        /** A second file in the directory created just before. */
        SECOND_FILE(false);

        private final boolean existingFile;

        Kind(boolean existingFile) {
            this.existingFile = existingFile;
        }
    }

    private static final String EXTRA_LINE = "// bench edit\n";

    /** Existing files that {@code count} modifications use up. */
    static int existingFilesFor(int count) {
        int needed = 0;
        for (int index = 0; index < count; index++) {
            if (kindOf(index).existingFile) needed++;
        }
        return needed;
    }

    private static Kind kindOf(int index) {
        return Kind.values()[index % Kind.values().length];
    }

    /** {@code count} modifications that go round the kinds; {@code files} are existing sources, used once each. */
    static List<Modification> plan(Path root, List<Path> files, int count) {
        List<Modification> plan = new ArrayList<>(count);
        Iterator<Path> existing = files.iterator();
        Path sources = files.getFirst().getParent();
        for (int index = 0; index < count; index++) {
            plan.add(create(root, kindOf(index), index, existing, sources));
        }
        return List.copyOf(plan);
    }

    private static Modification create(Path root, Kind kind, int index, Iterator<Path> existing, Path sources) {
        Path target = switch (kind) {
            case CREATE -> sources.resolve("bench-created-" + index + ".ts");
            case NEW_DIRECTORY -> sources.resolve("bench-directory-" + index).resolve("first.ts");
            case SECOND_FILE -> sources.resolve("bench-directory-" + (index - 1)).resolve("second.ts");
            default -> existing.next();
        };
        Path destination = switch (kind) {
            case RENAME -> target.resolveSibling("bench-renamed-" + index + ".ts");
            case REPLACE -> target.resolveSibling("bench-temporary-" + index + ".ts");
            default -> target;
        };
        Set<String> expected = kind == Kind.RENAME
                ? Set.of(relative(root, target), relative(root, destination)) : Set.of(relative(root, target));
        return new Modification(kind, target, destination, expected);
    }

    static Modification append(Path root, Path file) {
        return new Modification(Kind.APPEND, file, file, Set.of(relative(root, file)));
    }

    private static String relative(Path root, Path path) {
        return VisibleTree.portable(root.relativize(path));
    }

    void apply() throws IOException {
        switch (kind) {
            case APPEND -> Files.writeString(target, EXTRA_LINE, StandardOpenOption.APPEND);
            case SAME_SIZE -> flipLastByte(target);
            case CREATE, SECOND_FILE -> Files.writeString(target, source(), StandardOpenOption.CREATE_NEW);
            case DELETE -> Files.delete(target);
            case RENAME -> Files.move(target, destination);
            case REPLACE -> {
                Files.writeString(destination, Files.readString(target) + EXTRA_LINE, StandardOpenOption.CREATE_NEW);
                Files.move(destination, target, StandardCopyOption.REPLACE_EXISTING);
            }
            case NEW_DIRECTORY -> {
                Files.createDirectory(target.getParent());
                Files.writeString(target, source(), StandardOpenOption.CREATE_NEW);
            }
        }
    }

    private static void flipLastByte(Path file) throws IOException {
        byte[] content = Files.readAllBytes(file);
        content[content.length - 1] = (byte) (content[content.length - 1] == '\n' ? ' ' : '\n');
        Files.write(file, content);
    }

    private static String source() {
        return "export const benchValue = 1;\n";
    }
}
