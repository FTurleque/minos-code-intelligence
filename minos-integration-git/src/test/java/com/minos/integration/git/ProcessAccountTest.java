package com.minos.integration.git;

import com.minos.integration.git.ProcessAccount.Token;
import com.sun.security.auth.module.NTSystem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.GroupPrincipal;
import java.nio.file.attribute.UserPrincipal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * The account of the process, told by the system: it is the owner of the files the process creates, or a refusal.
 * No assertion message prints a domain, a name or a SID, because the logs of the CI are public: the values are
 * compared by {@code assertTrue}, not {@code assertEquals}, and a failed lookup reports only its type.
 */
class ProcessAccountTest {

    private static final FileSystem SYSTEM = FileSystems.getDefault();
    private static final String ADMINISTRATORS = "S-1-5-32-544";
    private static final String MEDIUM = "S-1-16-8192";
    private static final String HIGH = "S-1-16-12288";
    private static final String ELEVATED = "the default owner of an elevated process token is unknown";
    private static final String UNNAMED = "the account of the process token is unknown";
    private static final String OWNED_BY_A_GROUP =
            "the process is elevated: its new files belong to a group, and its account is refused";

    @TempDir
    Path temp;

    @Test
    void theAccountIsTheOwnerOfTheFilesOfTheProcess() throws Exception {
        UserPrincipal owner = ownerOfANewFile();
        assumeFalse(owner instanceof GroupPrincipal, OWNED_BY_A_GROUP);

        assertSameAccount(owner, ProcessAccount::read);
    }

    @Test
    void theNameOfTheUserPropertyIsNotRead() throws Throwable {
        UserPrincipal owner = ownerOfANewFile();
        assumeFalse(owner instanceof GroupPrincipal, OWNED_BY_A_GROUP);

        withAnotherUserName(() -> assertSameAccount(owner, ProcessAccount::read));
    }

    /** An elevated Windows account gives its files to a group: the account is refused for that reason only. */
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void theAccountOfAnElevatedProcessIsNotTold() throws Exception {
        assumeTrue(ownerOfANewFile() instanceof GroupPrincipal,
                "the process is not elevated: its new files belong to its user");

        assertRefused(ELEVATED, ProcessAccount::read);
    }

    /** Played elevated or not: the refusal of an elevated process would hide a token that is read wrongly. */
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void theTokenIsTheOneOfTheProcessWhateverTheUserProperty() throws Throwable {
        NTSystem system = new NTSystem();
        Set<String> groups = new HashSet<>(List.of(system.getGroupIDs()));
        groups.add(system.getPrimaryGroupID());

        assertIsTheTokenOf(system, groups);
        withAnotherUserName(() -> assertIsTheTokenOf(system, groups));
    }

    @Test
    void anElevatedAdministratorIsNotTold() {
        assertRefused(ELEVATED, new Token("DOMAIN", "user", Set.of(ADMINISTRATORS, HIGH)));
        assertRefused(ELEVATED, new Token("DOMAIN", "user", Set.of(ADMINISTRATORS, "S-1-16-16384")));
    }

    @Test
    void anAdministratorWithoutAReadableIntegrityLabelIsNotTold() {
        assertRefused(ELEVATED, new Token("DOMAIN", "user", Set.of(ADMINISTRATORS)));
        assertRefused(ELEVATED, new Token("DOMAIN", "user", Set.of(ADMINISTRATORS, "S-1-16-unknown")));
        assertRefused(ELEVATED, new Token("DOMAIN", "user", Set.of(ADMINISTRATORS, MEDIUM, HIGH)));
    }

    @Test
    void aTokenWithoutAnAccountIsNotTold() {
        assertRefused(UNNAMED, new Token("DOMAIN", null, Set.of(MEDIUM)));
        assertRefused(UNNAMED, new Token(null, "user", Set.of(MEDIUM)));
    }

    @Test
    void anAccountTheSystemDoesNotKnowIsNotTold() {
        Token unknown = new Token("no-such-domain", "no-such-account", Set.of(MEDIUM));

        assertThrows(IOException.class, () -> ProcessAccount.ownerOfNewFiles(unknown, SYSTEM));
    }

    /** The same account, seen with and without the administrators group its filtered token lists. */
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void anAccountThatIsNotElevatedIsTheUserOfTheToken() {
        NTSystem token = new NTSystem();
        UserPrincipal user = accountOf(() -> SYSTEM.getUserPrincipalLookupService()
                .lookupPrincipalByName(token.getDomain() + "\\" + token.getName()));

        assertSameAccount(user, () -> ProcessAccount.ownerOfNewFiles(
                new Token(token.getDomain(), token.getName(), Set.of(ADMINISTRATORS, MEDIUM)), SYSTEM));
        assertSameAccount(user, () -> ProcessAccount.ownerOfNewFiles(
                new Token(token.getDomain(), token.getName(), Set.of(HIGH)), SYSTEM));
    }

    private UserPrincipal ownerOfANewFile() throws IOException {
        return Files.getOwner(Files.createFile(temp.resolve("own")));
    }

    private static void withAnotherUserName(Executable assertion) throws Throwable {
        String declared = System.getProperty("user.name");
        System.setProperty("user.name", "another-account");
        try {
            assertion.execute();
        } finally {
            System.setProperty("user.name", declared);
        }
    }

    private static void assertIsTheTokenOf(NTSystem system, Set<String> groups) throws IOException {
        Token token = ProcessAccount.token();

        assertTrue(system.getDomain().equals(token.domain()), "the domain is not the one of the process token");
        assertTrue(system.getName().equals(token.name()), "the name is not the one of the process token");
        assertTrue(groups.equals(token.groupSids()), "the groups are not those of the process token");
    }

    private static void assertSameAccount(UserPrincipal expected, AccountRead read) {
        assertTrue(expected.equals(accountOf(read)), "the account is not the expected one");
    }

    /** The message of a failed lookup is the name of the account: only the type of the failure is reported. */
    private static UserPrincipal accountOf(AccountRead read) {
        try {
            return read.get();
        } catch (IOException refused) {
            return fail("the account is refused by " + refused.getClass().getSimpleName());
        }
    }

    private static void assertRefused(String reason, Token token) {
        assertRefused(reason, () -> ProcessAccount.ownerOfNewFiles(token, SYSTEM));
    }

    private static void assertRefused(String reason, AccountRead read) {
        IOException refusal = assertThrows(IOException.class, read::get);
        assertTrue(reason.equals(refusal.getMessage()), "the account is refused for another reason than: " + reason);
    }

    @FunctionalInterface
    private interface AccountRead {
        UserPrincipal get() throws IOException;
    }
}
