package com.minos.diagnostics;

/**
 * The closed list of causes under which an unusable PostgreSQL storage is reported: the families an operator corrects
 * differently, and one general cause for everything else. The names are published by the CLI.
 */
public enum StorageOpenCause {
    /** No connection to the server could be established, or it was lost while opening. */
    POSTGRES_UNREACHABLE,
    /** The server refused the user or its password. */
    POSTGRES_AUTHENTICATION_REFUSED,
    /** The server does not hold the configured database. */
    POSTGRES_DATABASE_NOT_FOUND,
    /** The user is connected but lacks a privilege that opening requires. */
    POSTGRES_PRIVILEGE_REFUSED,
    /** A password file is configured and gives no password: absent, empty, unreadable or refused. No connection was tried. */
    POSTGRES_CREDENTIAL_FILE_UNAVAILABLE,
    /** Neither a password nor a password file is configured. No connection was tried. */
    POSTGRES_CREDENTIAL_MISSING,
    /** Any other failure. */
    POSTGRES_OPEN_FAILED
}
