package com.minos.context;

import com.minos.diagnostics.UsageException;
import com.minos.domain.PositionEncoding;
import com.minos.domain.SymbolLocation;
import com.minos.io.BoundedInputStream;
import com.minos.io.ConfinedFileOpener;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.CharBuffer;
import java.nio.channels.Channels;
import java.nio.channels.SeekableByteChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

import static com.minos.domain.Preconditions.requireText;

/**
 * UTF-8 reader confined to the real root of a registered project.
 */
public final class LocalSourceReader implements SourceReader {

    private static final long MAX_SOURCE_BYTES = 16L * 1024L * 1024L;
    private static final int BLOCK_CHARS = 8_192;

    private final Path projectRoot;

    public LocalSourceReader(Path projectRoot) throws IOException {
        this.projectRoot = Objects.requireNonNull(projectRoot, "projectRoot").toRealPath();
        if (!Files.isDirectory(this.projectRoot)) {
            throw new IllegalArgumentException("projectRoot must be a directory");
        }
    }

    @Override
    public Optional<SourceExcerpt> readExcerpt(
            SymbolLocation location,
            int contextLines,
            int maxTokens
    ) throws IOException {
        Objects.requireNonNull(location, "location");
        requireExcerptBounds(contextLines, maxTokens);
        Optional<SourceFile> file = read(location.fileId());
        return file.isEmpty() ? Optional.empty() : file.orElseThrow().excerpt(location, contextLines, maxTokens);
    }

    /**
     * Reads one project source once, as it is on the disk now: the excerpts of its symbols are then cut in
     * memory by {@link SourceFile#excerpt}, with exactly the code {@link #readExcerpt} uses. Empty when the
     * identifier names no readable project file. Nothing is kept by this reader: the content lives as long
     * as the returned object.
     */
    public Optional<SourceFile> read(String fileId) throws IOException {
        Optional<Path> source = resolveReadableSource(fileId);
        if (source.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new SourceFile(fileId, readSource(source.orElseThrow())));
    }

    /** The text of one source read once, and the excerpts cut from it. */
    public static final class SourceFile {
        private final String fileId;
        private final LoadedSource loaded;

        private SourceFile(String fileId, LoadedSource loaded) {
            this.fileId = fileId;
            this.loaded = loaded;
        }

        public String fileId() {
            return fileId;
        }

        /** The excerpt {@link LocalSourceReader#readExcerpt} gives for {@code location} in this content. */
        public Optional<SourceExcerpt> excerpt(SymbolLocation location, int contextLines, int maxTokens) {
            Objects.requireNonNull(location, "location");
            requireExcerptBounds(contextLines, maxTokens);
            if (!fileId.equals(location.fileId())) {
                throw new IllegalArgumentException("location belongs to another source file");
            }
            int lineCount = loaded.lineCount();
            if (location.startLine() > lineCount) {
                return Optional.empty();
            }

            int declarationStart = location.startLine() - 1;
            int declarationEnd = Math.min(lineCount - 1, location.endLine() - 1);
            int start = Math.max(0, declarationStart - contextLines);
            int end = Math.min(lineCount - 1, declarationEnd + contextLines);
            int requestedStart = start;
            int requestedEnd = end;
            String content = loaded.lines(start, end);

            while (TokenEstimator.estimate(content) > maxTokens
                    && (start < declarationStart || end > declarationEnd)) {
                int leftContext = declarationStart - start;
                int rightContext = end - declarationEnd;
                if (rightContext >= leftContext && rightContext > 0) {
                    end--;
                } else if (leftContext > 0) {
                    start++;
                }
                content = loaded.lines(start, end);
            }

            boolean contentTruncated = TokenEstimator.estimate(content) > maxTokens;
            if (contentTruncated) {
                content = TokenEstimator.truncate(content, maxTokens);
            }
            int totalFileTokens = loaded.totalTokens();
            boolean truncated = start != requestedStart || end != requestedEnd || contentTruncated;
            int actualEnd = content.isEmpty()
                    ? start + 1
                    : start + 1 + (int) content.chars().filter(character -> character == '\n').count();

            return Optional.of(new SourceExcerpt(
                    location.fileId(),
                    start + 1,
                    Math.max(start + 1, actualEnd),
                    content,
                    false,
                    truncated,
                    TokenEstimator.estimate(content),
                    lineCount,
                    totalFileTokens
            ));
        }

        /**
         * The lines {@code startLine} to {@code endLine}, the latter lowered to the last line of the file, cut at
         * {@code maxTokens}. The answer is marked as the full file when it holds every line.
         *
         * @throws UsageException when the range ends before it starts, or starts after the last line
         */
        public SourceExcerpt range(int startLine, int endLine, int maxTokens) {
            requireOrderedRange(startLine, endLine);
            int totalLines = loaded.lineCount();
            if (totalLines == 0 && startLine == 1) {
                return new SourceExcerpt(fileId, 1, 1, "", true, false, 0, 0, 0);
            }
            SourceExcerpt lines = excerpt(new SymbolLocation(
                    fileId, startLine, 0, endLine, 0, PositionEncoding.UTF16_CODE_UNITS), 0, maxTokens)
                    .orElseThrow(() -> new UsageException(
                            "startLine is after the last line of the file: " + totalLines));
            boolean everyLine = lines.startLine() == 1 && lines.endLine() == totalLines && !lines.truncated();
            return new SourceExcerpt(lines.fileId(), lines.startLine(), lines.endLine(), lines.content(), everyLine,
                    lines.truncated(), lines.estimatedTokens(), lines.totalFileLines(), lines.totalFileTokens());
        }
    }

    /** Refuses a line range that ends before it starts; a caller may check it before any read. */
    public static void requireOrderedRange(int startLine, int endLine) {
        if (endLine < startLine) {
            throw new UsageException("endLine must not be before startLine");
        }
    }

    private static void requireExcerptBounds(int contextLines, int maxTokens) {
        if (contextLines < 0) {
            throw new IllegalArgumentException("contextLines must not be negative");
        }
        if (maxTokens < 1) {
            throw new IllegalArgumentException("maxTokens must be greater than zero");
        }
    }

    @Override
    public SourceExcerpt readFull(String fileId) throws IOException {
        Path source = resolveReadableSource(requireText(fileId, "fileId"))
                .orElseThrow(() -> new IllegalArgumentException(
                        "source file is not resolvable inside the project: " + fileId));
        String content = readText(source);
        int totalLines = content.isEmpty()
                ? 0
                : 1 + (int) content.chars().filter(character -> character == '\n').count();
        int tokens = TokenEstimator.estimate(content);
        return new SourceExcerpt(
                fileId,
                1,
                Math.max(1, totalLines),
                content,
                true,
                false,
                tokens,
                totalLines,
                tokens
        );
    }

    /**
     * Reads the current file contents for every excerpt request, and once per {@link #read} call.
     *
     * <p>The previous single-path cache could return stale source indefinitely when a file changed
     * between requests. Timestamp/size based invalidation would still be heuristic on file systems
     * with coarse timestamp resolution, so correctness takes precedence over this tiny cache.</p>
     */
    private LoadedSource readSource(Path source) throws IOException {
        return new LoadedSource(readWithNormalizedLineEnds(source));
    }

    /** The decoded text, where each of the three line ends {@link java.io.BufferedReader} knows is one line feed. */
    private String readWithNormalizedLineEnds(Path source) throws IOException {
        try (SeekableByteChannel channel = openConfined(source);
             BoundedInputStream input = new BoundedInputStream(
                     Channels.newInputStream(channel), MAX_SOURCE_BYTES, "source file");
             Reader reader = new InputStreamReader(input, StandardCharsets.UTF_8)) {
            // The size is only a first capacity: the stream, not this observation, enforces the ceiling.
            StringBuilder text = new StringBuilder((int) Math.min(channel.size(), MAX_SOURCE_BYTES));
            char[] block = new char[BLOCK_CHARS];
            boolean afterCarriageReturn = false;
            for (int read = reader.read(block); read >= 0; read = reader.read(block)) {
                int kept = 0;
                for (int index = 0; index < read; index++) {
                    char character = block[index];
                    boolean endAlreadyKept = afterCarriageReturn && character == '\n';
                    afterCarriageReturn = character == '\r';
                    if (!endAlreadyKept) block[kept++] = afterCarriageReturn ? '\n' : character;
                }
                text.append(block, 0, kept);
            }
            return text.toString();
        }
    }

    private String readText(Path source) throws IOException {
        try (SeekableByteChannel channel = openConfined(source);
             BoundedInputStream input = new BoundedInputStream(
                     Channels.newInputStream(channel), MAX_SOURCE_BYTES, "source file")) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /**
     * Opens a validated project-relative source under the confinement guarantee.
     *
     * <p>The byte ceiling stays on the stream rather than on a pre-read {@code Files.size()} for the
     * same reason the open itself is confined: a size observed before the read says nothing about
     * the bytes that follow it.</p>
     */
    private SeekableByteChannel openConfined(Path relativeSource) throws IOException {
        try {
            return ConfinedFileOpener.openConfinedRegularFile(projectRoot, relativeSource);
        } catch (ConfinedFileOpener.ConfinementException exception) {
            // Kept as an invalid-argument failure, exactly as the previous escaping-symlink check
            // was: the request named something the project is not allowed to serve. The message is
            // deliberately path-free.
            throw new IllegalArgumentException("source file is not a confined project file", exception);
        }
    }

    /**
     * Validates the requested identifier and answers the project-relative path to open.
     *
     * <p>It deliberately stops at the relative path and no longer hands back a resolved real path.
     * A real path is a <em>pathname</em>, and re-walking a pathname at open time is precisely the
     * gap this reader had: whatever was proven about the object it named could stop being true
     * before the bytes were read. Containment is therefore established once here on the request
     * shape, and then again -- against the actual object -- by {@link ConfinedFileOpener} at the
     * moment of the open.</p>
     */
    private Optional<Path> resolveReadableSource(String fileId) throws IOException {
        String required = requireText(fileId, "fileId");
        if (required.startsWith("file:")) {
            return Optional.empty();
        }

        Path relative;
        try {
            relative = Path.of(required.replace('/', java.io.File.separatorChar)).normalize();
        } catch (InvalidPathException exception) {
            return Optional.empty();
        }
        // On Windows a path may have a root without being absolute: relative to a drive, or to the current one.
        if (relative.getRoot() != null || relative.getNameCount() == 0
                || relative.startsWith("..")) {
            throw new IllegalArgumentException("fileId must be a project-relative path");
        }
        Path candidate = projectRoot.resolve(relative).normalize();
        if (!candidate.startsWith(projectRoot)) {
            throw new IllegalArgumentException("fileId escapes the project root");
        }
        if (!Files.isRegularFile(candidate, LinkOption.NOFOLLOW_LINKS)) {
            return Optional.empty();
        }
        return Optional.of(relative);
    }

    /**
     * One text and the position of each of its lines, so that the memory of a source follows its size: an object per
     * line would make many short lines cost far more than the text. A line end that closes the text opens no line.
     */
    private static final class LoadedSource {
        private final String text;
        /** Where the last line ends, without its line end. */
        private final int end;
        private final int[] lineStarts;
        private final int totalTokens;

        private LoadedSource(String text) {
            this.text = text;
            this.end = text.endsWith("\n") ? text.length() - 1 : text.length();
            this.totalTokens = TokenEstimator.estimate(CharBuffer.wrap(text, 0, end));
            this.lineStarts = lineStarts(text, end);
        }

        /** Counts the lines before it allocates: the array has the exact size, without a copy. */
        private static int[] lineStarts(String text, int end) {
            if (text.isEmpty()) return new int[0];
            int count = 1;
            for (int at = text.indexOf('\n'); at >= 0 && at < end; at = text.indexOf('\n', at + 1)) count++;
            int[] starts = new int[count];
            for (int line = 1; line < count; line++) starts[line] = text.indexOf('\n', starts[line - 1]) + 1;
            return starts;
        }

        private int lineCount() {
            return lineStarts.length;
        }

        private int totalTokens() {
            return totalTokens;
        }

        /** The lines {@code first} to {@code last}, both included and counted from zero. */
        private String lines(int first, int last) {
            int stop = last + 1 < lineStarts.length ? lineStarts[last + 1] - 1 : end;
            return text.substring(lineStarts[first], stop);
        }
    }
}
