package com.minos.output;

import com.minos.application.SnapshotFreshness;
import com.minos.application.SnapshotFreshness.UnknownReason;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SnapshotFreshnessRendererTest {

    private static final String LIMITATIONS =
            "\"limitations\":[\"FRESHNESS_FROM_DISK_READ_ENDED_AT_MOST_5_SECONDS_AGO\"]}";

    @Test
    void anUnchangedTreeIsFresh() {
        assertEquals("{\"state\":\"FRESH\",\"snapshotId\":\"s-1\",\"addedCount\":0,\"modifiedCount\":0,"
                        + "\"removedCount\":0,\"buildDefinitionChanged\":false,\"changedFiles\":[],\"truncated\":false,"
                        + LIMITATIONS,
                SnapshotFreshnessRenderer.render(
                        new SnapshotFreshness.Compared("s-1", 0, 0, 0, false, List.of(), false)));
    }

    /** A file name comes from the analysed repository: it is data of the answer, never part of its structure. */
    @Test
    void aChangedTreeIsStaleAndItsFileNamesAreEscaped() {
        assertEquals("{\"state\":\"STALE\",\"snapshotId\":\"s-1\",\"addedCount\":1,\"modifiedCount\":2,"
                        + "\"removedCount\":3,\"buildDefinitionChanged\":true,"
                        + "\"changedFiles\":[\"a\\\"],\\\"state\\\":\\\"FRESH\"],\"truncated\":true," + LIMITATIONS,
                SnapshotFreshnessRenderer.render(new SnapshotFreshness.Compared(
                        "s-1", 1, 2, 3, true, List.of("a\"],\"state\":\"FRESH"), true)));
    }

    @ParameterizedTest
    @EnumSource(UnknownReason.class)
    void anUnknownStateHasAReasonAndNoCount(UnknownReason reason) {
        assertEquals("{\"state\":\"UNKNOWN\",\"reason\":\"" + reason + "\"," + LIMITATIONS,
                SnapshotFreshnessRenderer.render(new SnapshotFreshness.Unknown(reason)));
    }
}
