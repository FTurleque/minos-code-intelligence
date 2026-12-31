package com.minos.diagnostics;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StorageOpenFailureTest {

    @Test
    void theMessageIsBuiltFromTheCodeAloneAndIsPublic() {
        for (StorageOpenCause code : StorageOpenCause.values()) {
            IOException server = new IOException("refused for alice at db.internal.example");

            StorageOpenFailure failure = new StorageOpenFailure(code, server);

            assertEquals("unable to initialize MINOS PostgreSQL backend (" + code.name() + ")", failure.getMessage());
            assertEquals(failure.getMessage(), PublicErrorMessages.sanitize(failure.getMessage(), "redacted"),
                    "no code may be taken for a secret by the public message policy");
            assertSame(code, failure.openCause());
            assertSame(server, failure.getCause());
        }
    }

    @Test
    void onlyAFailureBuiltOnAnIllegalArgumentIsAnInvalidSetting() {
        StorageOpenCause code = StorageOpenCause.POSTGRES_CREDENTIAL_FILE_UNAVAILABLE;
        IllegalArgumentException setting = new IllegalArgumentException("not a valid path");

        assertTrue(new StorageOpenFailure(code, setting).isInvalidSetting());
        assertFalse(new StorageOpenFailure(code, new IOException("absent")).isInvalidSetting());
        assertFalse(new StorageOpenFailure(code, new IOException("wrapped", setting)).isInvalidSetting());
        assertFalse(new StorageOpenFailure(code, null).isInvalidSetting());
    }

    @Test
    void aFailureWithoutACodeIsRefused() {
        IOException server = new IOException("refused");
        assertThrows(NullPointerException.class, () -> new StorageOpenFailure(null, server));
    }
}
