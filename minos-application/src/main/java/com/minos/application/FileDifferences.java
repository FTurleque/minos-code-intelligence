package com.minos.application;

import java.util.List;
import java.util.Objects;

/** The files that differ between two indexings. Not knowing them is an answer of its own: it has no count. */
public sealed interface FileDifferences {

    /** Why the files cannot be compared. A fingerprint is absent after an import, or when a file changed meanwhile. */
    enum Reason {
        FROM_FINGERPRINT_MISSING,
        TO_FINGERPRINT_MISSING,
        BOTH_FINGERPRINTS_MISSING,
        FINGERPRINT_UNREADABLE
    }

    /** The fingerprints of the two snapshots were compared. */
    record Compared(Paths added, Paths modified, Paths removed) implements FileDifferences {
        public Compared {
            Objects.requireNonNull(added, "added");
            Objects.requireNonNull(modified, "modified");
            Objects.requireNonNull(removed, "removed");
        }

        boolean truncated() {
            return added.truncated() || modified.truncated() || removed.truncated();
        }
    }

    /** Nothing was compared. */
    record Unavailable(Reason reason) implements FileDifferences {
        public Unavailable {
            Objects.requireNonNull(reason, "reason");
        }
    }

    /** How many files, and the first paths relative to the root, in path order. */
    record Paths(int count, List<String> items) {
        public Paths {
            items = List.copyOf(items);
            if (count < items.size()) throw new IllegalArgumentException("count must not be lower than the items");
        }

        static Paths of(List<String> all, int limit) {
            return new Paths(all.size(), all.subList(0, Math.min(limit, all.size())));
        }

        boolean truncated() {
            return items.size() < count;
        }
    }
}
