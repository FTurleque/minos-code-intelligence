package com.minos.integration.git;

import com.sun.security.auth.module.NTSystem;

import java.io.IOException;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.UserPrincipal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The account the operating system gives the files this process creates, asked of the system without writing
 * anything. Never read from {@code user.name}, which can be set from outside, and never by starting a process.
 *
 * <p>POSIX: the owner of {@code /proc/self}. Windows: the user of the process token. A Windows account that runs
 * elevated is not resolved: the system then gives new files to the token's default owner, usually the
 * Administrators group, and Java reads neither that owner nor a principal from a SID. An account that cannot be
 * told is an {@link IOException}, never a guess.</p>
 */
final class ProcessAccount {

    private static final Path PROCESS_DIRECTORY = Path.of("/proc/self");
    private static final String ADMINISTRATORS_SID = "S-1-5-32-544";
    private static final String INTEGRITY_SID_PREFIX = "S-1-16-";
    private static final int HIGH_INTEGRITY = 0x3000;

    /** What the token of a Windows process says of it: its account name, and the SIDs it carries. */
    record Token(String domain, String name, Set<String> groupSids) {
        Token {
            groupSids = Set.copyOf(groupSids);
        }
    }

    private ProcessAccount() {
    }

    static UserPrincipal read() throws IOException {
        FileSystem system = FileSystems.getDefault();
        if (system.supportedFileAttributeViews().contains("posix")) {
            return Files.getOwner(PROCESS_DIRECTORY);
        }
        return ownerOfNewFiles(token(), system);
    }

    /**
     * The user of {@code token}, unless its new files may belong to someone else. The principal the system returns
     * for the account carries its SID, and two principals are compared by it. The lookup needs the domain: a bare
     * name could name an account of the machine and one of its domain.
     */
    static UserPrincipal ownerOfNewFiles(Token token, FileSystem system) throws IOException {
        if (token.name() == null || token.domain() == null) {
            throw new IOException("the account of the process token is unknown");
        }
        if (token.groupSids().contains(ADMINISTRATORS_SID) && mayBeElevated(token.groupSids())) {
            throw new IOException("the default owner of an elevated process token is unknown");
        }
        return system.getUserPrincipalLookupService().lookupPrincipalByName(token.domain() + "\\" + token.name());
    }

    /** An administrator's filtered token has a medium integrity label; a missing or unreadable label is a doubt. */
    private static boolean mayBeElevated(Set<String> groupSids) {
        List<String> labels = groupSids.stream().filter(sid -> sid.startsWith(INTEGRITY_SID_PREFIX)).toList();
        if (labels.size() != 1) {
            return true;
        }
        try {
            return Integer.parseInt(labels.getFirst().substring(INTEGRITY_SID_PREFIX.length())) >= HIGH_INTEGRITY;
        } catch (NumberFormatException ignored) {
            return true;
        }
    }

    /** Package-private for its test: the one step an elevated process, which is always refused, cannot show. */
    static Token token() throws IOException {
        try {
            NTSystem token = new NTSystem();
            List<String> groups = new ArrayList<>(List.of(token.getGroupIDs()));
            // The system reports the primary group apart from the others.
            groups.add(token.getPrimaryGroupID());
            return new Token(token.getDomain(), token.getName(), new HashSet<>(groups));
        } catch (LinkageError | IllegalArgumentException | NullPointerException unreadable) {
            throw new IOException("the token of the process cannot be read", unreadable);
        }
    }
}
