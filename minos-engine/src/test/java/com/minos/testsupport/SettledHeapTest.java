package com.minos.testsupport;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettledHeapTest {

    private static final int ROUNDS = 5;

    private final AtomicInteger readings = new AtomicInteger();

    @Test
    void aHeapThatNeverSettlesFailsTheMeasure() {
        LongSupplier alwaysDifferent = readings::incrementAndGet;

        AssertionError error = assertThrows(AssertionError.class, () -> SettledHeap.bytes(alwaysDifferent, ROUNDS));

        assertTrue(error.getMessage().contains("never settled"), error.getMessage());
        assertTrue(error.getMessage().contains(ROUNDS + " rounds"), error.getMessage());
        assertEquals(ROUNDS, readings.get(), "the measure gives up after exactly its number of rounds");
    }

    @Test
    void aHeapThatSettlesAtTheLastRoundIsMeasured() {
        assertEquals(100L, SettledHeap.bytes(readingsOf(400L, 300L, 200L, 100L, 100L), ROUNDS));
        assertEquals(ROUNDS, readings.get());
    }

    @Test
    void theMeasureIsTheCommonValueOfTheFirstTwoEqualConsecutiveReadings() {
        assertEquals(200L, SettledHeap.bytes(readingsOf(200L, 300L, 200L, 200L, 100L), ROUNDS));
        assertEquals(4, readings.get(), "nothing is read once two consecutive readings are equal");
    }

    @Test
    void theHeapOfThisJvmIsReadAfterACollection() {
        assertTrue(SettledHeap.bytes() > 0L);
    }

    private LongSupplier readingsOf(long... values) {
        return () -> values[readings.getAndIncrement()];
    }
}
