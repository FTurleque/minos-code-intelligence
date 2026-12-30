package com.minos.git;

import com.minos.source.ProjectIgnoreRules;
import com.minos.source.SourceBudgetPolicy;

import java.io.IOException;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Objects;

/**
 * Port: the files of a project that neither the exclusion rules of Git nor those of MINOS set aside. The JGit adapter
 * ({@code GitProjectFileListing}, minos-integration-git) implements it.
 *
 * <p>Unlike {@link ProjectIgnoreRules}, which reads the rules of the project root alone, the rules of Git are complete
 * here: nested {@code .gitignore} files, {@code info/exclude} and the exclusion file of the user. A file a rule sets
 * aside stays aside even when Git tracks it. No link nor junction is followed, and no listed file is opened.</p>
 */
public interface ProjectFileListing {

    /**
     * Lists the files under {@code projectRoot}.
     *
     * @param ignoreRules the rules of MINOS, applied in addition to those of Git
     * @param budget      the bounds of the walk
     * @throws IOException when the rules of Git cannot be read or evaluated, when a repository is present but cannot be
     *                     used, when a directory cannot be read or when a bound is exceeded: never a wider or a partial
     *                     list
     */
    FileListing list(Path projectRoot, ProjectIgnoreRules ignoreRules, SourceBudgetPolicy budget) throws IOException;

    /**
     * The files of a project.
     *
     * @param gitRulesApplied            {@code false} only when the project is in no Git repository
     * @param nestedRepositoriesLeftOut whether a repository inside the project, such as a submodule, was not walked
     * @param conditionalConfigurationLeftOut whether the configuration of Git includes files under a condition, which
     *                                   are not read: an exclusion file one of them names is not applied
     * @param files                      the files, in no particular order
     */
    record FileListing(boolean gitRulesApplied, boolean nestedRepositoriesLeftOut,
                       boolean conditionalConfigurationLeftOut, List<ListedFile> files) {
        public FileListing {
            files = List.copyOf(Objects.requireNonNull(files, "files"));
        }
    }

    /** One file: its path relative to the project, with {@code /} between components, and what its directory says. */
    record ListedFile(String path, long sizeBytes, FileTime lastModified) {
        public ListedFile {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(lastModified, "lastModified");
        }
    }
}
