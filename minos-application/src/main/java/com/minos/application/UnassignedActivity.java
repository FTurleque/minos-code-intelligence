package com.minos.application;

/** The activity of the files that no module of the project contains, the files outside the project included. */
public record UnassignedActivity(int commitTouches, int changedFileCount) {

    public UnassignedActivity {
        if (commitTouches < 0 || changedFileCount < 0) {
            throw new IllegalArgumentException("the unassigned activity must not be negative");
        }
    }
}
