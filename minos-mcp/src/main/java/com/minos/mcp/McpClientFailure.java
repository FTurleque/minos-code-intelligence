package com.minos.mcp;

import com.minos.domain.git.UnsupportedObjectFormatException;
import com.minos.impact.ChangedFilesUnavailableException;

import java.io.IOException;

/**
 * A failure whose cause is known and safe to tell the MCP client: a fixed message supplied by the backend, never built from client input,
 * a path or a secret. The tool mapping reports it as is, where any other internal failure stays generic. The
 * implementations extend the exception types the backend has always thrown, so its callers are unchanged.
 */
interface McpClientFailure {

    /** The fixed text a client may read. */
    String clientMessage();

    /** The opt-in team mode is not enabled for this installation. */
    final class TeamModeDisabled extends IllegalStateException implements McpClientFailure {
        private static final long serialVersionUID = 1L;

        TeamModeDisabled(String fixedMessage) {
            super(fixedMessage);
        }

        @Override
        public String clientMessage() {
            return getMessage();
        }
    }

    /** A team tool was called without a team token in the environment of the server process. */
    final class TeamTokenRequired extends SecurityException implements McpClientFailure {
        private static final long serialVersionUID = 1L;

        TeamTokenRequired(String fixedMessage) {
            super(fixedMessage);
        }

        @Override
        public String clientMessage() {
            return getMessage();
        }
    }

    /** The files changed since the index cannot be determined; the text names the missing reference, never a path. */
    final class ChangedFilesRequired extends IllegalStateException implements McpClientFailure {
        private static final long serialVersionUID = 1L;

        ChangedFilesRequired(ChangedFilesUnavailableException unavailable) {
            super(unavailable.getMessage() + "; name the changed files in the files argument", unavailable);
        }

        @Override
        public String clientMessage() {
            return getMessage();
        }
    }

    /** A client failure whose cause the operator can still find, under the reference the client receives. */
    interface Traced extends McpClientFailure {

        /** What the operator is told, never the client. */
        Exception failure();
    }

    /**
     * The history of a project was not read. The text covers these causes without telling them apart: the refusal of a
     * repository names accounts of the machine, and the message of a file system failure holds a path. An unsupported
     * object format is neither: {@link GitObjectFormatUnsupported} says it.
     */
    final class GitActivityUnreadable extends IOException implements Traced {
        private static final long serialVersionUID = 1L;
        private final Exception failure;

        GitActivityUnreadable(Exception failure) {
            super("the Git activity of this project cannot be read: its root is absent or unreadable, it is in no Git "
                    + "repository, or MINOS cannot confirm that the repository belongs to the account it runs as", failure);
            this.failure = failure;
        }

        @Override
        public String clientMessage() {
            return getMessage();
        }

        @Override
        public Exception failure() {
            return failure;
        }
    }

    /** The repository of a project is not in the SHA-1 object format: the client gets the whole cause, so no reference. */
    final class GitObjectFormatUnsupported extends IOException implements McpClientFailure {
        private static final long serialVersionUID = 1L;

        GitObjectFormatUnsupported(UnsupportedObjectFormatException refusal) {
            super("the Git activity of this project cannot be read: the object format of its repository is not "
                    + "supported; only SHA-1 repositories are read, not SHA-256 ones", refusal);
        }

        @Override
        public String clientMessage() {
            return getMessage();
        }
    }

    /**
     * The documents of a project were not searched. The text covers the causes without telling them apart, as for the
     * Git activity: the refusal of a repository names accounts of the machine.
     */
    final class DocumentsUnsearchable extends IOException implements Traced {
        private static final long serialVersionUID = 1L;
        private final IOException failure;

        DocumentsUnsearchable(IOException failure) {
            super("the documents of this project cannot be searched: its root or its Git repository cannot be used, an "
                    + "ignore rule cannot be applied, or its documents exceed a budget that .minosignore can lower", failure);
            this.failure = failure;
        }

        @Override
        public String clientMessage() {
            return getMessage();
        }

        @Override
        public Exception failure() {
            return failure;
        }
    }

    /** The project registry cannot be listed at all: there is no entry to report one by one. */
    final class RegistryUnreadable extends IOException implements Traced {
        private static final long serialVersionUID = 1L;
        private final IOException failure;

        RegistryUnreadable(IOException failure) {
            super("the MINOS project registry is unreadable", failure);
            this.failure = failure;
        }

        @Override
        public String clientMessage() {
            return getMessage();
        }

        @Override
        public Exception failure() {
            return failure;
        }
    }
}
