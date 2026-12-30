package com.minos.integration.git;

import com.minos.integration.git.WorkTreeState.LimitExceededException;

import java.io.IOException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * What establishing the state of one work tree may cost, counted as it goes so that the same tree always gives the same
 * answer. One instance serves one comparison.
 */
final class WorkTreeLimits {

    /** The values of production, and the only ones besides those of a test. */
    record Values(long maxEntryCost, int maxHeldEntries, long maxContentBytes, long maxAttributeCost) {
    }

    static final Values DEFAULT = new Values(4_000_000, 250_000, 8L * 1024 * 1024 * 1024, 500_000_000);

    private final Values values;
    private long entryCost;
    private long contentBytes;
    private long attributeCost;

    WorkTreeLimits(Values values) {
        this.values = values;
    }

    /** Counts one entry met by the walk, with the length of its path. */
    void countEntry(int pathLength) throws LimitExceededException {
        entryCost += 1 + pathLength / DiffWalkBounds.BYTES_PER_COST;
        require(entryCost <= values.maxEntryCost());
    }

    /** Counts what comparing the content of one file reads: up to {@code length} bytes, a size that is not trusted. */
    void countContent(long length) throws LimitExceededException {
        contentBytes = OpenTrees.add(contentBytes, length, values.maxContentBytes());
        require(contentBytes <= values.maxContentBytes());
    }

    void countAttributes(long cost) throws LimitExceededException {
        attributeCost = OpenTrees.add(attributeCost, cost, values.maxAttributeCost());
        require(attributeCost <= values.maxAttributeCost());
    }

    /**
     * Counts the entries of {@code directory}, which JGit is about to list whole, and answers how many the walk then
     * holds, {@code held} being those of the directories above.
     */
    int countDirectory(Path directory, int held) throws IOException {
        int entries = held;
        try (DirectoryStream<Path> stream = Files.newDirectoryStream(directory)) {
            for (Path ignored : stream) {
                entries++;
                require(entries <= values.maxHeldEntries());
            }
        } catch (DirectoryIteratorException | IOException unreadable) {
            if (unreadable instanceof LimitExceededException limit) throw limit;
            // JGit takes a directory it cannot list as empty.
        }
        return entries;
    }

    private static void require(boolean within) throws LimitExceededException {
        if (!within) throw new LimitExceededException();
    }
}
