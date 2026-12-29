package com.minos.testsupport;

import java.lang.management.ManagementFactory;
import java.util.function.LongSupplier;

/**
 * Reads the used heap once it is stable, for the tests and tools that measure what an object retains (AUD-TST-06).
 *
 * <p>The heap is collected and read until two consecutive readings are equal, within a bounded number of rounds. No
 * fixed delay is involved: a pause does not prove that the heap is settled. A heap that does not settle fails the
 * measure instead of yielding an arbitrary reading.</p>
 */
public final class SettledHeap {

    private static final int MAXIMUM_ROUNDS = 60;

    private SettledHeap() {
    }

    /** The used heap of this JVM, in bytes; fails when it does not settle. */
    public static long bytes() {
        return bytes(SettledHeap::collectAndRead, MAXIMUM_ROUNDS);
    }

    /** The first value that {@code collectAndRead} yields twice in a row, within {@code maximumRounds} readings. */
    static long bytes(LongSupplier collectAndRead, int maximumRounds) {
        long previous = collectAndRead.getAsLong();
        for (int round = 1; round < maximumRounds; round++) {
            long current = collectAndRead.getAsLong();
            if (current == previous) return current;
            previous = current;
        }
        throw new AssertionError("heap never settled: no two consecutive readings were equal in "
                + maximumRounds + " rounds");
    }

    private static long collectAndRead() {
        System.gc();
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }
}
