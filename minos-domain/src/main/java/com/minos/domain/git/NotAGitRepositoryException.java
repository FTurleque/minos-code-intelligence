package com.minos.domain.git;

/**
 * A project directory that no Git repository contains: there is no history to read, and nothing was refused. Its type
 * tells it apart from the other argument errors, so a caller never has to read the text.
 */
public final class NotAGitRepositoryException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    /** @param directoryName last name of the directory, never its path: the message is public */
    public NotAGitRepositoryException(String directoryName) {
        super("projectRoot is not inside a Git repository: " + directoryName);
    }
}
