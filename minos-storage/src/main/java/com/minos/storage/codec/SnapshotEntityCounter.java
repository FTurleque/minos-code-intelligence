package com.minos.storage.codec;

import java.io.DataInputStream;
import java.io.IOException;

/**
 * Counts the entities of a snapshot body by skipping their fields, in the layout that {@link SnapshotEntityCodec}
 * writes. A field added there is added here: the counts and the end of the body would no longer be found otherwise.
 */
final class SnapshotEntityCounter {

    private static final int INT_BYTES = Integer.BYTES;

    private final DataInputStream input;
    private final int bytesPerLengthUnit;
    private final byte[] skipped = new byte[8_192];

    SnapshotEntityCounter(DataInputStream input, SnapshotStringEncoding encoding) {
        this.input = input;
        this.bytesPerLengthUnit = encoding == SnapshotStringEncoding.UTF16_CHARS ? Character.BYTES : 1;
    }

    SnapshotPayloadInspector.EntityCounts count(int version) throws IOException {
        // Magic, version and project identifier.
        skip(2L * INT_BYTES + 2L * Long.BYTES);
        skipStrings(1);
        int symbols = readCount();
        for (int index = 0; index < symbols; index++) skipSymbol();
        int occurrences = 0;
        int relationships = 0;
        if (version != SnapshotBinaryCodecSupport.FORMAT_VERSION_V1) {
            occurrences = readCount();
            for (int index = 0; index < occurrences; index++) skipOccurrence();
            relationships = readCount();
            for (int index = 0; index < relationships; index++) skipRelationship();
        }
        if (input.read() != -1) throw new IOException("unexpected trailing data in knowledge snapshot");
        return new SnapshotPayloadInspector.EntityCounts(symbols, occurrences, relationships);
    }

    private void skipSymbol() throws IOException {
        // From the identifier to the language.
        skipStrings(12);
        skipLocation();
        // The resolution status and the origin.
        skipStrings(1 + 5);
        // External and generated.
        skip(2);
        skipProviderReferences();
    }

    private void skipOccurrence() throws IOException {
        skipStrings(2);
        switch (input.readUnsignedByte()) {
            case 1 -> skipStrings(1);
            case 2 -> {
                skipStrings(4);
                skipProviderReferences();
            }
            default -> throw new IOException("unsupported symbol reference discriminator");
        }
        skipLocation();
        for (int remaining = readCount(); remaining > 0; remaining--) skipStrings(1);
        skipStrings(1 + 5);
        skipProviderReferences();
    }

    private void skipRelationship() throws IOException {
        // The identifier, the project and the source entity.
        skipStrings(2 + 2);
        skipOptionalEntity();
        // The unresolved target and the kind.
        skipStrings(2);
        skipLocation();
        // The resolution status and the nature.
        skipStrings(2);
        skipOptionalDouble();
        skipStrings(5);
        for (int remaining = readCount(); remaining > 0; remaining--) skipEvidence();
    }

    private void skipEvidence() throws IOException {
        skipStrings(2);
        skipOptionalEntity();
        skipOptionalEntity();
        skipLocation();
        skipOptionalDouble();
    }

    private void skipOptionalEntity() throws IOException {
        if (input.readBoolean()) skipStrings(2);
    }

    private void skipOptionalDouble() throws IOException {
        if (input.readBoolean()) skip(Double.BYTES);
    }

    private void skipProviderReferences() throws IOException {
        for (int remaining = readCount(); remaining > 0; remaining--) skipStrings(2);
    }

    private void skipLocation() throws IOException {
        if (!input.readBoolean()) return;
        skipStrings(1);
        skip(4L * INT_BYTES);
        skipStrings(1);
    }

    private void skipStrings(int number) throws IOException {
        for (int index = 0; index < number; index++) {
            int length = input.readInt();
            // A null string.
            if (length == -1) continue;
            if (length < 0) throw new IOException("invalid string length in knowledge snapshot: " + length);
            skip((long) length * bytesPerLengthUnit);
        }
    }

    private int readCount() throws IOException {
        return SnapshotBinaryPrimitives.readCount(input, Integer.MAX_VALUE, "count in knowledge snapshot");
    }

    /** Reads the bytes instead of skipping them in the stream: they are hashed and bounded on their way. */
    private void skip(long bytes) throws IOException {
        for (long remaining = bytes; remaining > 0L; ) {
            int length = (int) Math.min(remaining, skipped.length);
            input.readFully(skipped, 0, length);
            remaining -= length;
        }
    }
}
