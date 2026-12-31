package com.minos.integration.git;

import com.minos.domain.git.RepositoryView;
import org.eclipse.jgit.api.Git;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.UserPrincipal;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The owner expected of a repository: a throw-away file decides, the account of the process only stands in for it. */
class NewFileOwnerTest {

    private static final UserPrincipal ANOTHER_ACCOUNT = () -> "another-account";

    @TempDir
    Path temp;

    @Test
    void aFileThatCanBeCreatedDecidesAndTheAccountIsNotAsked() throws Exception {
        Path directory = temp.resolve("owner-probe");
        NewFileOwner owner = new NewFileOwner(() -> directory, () -> {
            throw new AssertionError("the account must not be asked");
        });

        UserPrincipal first = owner.get();

        assertEquals(Files.getOwner(Files.createFile(temp.resolve("own"))), first);
        assertSame(first, owner.get());
        assertEquals(List.of(), entries(directory), "the throw-away file must not remain");
    }

    @Test
    void theAccountStandsInWhenTheFileCannotBeCreatedAndNothingIsWritten() throws Exception {
        Path refused = refusedDirectory();
        List<String> before = entries(temp);

        assertSame(ANOTHER_ACCOUNT, new NewFileOwner(() -> refused, () -> ANOTHER_ACCOUNT).get());

        assertEquals(before, entries(temp));
    }

    @Test
    void theAccountIsNotKeptOnceTheFileCanBeCreated() throws Exception {
        AtomicReference<Path> directory = new AtomicReference<>(refusedDirectory());
        NewFileOwner owner = new NewFileOwner(directory::get, () -> ANOTHER_ACCOUNT);
        assertSame(ANOTHER_ACCOUNT, owner.get());

        directory.set(temp.resolve("owner-probe"));

        assertEquals(Files.getOwner(temp.resolve("file")), owner.get());
    }

    @Test
    void anUnknownAccountIsAFailureThatIsNotKept() throws Exception {
        Path refused = refusedDirectory();
        AtomicInteger calls = new AtomicInteger();
        NewFileOwner owner = new NewFileOwner(() -> refused, () -> {
            if (calls.getAndIncrement() == 0) throw new IOException("unknown account");
            return ANOTHER_ACCOUNT;
        });

        assertThrows(UncheckedIOException.class, owner::get);
        assertSame(ANOTHER_ACCOUNT, owner.get());
    }

    @Test
    void anAccountThatIsNotAnsweredIsAFailure() throws Exception {
        Path refused = refusedDirectory();

        assertThrows(UncheckedIOException.class, new NewFileOwner(() -> refused, () -> null)::get);
    }

    @Test
    void aRepositoryOfAnotherAccountIsStillRefusedWhenTheAccountStandsIn() throws Exception {
        Path repository = repository();
        Path refused = refusedDirectory();
        GitIntelligenceService service = service(new NewFileOwner(() -> refused, () -> ANOTHER_ACCOUNT));

        IOException failure = assertThrows(IOException.class, () -> service.inspect(repository));

        assertTrue(failure.getMessage().contains("not owned by the account running this process"), failure.getMessage());
        assertFalse(failure.getMessage().contains(Files.getOwner(repository.resolve(".git")).getName()),
                failure.getMessage());
    }

    @Test
    void aRepositoryIsRefusedWhenNeitherTheFileNorTheAccountAnswers() throws Exception {
        Path repository = repository();
        Path refused = refusedDirectory();
        GitIntelligenceService service = service(new NewFileOwner(() -> refused, () -> {
            throw new IOException("unknown account");
        }));

        IOException failure = assertThrows(IOException.class, () -> service.inspect(repository));

        assertTrue(failure.getMessage().contains("cannot be read"), failure.getMessage());
        assertFalse(failure.getMessage().contains(temp.toString()), failure.getMessage());
    }

    @Test
    void aRepositoryOfTheStandingAccountIsReadLikeBefore() throws Exception {
        Path repository = repository();
        Path refused = refusedDirectory();
        UserPrincipal own = Files.getOwner(Files.createFile(temp.resolve("own")));

        RepositoryView view = service(new NewFileOwner(() -> refused, () -> own)).inspect(repository);

        assertEquals(new GitIntelligenceService().inspect(repository), view);
    }

    private static GitIntelligenceService service(NewFileOwner owner) {
        return new GitIntelligenceService(GitIntelligenceService.ActivityBudget.DEFAULT, owner);
    }

    /** A directory no file can be created in, whatever the account and the system: its parent is a file. */
    private Path refusedDirectory() throws IOException {
        return Files.writeString(temp.resolve("file"), "not a directory").resolve("owner-probe");
    }

    private Path repository() throws Exception {
        Path root = Files.createDirectories(temp.resolve("repository"));
        try (Git git = Git.init().setDirectory(root.toFile()).call()) {
            git.commit().setAllowEmpty(true).setMessage("initial").setAuthor("Dev", "dev@example.invalid")
                    .setCommitter("Dev", "dev@example.invalid").call();
        }
        return root;
    }

    private static List<String> entries(Path directory) throws IOException {
        try (var listing = Files.list(directory)) {
            return listing.map(path -> path.getFileName().toString()).sorted().toList();
        }
    }
}
