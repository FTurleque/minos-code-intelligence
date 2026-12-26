package com.minos.integration.git;

import com.minos.io.PrivateLocalStorage;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.UserPrincipal;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * The owner the system gives a file this process creates, which a repository must have to be analysed.
 *
 * <p>It is read once from a throw-away file in the private MINOS directory (never in the shared system temporary
 * directory, and never inside the analysed repository: an analysis writes nothing there and may not be allowed to).
 * The owner of a new file does not depend on the directory that holds it.</p>
 *
 * <p>Only when that file cannot be created, as on a data directory mounted read-only, the account of the process is
 * asked of the system instead. That answer is asked again each time, so the file decides as soon as it can be
 * created. A file that is created and then cannot be read is a failure: nothing replaces it.</p>
 */
final class NewFileOwner implements Supplier<UserPrincipal> {

    /** Tells the account of the process without writing anything. */
    @FunctionalInterface
    interface Account {
        UserPrincipal read() throws IOException;
    }

    private static final String PROBE_DIRECTORY = "owner-probe";

    private final Supplier<Path> directory;
    private final Account account;
    private final AtomicReference<UserPrincipal> known = new AtomicReference<>();

    NewFileOwner() {
        this(NewFileOwner::privateDirectory, ProcessAccount::read);
    }

    NewFileOwner(Supplier<Path> directory, Account account) {
        this.directory = Objects.requireNonNull(directory, "directory");
        this.account = Objects.requireNonNull(account, "account");
    }

    /** @throws UncheckedIOException if the owner cannot be told */
    @Override
    public UserPrincipal get() {
        UserPrincipal owner = known.get();
        if (owner != null) {
            return owner;
        }
        try {
            Path probe;
            try {
                probe = PrivateLocalStorage.createPrivateTempFile(directory.get(), "minos-owner-", ".probe");
            } catch (IOException notWritable) {
                return accountOr(notWritable);
            }
            try {
                known.compareAndSet(null, Files.getOwner(probe));
                return known.get();
            } finally {
                Files.deleteIfExists(probe);
            }
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private UserPrincipal accountOr(IOException notWritable) throws IOException {
        try {
            return Objects.requireNonNull(account.read(), "account");
        } catch (IOException | RuntimeException unknown) {
            notWritable.addSuppressed(unknown);
            throw notWritable;
        }
    }

    /**
     * The rule of {@code MinosHome} ({@code minos.home}, {@code MINOS_HOME}, then {@code ~/.minos}), which an
     * adapter cannot import from the application layer.
     */
    private static Path privateDirectory() {
        String property = System.getProperty("minos.home");
        if (property != null && !property.isBlank()) {
            return Path.of(property).resolve(PROBE_DIRECTORY);
        }
        String environment = System.getenv("MINOS_HOME");
        if (environment != null && !environment.isBlank()) {
            return Path.of(environment).resolve(PROBE_DIRECTORY);
        }
        return Path.of(System.getProperty("user.home")).resolve(".minos").resolve(PROBE_DIRECTORY);
    }
}
