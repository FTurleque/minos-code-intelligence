package com.minos.integration.git;

import com.minos.io.BoundedInputStream;
import com.minos.io.ConfinedFileOpener;
import org.eclipse.jgit.errors.ConfigInvalidException;
import org.eclipse.jgit.lib.Config;
import org.eclipse.jgit.util.FS;
import org.eclipse.jgit.util.RawParseUtils;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * The configuration an analysed repository declares, read within fixed limits: what one file and its inclusions hold
 * together, how many inclusions they follow, the length of a line, and the number of filter drivers. The limits are
 * checked here before JGit reads the same files.
 *
 * <p>JGit parses the content and follows the inclusions as it does for the file itself; this class only decides which
 * bytes it is given. An inclusion is read from a local regular file or refused; an absent one is passed over, as Git
 * does.</p>
 */
final class DeclaredConfiguration extends Config {

    /** The bytes of the file and of every inclusion, each time one is read. */
    static final int MAX_BYTES = 1024 * 1024;
    static final int MAX_INCLUSIONS = 64;
    static final int MAX_LINE_BYTES = 8_192;
    static final int MAX_FILTER_DRIVERS = 256;

    static final String INVALID = "The Git repository configuration is invalid";
    private static final String BEYOND_LIMITS =
            "The Git repository configuration exceeds the limits within which MINOS reads it";
    private static final String NOT_LOCAL =
            "The Git repository configuration includes a file that is not a local regular file";

    private final Path directory;
    private final FS fs;
    private final LocalFileLookup lookup;
    private int remainingBytes = MAX_BYTES;
    private int inclusions;
    /** Why an inclusion was refused: JGit would wrap it in a message that names the file. */
    private IOException refusal;

    private DeclaredConfiguration(Path directory, FS fs) {
        this.directory = directory;
        this.fs = fs;
        this.lookup = fs.userHome() == null
                ? new LocalFileLookup(directory) : new LocalFileLookup(directory, fs.userHome().toPath());
    }

    /**
     * Reads {@code file} and what it includes; empty when it is absent.
     *
     * @throws IOException with a public message, when the configuration is invalid or beyond the limits
     */
    static Config read(File file, FS fs) throws IOException {
        Path path = file.toPath().toAbsolutePath();
        DeclaredConfiguration declared = new DeclaredConfiguration(path.getParent(), fs);
        byte[] content = declared.contentOf(path, INVALID);
        if (content == null) return declared;
        try {
            declared.fromText(declared.decoded(content));
        } catch (ConfigInvalidException | IllegalArgumentException ignored) {
            throw declared.refusal != null ? declared.refusal : new IOException(INVALID);
        }
        if (declared.getSubsections("filter").size() > MAX_FILTER_DRIVERS) throw new IOException(BEYOND_LIMITS);
        return declared;
    }

    @Override
    protected byte[] readIncludedConfig(String includedPath) throws ConfigInvalidException {
        try {
            if (++inclusions > MAX_INCLUSIONS) throw new IOException(BEYOND_LIMITS);
            return contentOf(resolved(includedPath), NOT_LOCAL);
        } catch (IOException refused) {
            refusal = refused;
            throw new ConfigInvalidException(refused.getMessage());
        }
    }

    /** The place JGit gives an inclusion: a relative one is taken from the directory of the first file. */
    private Path resolved(String includedPath) throws IOException {
        boolean underHome = includedPath.startsWith("~/");
        File parent = underHome ? fs.userHome() : directory.toFile();
        if (parent == null) throw new IOException(NOT_LOCAL);
        try {
            return fs.resolve(parent, underHome ? includedPath.substring(2) : includedPath).toPath();
        } catch (InvalidPathException ignored) {
            throw new IOException(NOT_LOCAL);
        }
    }

    private byte[] contentOf(Path path, String unreadable) throws IOException {
        byte[] content;
        try {
            Path file = lookup.regularFile(path);
            if (file == null) return null;
            try (InputStream input = new BoundedInputStream(
                    ConfinedFileOpener.openRegularFileNoFollow(file), MAX_BYTES + 1L, "Git configuration")) {
                content = input.readNBytes(remainingBytes + 1);
            }
        } catch (IOException ignored) {
            throw new IOException(unreadable);
        }
        remainingBytes -= content.length;
        if (remainingBytes < 0 || holdsALongLine(content)) throw new IOException(BEYOND_LIMITS);
        return content;
    }

    private static boolean holdsALongLine(byte[] content) {
        int start = 0;
        for (int index = 0; index < content.length; index++) {
            if (content[index] == '\n') start = index + 1;
            else if (index - start >= MAX_LINE_BYTES) return true;
        }
        return false;
    }

    /** As JGit decodes a configuration file. */
    private String decoded(byte[] content) {
        return isUtf8(content)
                ? RawParseUtils.decode(StandardCharsets.UTF_8, content, 3, content.length)
                : RawParseUtils.decode(content);
    }
}
