package com.minos.integration.git;

import com.minos.domain.git.NotAGitRepositoryException;
import com.minos.domain.git.UnsupportedObjectFormatException;
import org.eclipse.jgit.lib.Config;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.lib.RepositoryCache.FileKey;
import org.eclipse.jgit.storage.file.FileRepositoryBuilder;
import org.eclipse.jgit.util.FS;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.UserPrincipal;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.Supplier;

import static com.minos.diagnostics.PublicErrorMessages.leafName;

/**
 * The only place where this module opens a Git repository it analyses or materializes. A repository found
 * on disk, or cloned from a remote, is not trusted: the directories that hold its configuration must belong
 * to the account running this process, its object format must be the one JGit reads, and no {@code filter.*}
 * command it can reach is ever run.
 *
 * <p>Two policies say which filter drivers are set aside. {@link FilterPolicy#REPOSITORY_DECLARED} (a local
 * repository the user already owns) neutralises the drivers the repository's own configuration declares and
 * leaves the user's and the system's alone. {@link FilterPolicy#EVERY_DRIVER} (a repository fetched on
 * request) neutralises every driver of the effective configuration, so the content that is checked out and
 * compared is the raw content of the Git objects. In both, each driver is pointed at a built-in
 * pass-through in memory only; no configuration file is written.</p>
 */
final class TrustedRepositoryOpening {

    /** Which {@code filter.*} drivers are set aside when a repository is opened. */
    enum FilterPolicy {
        /** The drivers declared by the repository's own configuration (included files comprised). */
        REPOSITORY_DECLARED,
        /** Every driver of the effective configuration: repository, user and system. */
        EVERY_DRIVER
    }

    /** A repository opened under the trust rules, and what had to be set aside to open it. */
    record Opened(Repository repository, Path root, boolean filtersNotApplied) {
    }

    private static final String CONFIGURATION = "config";
    private static final String FILTER_SECTION = "filter";
    private static final String USE_BUILTIN_KEY = "useJGitBuiltin";
    private static final String EXTENSIONS_HEADER = "[extensions]";
    private static final String SHA1 = "sha1";
    private static final String SHA256 = "sha256";
    private static final String UNUSABLE_REPOSITORY =
            "The Git repository of the project cannot be used: its .git entry is unreadable, damaged or not supported";
    private static final Supplier<UserPrincipal> NEW_FILE_OWNER = new NewFileOwner();

    private final Supplier<UserPrincipal> expectedOwner;

    /** {@code expectedOwner} {@code null} means the owner the system gives a file this process creates. */
    TrustedRepositoryOpening(Supplier<UserPrincipal> expectedOwner) {
        this.expectedOwner = expectedOwner != null ? expectedOwner : NEW_FILE_OWNER;
    }

    /**
     * Opens the repository that contains {@code projectRoot}, found by walking up from it, with the filters
     * of the repository's own configuration set aside.
     *
     * @throws NotAGitRepositoryException when neither {@code projectRoot} nor a directory above holds a {@code .git} entry
     */
    Opened openContaining(Path projectRoot) throws IOException {
        Objects.requireNonNull(projectRoot, "projectRoot");
        Path root = projectRoot.toRealPath();
        if (!Files.isDirectory(root)) {
            throw new IllegalArgumentException("projectRoot must be an existing directory: " + leafName(projectRoot));
        }
        // No readEnvironment(): GIT_DIR, GIT_WORK_TREE and GIT_CEILING_DIRECTORIES must not redirect
        // the analysis to a repository other than the one under the requested root.
        File gitDirectory = new RepositoryPlaces(root, FS.DETECTED).gitDirectoryFrom(root);
        if (gitDirectory == null) {
            Path holder = nearestGitEntryHolder(root);
            if (holder == null) throw new NotAGitRepositoryException(leafName(root));
            throw refusalOfUnrecognizedEntry(holder, root);
        }
        return adopt(new FileRepositoryBuilder().setGitDir(gitDirectory), root, FilterPolicy.REPOSITORY_DECLARED);
    }

    /**
     * The closest directory, {@code root} or one above, that holds a {@code .git} entry of any kind; {@code null} only
     * when there is none.
     */
    static Path nearestGitEntryHolder(Path root) throws IOException {
        Path directory = root;
        while (directory != null && !holdsGitEntry(directory)) directory = directory.getParent();
        return directory;
    }

    /** Whether {@code directory} holds a {@code .git} entry, of any kind and even if it leads nowhere. */
    static boolean holdsGitEntry(Path directory) throws IOException {
        try {
            Files.readAttributes(
                    directory.resolve(Constants.DOT_GIT), BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
            return true;
        } catch (NoSuchFileException absent) {
            return false;
        } catch (IOException ignored) {
            throw unusable();
        }
    }

    /** Whether JGit takes {@code directory} for a repository; none is opened, and its places were judged before. */
    static boolean isRecognised(File directory, FS fs) {
        return FileKey.isGitRepository(directory, fs);
    }

    /** One refusal for every repository that cannot be used; it names neither the path nor the cause. */
    static IOException unusable() {
        return new IOException(UNUSABLE_REPOSITORY);
    }

    /**
     * JGit passes over an entry it does not recognise, such as that of a SHA-256 repository with a detached
     * {@code HEAD}: when its configuration can be trusted and read, the format it declares tells why.
     */
    private IOException refusalOfUnrecognizedEntry(Path holder, Path root) {
        Path entry = holder.resolve(Constants.DOT_GIT);
        if (Files.isDirectory(entry)) {
            FileRepositoryBuilder builder = new FileRepositoryBuilder()
                    .setWorkTree(holder.toFile())
                    .setGitDir(entry.toFile());
            try {
                adopt(builder, root, FilterPolicy.REPOSITORY_DECLARED).repository().close();
            } catch (UnsupportedObjectFormatException format) {
                return format;
            } catch (IOException | RuntimeException ignored) {
                // Refused below: the message of the file system would name the absolute path.
            }
        }
        return unusable();
    }

    /**
     * Opens the repository whose work tree is exactly {@code repositoryRoot}, with every filter driver set
     * aside. A root without its own {@code .git} directory is refused, never searched upward.
     */
    Opened openExact(Path repositoryRoot) throws IOException {
        Objects.requireNonNull(repositoryRoot, "repositoryRoot");
        Path root = repositoryRoot.toRealPath();
        Path gitDirectory = root.resolve(Constants.DOT_GIT);
        if (!Files.isDirectory(gitDirectory, LinkOption.NOFOLLOW_LINKS)) {
            throw new IOException("The materialized repository has no Git directory: " + leafName(root));
        }
        FileRepositoryBuilder builder = new FileRepositoryBuilder()
                .setWorkTree(root.toFile())
                .setGitDir(gitDirectory.toFile());
        return adopt(builder, root, FilterPolicy.EVERY_DRIVER);
    }

    private Opened adopt(FileRepositoryBuilder builder, Path root, FilterPolicy policy) throws IOException {
        // JGit reads the configuration, inclusions comprised, as it builds the repository, and goes where it says: the
        // limits and the places are checked first.
        FS fs = FS.DETECTED;
        RepositoryPlaces places = new RepositoryPlaces(root, fs);
        File commonDirectory = places.commonDirectory(builder.getGitDir());
        places.requireBeforeBuilding(builder.getGitDir(), commonDirectory,
                DeclaredConfiguration.read(new File(commonDirectory, CONFIGURATION), fs));
        Repository repository;
        try {
            repository = builder.setFS(fs).setGitCommonDir(commonDirectory).build();
        } catch (IllegalArgumentException ignored) {
            // JGit reports an unreadable configuration with the absolute path of the file, and the
            // repository is not trusted: the refusal names neither the path nor the parser failure.
            throw new IOException(DeclaredConfiguration.INVALID);
        }
        try {
            // A linked worktree keeps its own git dir but shares configuration, objects and hooks with the
            // main repository (the common directory): both are written by whoever owns them.
            requireExpectedOwner(repository.getDirectory().toPath());
            requireExpectedOwner(repository.getCommonDirectory().toPath());
            Config declared = declaredByTheRepository(repository);
            requireSha1Objects(declared);
            places.requireBeforeReading(builder.getGitDir(), commonDirectory);
            return new Opened(repository, root, redirectFiltersToPassThrough(repository, declared, policy));
        } catch (IOException | RuntimeException failure) {
            repository.close();
            throw failure;
        }
    }

    /**
     * A repository found on disk is not trusted: the directories the analysis opens, directly or by
     * walking up from the project root, must belong to the account this process runs as, otherwise
     * their configuration and attributes were written by someone else. The path is resolved first, so a
     * link owned by the user cannot stand for a directory owned by another account.
     */
    private void requireExpectedOwner(Path gitDirectory) throws IOException {
        UserPrincipal found;
        UserPrincipal expected;
        try {
            found = Files.getOwner(gitDirectory.toRealPath());
            expected = expectedOwner.get();
        } catch (IOException | UncheckedIOException | UnsupportedOperationException ignored) {
            throw new IOException(
                    "The owner of the Git repository cannot be read; the analysis is refused (fail-closed)");
        }
        if (!found.equals(expected)) {
            throw new IOException("The Git repository is owned by '" + found.getName()
                    + "', not by the account running this process ('" + expected.getName()
                    + "'); change the repository owner before analysing it");
        }
    }

    /**
     * JGit reads 20-byte identifiers: it opens a SHA-256 repository and returns truncated ones without an error, so the
     * declared format is judged before any reference, index or object is read. The configuration of the user and of the
     * system does not count, as for Git. An included file does count, although Git does not follow inclusions for this
     * key: such a repository is refused even if Git reads it as SHA-1. Every value other than {@code sha1} is refused,
     * on every line that declares one and whatever {@code core.repositoryformatversion} says: a doubt is a refusal.
     */
    private static void requireSha1Objects(Config declared) throws IOException {
        boolean unknown = declaresOnAHeaderLine(textOf(declared), Set.of(EXTENSIONS_HEADER));
        for (String format : declared.getStringList("extensions", null, "objectformat")) {
            if (SHA256.equals(format)) throw UnsupportedObjectFormatException.sha256();
            unknown |= !SHA1.equals(format);
        }
        if (unknown) throw UnsupportedObjectFormatException.unknown();
    }

    /**
     * Git reads a key, or another section header, on the line of a header. JGit keeps the rest of that line as text, out
     * of its values, and gives it back in {@link Config#toText()}. That text is not parsed a second time: one of
     * {@code headers} followed by anything but a comment, or placed after another header, is enough.
     */
    private static boolean declaresOnAHeaderLine(String configuration, Set<String> headers) {
        return anyHeaderLine(configuration, (header, rest) -> headers.contains(header)
                || rest.startsWith("[") && headers.stream().anyMatch(rest::contains));
    }

    /** Whether a configuration holds an {@code includeIf} section, on its own line or after another header. */
    static boolean holdsAConditionalInclusion(Config config) throws IOException {
        return !config.getSubsections("includeIf").isEmpty()
                || anyHeaderLine(textOf(config), (header, rest) -> rest.startsWith("[") && rest.contains("[includeif"));
    }

    /** Whether {@code judge} accepts one header, in lower case, with what follows it on its line, comments aside. */
    private static boolean anyHeaderLine(String configuration, BiPredicate<String, String> judge) {
        for (String text : configuration.split("\n")) {
            String line = text.strip().toLowerCase(Locale.ROOT);
            if (!line.startsWith("[")) continue;
            int end = headerEnd(line);
            String rest = line.substring(end).strip();
            if (rest.isEmpty() || rest.startsWith("#") || rest.startsWith(";")) continue;
            if (judge.test(line.substring(0, end), rest)) return true;
        }
        return false;
    }

    /** Refuses a setting of one of {@code headers} that JGit leaves out because it is on the line of its header. */
    static void refuseSettingsOnAHeaderLine(Config config, Set<String> headers) throws IOException {
        if (declaresOnAHeaderLine(textOf(config), headers)) {
            throw new IOException("A Git configuration holds a setting on the line of its section header, which MINOS "
                    + "does not read; write it on its own line");
        }
    }

    private static String textOf(Config declared) throws IOException {
        try {
            return declared.toText();
        } catch (IllegalArgumentException ignored) {
            // A value JGit loads but cannot write back, such as one that holds a NUL byte.
            throw new IOException(DeclaredConfiguration.INVALID);
        }
    }

    /** The index after the bracket that closes the first header of {@code line}; a subsection name may quote one. */
    private static int headerEnd(String line) {
        boolean quoted = false;
        for (int index = 0; index < line.length(); index++) {
            char character = line.charAt(index);
            if (character == '\\') index++;
            else if (character == '"') quoted = !quoted;
            else if (character == ']' && !quoted) return index + 1;
        }
        return line.length();
    }

    /**
     * Neutralises, in memory only, the {@code filter.*} drivers {@code policy} names: a {@code clean} or
     * {@code smudge} filter is a shell command, and the repository is not trusted to run one. Each such
     * driver is pointed at a built-in pass-through, so the working-tree comparison and the checkout are
     * still computed, on the raw content. {@code useJGitBuiltin} is turned off on each of them, because a
     * driver that asks for a registered built-in filter would otherwise replace the pass-through. JGit does
     * not drop lines that come from an included file, so overriding the value is what covers them. No
     * configuration file is written. Answers whether anything was set aside.
     */
    private static boolean redirectFiltersToPassThrough(Repository repository, Config declared, FilterPolicy policy) {
        Set<String> drivers = switch (policy) {
            case REPOSITORY_DECLARED -> declared.getSubsections(FILTER_SECTION);
            case EVERY_DRIVER -> repository.getConfig().getSubsections(FILTER_SECTION);
        };
        if (drivers.isEmpty()) {
            return false;
        }
        PassThroughFilter.register();
        Config effective = repository.getConfig();
        for (String driver : drivers) {
            effective.setString(FILTER_SECTION, driver, "clean", PassThroughFilter.COMMAND);
            effective.setString(FILTER_SECTION, driver, "smudge", PassThroughFilter.COMMAND);
            effective.setBoolean(FILTER_SECTION, driver, USE_BUILTIN_KEY, false);
        }
        return true;
    }

    /** The repository's own configuration, included files comprised, without that of the user or the system. */
    static Config declaredByTheRepository(Repository repository) throws IOException {
        return DeclaredConfiguration.read(new File(repository.getCommonDirectory(), CONFIGURATION), repository.getFS());
    }

    /**
     * The configuration of the work tree alone, which JGit does not read; empty when there is none. It is returned
     * whatever {@code extensions.worktreeConfig} says.
     */
    static Config declaredByTheWorktree(Repository repository) throws IOException {
        return DeclaredConfiguration.read(new File(repository.getDirectory(), "config.worktree"), repository.getFS());
    }
}
