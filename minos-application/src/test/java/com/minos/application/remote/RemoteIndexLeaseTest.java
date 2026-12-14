package com.minos.application.remote;

import com.minos.testsupport.ParkedThreads;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RemoteIndexLeaseTest {
    @TempDir Path home;

    @Test
    void sameSourceSerializesCompetingOperations() throws Exception {
        try (RemoteIndexLease first = RemoteIndexLease.acquire(home, "remote-cache-key")) {
            CountDownLatch acquired = new CountDownLatch(1);
            CountDownLatch started = new CountDownLatch(1);
            AtomicReference<Thread> contender = new AtomicReference<>();
            try (var executor = Executors.newSingleThreadExecutor()) {
                var future = executor.submit(() -> {
                    contender.set(Thread.currentThread());
                    started.countDown();
                    try (RemoteIndexLease ignored = RemoteIndexLease.acquire(home, "remote-cache-key")) {
                        acquired.countDown();
                    }
                    return null;
                });
                assertTrue(started.await(5, TimeUnit.SECONDS));
                // The contender is observed waiting for the lease, not assumed to be after a delay.
                ParkedThreads.awaitParkedIn(contender.get(), "com.minos.io.BoundedFileLease",
                        future::isDone, Duration.ofSeconds(5));
                assertFalse(acquired.getCount() == 0, "the contender must not hold the lease yet");
                first.close();
                assertTrue(acquired.await(5, TimeUnit.SECONDS));
                future.get(5, TimeUnit.SECONDS);
            }
        }
    }

    @Test
    void theLeaseDirectoryAndItsLockFileAreOwnerOnly() throws Exception {
        try (RemoteIndexLease ignored = RemoteIndexLease.acquire(home, "remote-cache-key")) {
            Path directory = home.resolve("remote-index-leases");
            org.junit.jupiter.api.Assertions.assertEquals(
                    com.minos.io.PrivateLocalStorage.Privacy.ENFORCED,
                    com.minos.io.PrivateLocalStorage.privacyOf(directory));
            try (var locks = java.nio.file.Files.list(directory)) {
                for (Path lock : (Iterable<Path>) locks::iterator) {
                    org.junit.jupiter.api.Assertions.assertEquals(
                            com.minos.io.PrivateLocalStorage.Privacy.ENFORCED,
                            com.minos.io.PrivateLocalStorage.privacyOf(lock));
                }
            }
        }
    }
}
