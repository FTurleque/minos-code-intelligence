package com.minos.context;

import com.minos.testsupport.BoundedChildJvm;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A source of the largest accepted size, made of lines of one character, read in a child JVM: one object per line
 * would take more than twice its heap, while the text and the position of each line take a quarter of it.
 */
class LocalSourceReaderHeapTest {

    private static final int LINES = 8 * 1_024 * 1_024;
    private static final String SOURCE = "Lines.txt";

    @Test
    void aRangeAtTheEndOfTheLargestSourceMadeOfShortLinesIsRead(@TempDir Path root, @TempDir Path scratch) throws Exception {
        Files.writeString(root.resolve(SOURCE), "a\n".repeat(LINES - 1) + "z\n");
        assertEquals(16L * 1_024 * 1_024, Files.size(root.resolve(SOURCE)));

        String output = BoundedChildJvm.run(
                scratch, "192m", Duration.ofMinutes(5), RangeProbe.class, root.toString());

        assertEquals(List.of("lines=" + (LINES - 1) + "-" + LINES + " of " + LINES + " content=a,z"),
                output.lines().filter(line -> line.startsWith("lines=")).toList(), output);
    }

    /** Runs in the child JVM. */
    public static final class RangeProbe {
        public static void main(String[] arguments) throws Exception {
            SourceExcerpt range = new LocalSourceReader(Path.of(arguments[0])).read(SOURCE).orElseThrow()
                    .range(LINES - 1, LINES, 100);
            System.out.println("lines=" + range.startLine() + "-" + range.endLine() + " of " + range.totalFileLines()
                    + " content=" + range.content().replace('\n', ','));
        }
    }
}
