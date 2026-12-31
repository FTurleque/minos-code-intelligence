package com.minos.integration.git;

import com.minos.git.ProjectFileListing.FileListing;
import com.minos.git.ProjectFileListing.ListedFile;
import com.minos.io.FileTreeOperations;
import com.minos.source.ProjectIgnoreRules;
import com.minos.source.SourceBudgetPolicy;
import org.eclipse.jgit.lib.Constants;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.List;

/**
 * One walk over the files of a project. A directory Git ignores, a hardened directory of MINOS, a repository inside the
 * project, a link and a junction are not entered. One instance serves one walk.
 */
final class ProjectTreeWalk extends SimpleFileVisitor<Path> {

    /** The characters of the listed paths: the budget of files alone would let long names fill the heap. */
    static final long MAX_LISTED_PATH_CHARS = 32L * 1024L * 1024L;

    private final Path root;
    private final ProjectIgnoreRules ignoreRules;
    private final SourceBudgetPolicy.Tracker budget;
    /** {@code null} when the project is in no Git repository. */
    private final GitIgnoreRules gitRules;
    private final boolean conditionalConfiguration;
    /** The path of the project from the root of the work tree, empty or ending with {@code /}. */
    private final String prefix;
    private final List<ListedFile> files = new ArrayList<>();
    private long pathChars;
    private boolean nestedRepositories;

    ProjectTreeWalk(Path root, ProjectIgnoreRules ignoreRules, SourceBudgetPolicy budget, GitIgnoreRules gitRules,
                    boolean conditionalConfiguration, String prefix) {
        this.root = root;
        this.ignoreRules = ignoreRules;
        this.budget = budget.tracker("project file listing");
        this.gitRules = gitRules;
        this.conditionalConfiguration = conditionalConfiguration;
        this.prefix = prefix;
    }

    FileListing list() throws IOException {
        try {
            Files.walkFileTree(root, this);
        } catch (UncheckedIOException refused) {
            // The rules of MINOS exceeded their budget, or were interrupted.
            throw refused.getCause();
        }
        return new FileListing(gitRules != null, nestedRepositories, conditionalConfiguration, files);
    }

    @Override
    public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) throws IOException {
        budget.accountTraversalEntry();
        if (directory.equals(root)) {
            if (gitRules != null) gitRules.enter(root, prefix);
            return FileVisitResult.CONTINUE;
        }
        Path relative = root.relativize(directory);
        if (!FileTreeOperations.isRecursableDirectory(attributes)
                || Constants.DOT_GIT.equalsIgnoreCase(directory.getFileName().toString())
                || ignoredByGit(relative, true) || ignoreRules.isIgnored(relative, true)) {
            // As for Git, a directory a rule names takes its content with it, where the index looks at each file alone.
            return FileVisitResult.SKIP_SUBTREE;
        }
        if (TrustedRepositoryOpening.holdsGitEntry(directory)) {
            // As for Git, the files of a repository inside another are not its own, and their rules are elsewhere.
            nestedRepositories = true;
            return FileVisitResult.SKIP_SUBTREE;
        }
        if (gitRules != null) gitRules.enter(directory, prefix + portable(relative) + "/");
        return FileVisitResult.CONTINUE;
    }

    @Override
    public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
        budget.accountTraversalEntry();
        if (!attributes.isRegularFile() || attributes.isSymbolicLink() || attributes.isOther()) {
            return FileVisitResult.CONTINUE;
        }
        Path relative = root.relativize(file);
        if (ignoredByGit(relative, false) || ignoreRules.isIgnored(relative, false)) return FileVisitResult.CONTINUE;
        budget.accountRegularFile(attributes.size());
        String path = portable(relative);
        pathChars += path.length();
        if (pathChars > MAX_LISTED_PATH_CHARS) {
            throw new IOException("project file listing exceeds its limit of path characters");
        }
        files.add(new ListedFile(path, attributes.size(), attributes.lastModifiedTime()));
        return FileVisitResult.CONTINUE;
    }

    /** As for the index: an unreadable entry is passed over only when it is ignored, whatever its kind. */
    @Override
    public FileVisitResult visitFileFailed(Path entry, IOException failure) throws IOException {
        budget.accountTraversalEntry();
        if (entry.equals(root)) throw new IOException("The project root is not a readable directory");
        Path relative = root.relativize(entry);
        if (failure instanceof NoSuchFileException || ignoreRules.isSkippableWhenUnreadable(relative)
                || ignoredByGit(relative, true) || ignoredByGit(relative, false)) {
            return FileVisitResult.CONTINUE;
        }
        throw ProjectIgnoreRules.unreadableFailure(relative, failure);
    }

    @Override
    public FileVisitResult postVisitDirectory(Path directory, IOException failure) throws IOException {
        if (failure != null) {
            throw directory.equals(root) ? new IOException("The project root is not a readable directory")
                    : ProjectIgnoreRules.unreadableFailure(root.relativize(directory), failure);
        }
        if (gitRules != null) gitRules.leave();
        return FileVisitResult.CONTINUE;
    }

    private boolean ignoredByGit(Path relative, boolean directory) throws IOException {
        return gitRules != null && gitRules.ignored(prefix + portable(relative), directory);
    }

    /** Built from the components: on Linux a backslash is an ordinary character of a name. */
    private static String portable(Path relative) {
        if (relative.getNameCount() == 1) return relative.toString();
        StringBuilder path = new StringBuilder();
        for (Path component : relative) {
            if (!path.isEmpty()) path.append('/');
            path.append(component);
        }
        return path.toString();
    }
}
