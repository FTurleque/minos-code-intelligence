package com.minos.domain.git;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/** The surfaces that classify an argument error keep the type and the text they had before this one was told apart. */
class NotAGitRepositoryExceptionTest {

    @Test
    void itIsAnArgumentErrorThatNamesTheProjectDirectory() {
        NotAGitRepositoryException refused = new NotAGitRepositoryException("shop");

        assertEquals("projectRoot is not inside a Git repository: shop", refused.getMessage());
        assertInstanceOf(IllegalArgumentException.class, refused);
    }
}
