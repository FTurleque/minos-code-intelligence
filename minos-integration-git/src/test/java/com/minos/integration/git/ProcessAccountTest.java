package com.minos.integration.git;

import com.minos.integration.git.ProcessAccount.Token;
import com.sun.security.auth.module.NTSystem;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.GroupPrincipal;
import java.nio.file.attribute.UserPrincipal;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The account of the process, told by the system: it is the owner of the files the process creates, or a refusal. */
class ProcessAccountTest {

    private static final FileSystem SYSTEM = FileSystems.getDefault();
    private static final String ADMINISTRATORS = "S-1-5-32-544";
    private static final String MEDIUM = "S-1-16-8192";
    private static final String HIGH = "S-1-16-12288";

    @TempDir
    Path temp;

    /** An elevated Windows account gives its files to a group: the account must then not be told at all. */
    @Test
    void theAccountIsTheOwnerOfTheFilesOfTheProcessOrIsNotTold() throws Exception {
        UserPrincipal owner = Files.getOwner(Files.createFile(temp.resolve("own")));

        if (owner instanceof GroupPrincipal) {
            assertThrows(IOException.class, ProcessAccount::read);
        } else {
            assertEquals(owner, ProcessAccount.read());
        }
    }

    @Test
    void theNameOfTheUserPropertyIsNotRead() throws Exception {
        UserPrincipal owner = Files.getOwner(Files.createFile(temp.resolve("own")));
        String declared = System.getProperty("user.name");
        System.setProperty("user.name", "another-account");
        try {
            if (owner instanceof GroupPrincipal) {
                assertThrows(IOException.class, ProcessAccount::read);
            } else {
                assertEquals(owner, ProcessAccount.read());
            }
        } finally {
            System.setProperty("user.name", declared);
        }
    }

    @Test
    void anElevatedAdministratorIsNotTold() {
        assertRefused(new Token("DOMAIN", "user", Set.of(ADMINISTRATORS, HIGH)));
        assertRefused(new Token("DOMAIN", "user", Set.of(ADMINISTRATORS, "S-1-16-16384")));
    }

    @Test
    void anAdministratorWithoutAReadableIntegrityLabelIsNotTold() {
        assertRefused(new Token("DOMAIN", "user", Set.of(ADMINISTRATORS)));
        assertRefused(new Token("DOMAIN", "user", Set.of(ADMINISTRATORS, "S-1-16-unknown")));
        assertRefused(new Token("DOMAIN", "user", Set.of(ADMINISTRATORS, MEDIUM, HIGH)));
    }

    @Test
    void aTokenWithoutAnAccountIsNotTold() {
        assertRefused(new Token("DOMAIN", null, Set.of(MEDIUM)));
        assertRefused(new Token(null, "user", Set.of(MEDIUM)));
    }

    @Test
    void anAccountTheSystemDoesNotKnowIsNotTold() {
        assertRefused(new Token("no-such-domain", "no-such-account", Set.of(MEDIUM)));
    }

    /** The same account, seen with and without the administrators group its filtered token lists. */
    @Test
    @EnabledOnOs(OS.WINDOWS)
    void anAccountThatIsNotElevatedIsTheUserOfTheToken() throws Exception {
        NTSystem token = new NTSystem();
        UserPrincipal user = SYSTEM.getUserPrincipalLookupService()
                .lookupPrincipalByName(token.getDomain() + "\\" + token.getName());

        assertEquals(user, ProcessAccount.ownerOfNewFiles(
                new Token(token.getDomain(), token.getName(), Set.of(ADMINISTRATORS, MEDIUM)), SYSTEM));
        assertEquals(user, ProcessAccount.ownerOfNewFiles(
                new Token(token.getDomain(), token.getName(), Set.of(HIGH)), SYSTEM));
    }

    private static void assertRefused(Token token) {
        assertThrows(IOException.class, () -> ProcessAccount.ownerOfNewFiles(token, SYSTEM));
    }
}
