package com.minos.domain.git;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The two texts a surface may show as they are: they are fixed, so they carry nothing of the repository. */
class UnsupportedObjectFormatExceptionTest {

    @Test
    void theSha256FormatIsNamed() {
        assertEquals("The Git repository uses the SHA-256 object format; only SHA-1 repositories are read",
                UnsupportedObjectFormatException.sha256().getMessage());
    }

    @Test
    void anUnknownFormatIsSaidToBeUnknown() {
        assertEquals("The Git repository declares an unknown object format; only SHA-1 repositories are read",
                UnsupportedObjectFormatException.unknown().getMessage());
    }
}
