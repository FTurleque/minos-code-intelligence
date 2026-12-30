package com.minos.integration.git;

import com.minos.diagnostics.PublicErrorMessages;
import com.minos.git.ProjectFileListing;
import com.minos.source.ProjectIgnoreRules;
import com.minos.source.SourceBudgetPolicy;
import org.eclipse.jgit.lib.Config;
import org.eclipse.jgit.lib.Constants;
import org.eclipse.jgit.lib.Repository;
import org.eclipse.jgit.util.SystemReader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.nio.file.attribute.UserPrincipal;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Lists the files of a project under the complete exclusion rules of Git, read from a repository opened by
 * {@link TrustedRepositoryOpening}. No object and no index entry of the repository is read.
 *
 * <p>The project is outside Git only when no {@code .git} entry exists at its root nor above. An entry that is present
 * but unusable refuses the listing: JGit would go on searching above it, or answer as for a project without a
 * repository.</p>
 */
public final class GitProjectFileListing implements ProjectFileListing {

    private static final String UNUSABLE_REPOSITORY =
            "The Git repository of the project cannot be used, so its ignore rules cannot be applied";
    private static final String CORE = "core";
    private static final String EXCLUDES_FILE = "excludesFile";
    private static final String IGNORE_CASE = "ignoreCase";
    private static final String REPOSITORY_NAMES_AN_OUTSIDE_FILE = "The repository names a Git ignore file outside its "
            + "work tree; move this core.excludesFile setting to the configuration of the user";
    /** The headers of the settings that lead to the exclusion rules. */
    private static final Set<String> RULE_HEADERS = Set.of("[core]", "[include]");

    /** The rules that hold for the whole work tree, and whether a conditional configuration was not read. */
    private record RepositoryRules(GitIgnoreRules rules, boolean conditionalConfiguration) {
    }

    private final TrustedRepositoryOpening opening;
    private final long maxRuleCost;

    public GitProjectFileListing() {
        this(null, GitIgnoreRules.MAX_COST);
    }

    /** Test seam: the owner a repository must have ({@code null} for this account), and what its rules may cost. */
    GitProjectFileListing(Supplier<UserPrincipal> expectedOwner, long maxRuleCost) {
        this.opening = new TrustedRepositoryOpening(expectedOwner);
        this.maxRuleCost = maxRuleCost;
    }

    @Override
    public FileListing list(Path projectRoot, ProjectIgnoreRules ignoreRules, SourceBudgetPolicy budget)
            throws IOException {
        Objects.requireNonNull(ignoreRules, "ignoreRules");
        Objects.requireNonNull(budget, "budget");
        Path root = realDirectory(Objects.requireNonNull(projectRoot, "projectRoot"));
        Path workTree = root;
        while (workTree != null && !holdsGitEntry(workTree)) workTree = workTree.getParent();
        if (workTree == null) return new ProjectTreeWalk(root, ignoreRules, budget, null, false, "").list();

        RepositoryRules repositoryRules = repositoryRules(root, workTree);
        GitIgnoreRules gitRules = repositoryRules.rules();
        boolean conditional = repositoryRules.conditionalConfiguration();
        String prefix = "";
        if (!root.equals(workTree)) {
            Path directory = workTree;
            for (Path component : workTree.relativize(root)) {
                gitRules.enter(directory, prefix);
                String path = prefix + component;
                // Git reads nothing in a directory it ignores: the whole project is set aside.
                if (gitRules.ignored(path, true)) {
                    return new FileListing(true, false, conditional, List.of());
                }
                directory = directory.resolve(component);
                prefix = path + "/";
            }
        }
        return new ProjectTreeWalk(root, ignoreRules, budget, gitRules, conditional, prefix).list();
    }

    private static Path realDirectory(Path projectRoot) throws IOException {
        try {
            Path root = projectRoot.toRealPath();
            if (Files.isDirectory(root)) return root;
        } catch (IOException ignored) {
            // Refused below: this message would name the absolute path.
        }
        throw new IOException("The project root is not a readable directory");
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

    /** The rules that hold for the whole work tree, the weakest first: those of the user, then {@code info/exclude}. */
    private RepositoryRules repositoryRules(Path root, Path workTree) throws IOException {
        try (Repository repository = openHeldBy(root, workTree)) {
            Config worktree = TrustedRepositoryOpening.declaredByTheWorktree(repository);
            boolean conditional = refuseSettingsNotRead(repository, worktree);
            GitIgnoreRules rules = new GitIgnoreRules(
                    repository.getConfig().getBoolean(CORE, null, IGNORE_CASE, false), maxRuleCost);
            addConfiguredExcludes(rules, repository, workTree);
            rules.addConfinedFile(repository.getCommonDirectory().toPath(), Path.of("info", "exclude"));
            return new RepositoryRules(rules, conditional);
        } catch (RuntimeException ignored) {
            throw unusable();
        }
    }

    /**
     * Refuses a setting on the exclusion rules that Git reads and JGit leaves out: one of {@code config.worktree}, or
     * one on the line of its header. Tells whether a file is included under a condition, which JGit does not read
     * either.
     */
    private static boolean refuseSettingsNotRead(Repository repository, Config worktree) throws IOException {
        if (worktree.getString(CORE, null, EXCLUDES_FILE) != null
                || worktree.getString(CORE, null, IGNORE_CASE) != null) {
            throw new IOException("The configuration of this Git worktree changes how its ignore rules are read; move "
                    + "core.excludesFile and core.ignoreCase out of config.worktree");
        }
        boolean conditional = TrustedRepositoryOpening.holdsAConditionalInclusion(worktree);
        TrustedRepositoryOpening.refuseSettingsOnAHeaderLine(worktree, RULE_HEADERS);
        for (Config config = repository.getConfig(); config != null; config = config.getBaseConfig()) {
            conditional |= TrustedRepositoryOpening.holdsAConditionalInclusion(config);
            TrustedRepositoryOpening.refuseSettingsOnAHeaderLine(config, RULE_HEADERS);
        }
        return conditional;
    }

    /** The repository of the {@code .git} entry {@code workTree} holds, and no other. */
    private Repository openHeldBy(Path root, Path workTree) throws IOException {
        Repository repository;
        try {
            repository = opening.openContaining(root).repository();
        } catch (IOException refused) {
            // The refusals of the opening are texts of MINOS; a failure of the file system names an absolute path.
            throw refused.getMessage() == null || PublicErrorMessages.looksSensitive(refused.getMessage())
                    ? unusable() : refused;
        }
        try {
            // An entry JGit does not recognise sends it above, and a configuration may name another work tree.
            if (!repository.isBare() && repository.getWorkTree().toPath().toRealPath().equals(workTree)) {
                return repository;
            }
        } catch (IOException | RuntimeException ignored) {
            // Refused below.
        }
        repository.close();
        throw unusable();
    }

    /**
     * {@code core.excludesFile}, or its default place. A file the repository itself names is content that is not
     * trusted: it must lie in the work tree, and it is not even looked for elsewhere, on a network share for instance.
     */
    private static void addConfiguredExcludes(GitIgnoreRules rules, Repository repository, Path workTree)
            throws IOException {
        String declared = TrustedRepositoryOpening.declaredByTheRepository(repository)
                .getString(CORE, null, EXCLUDES_FILE);
        if (declared != null) {
            if (declared.isEmpty()) return;
            if (interpolated(declared)) throw new IOException(REPOSITORY_NAMES_AN_OUTSIDE_FILE);
            Path file = workTree.resolve(declared).normalize();
            if (file.equals(workTree) || !file.startsWith(workTree)) {
                throw new IOException(REPOSITORY_NAMES_AN_OUTSIDE_FILE);
            }
            rules.addConfinedFile(workTree, workTree.relativize(file));
            return;
        }
        String configured = repository.getConfig().getString(CORE, null, EXCLUDES_FILE);
        if (configured != null && !configured.startsWith("~/") && interpolated(configured)) {
            throw new IOException("The core.excludesFile setting of the user has a form MINOS does not read; write the "
                    + "path of the file");
        }
        Path file = repository.getConfig().getPath(
                CORE, null, EXCLUDES_FILE, repository.getFS(), workTree.toFile(), null);
        if (file == null) {
            Path configuration = SystemReader.getInstance().getXdgConfigDirectory(repository.getFS());
            if (configuration != null) file = configuration.resolve("git").resolve("ignore");
        }
        if (file != null) rules.addUserFile(file);
    }

    /** Whether Git turns this value into another path: a home directory, its own prefix or a marked path. */
    private static boolean interpolated(String path) {
        return path.startsWith("~") || path.startsWith("%(") || path.startsWith(":(");
    }

    /** One refusal for every repository that cannot be used; it names neither the path nor the cause. */
    private static IOException unusable() {
        return new IOException(UNUSABLE_REPOSITORY);
    }
}
