package com.minos.application;

import com.minos.domain.git.ActivityQuery;

/** Bounds and defaults of a Git activity request, shared by the surfaces that let a caller choose them. */
public final class GitActivityLimits {

    public static final int MAX_DAYS = 3_650;
    public static final int MAX_COMMITS = ActivityQuery.MAX_COMMITS;
    public static final int MAX_FILES = ActivityQuery.MAX_FILES;
    public static final int MAX_ZONE_DEPTH = ActivityQuery.MAX_ZONE_DEPTH;

    public static final int DEFAULT_DAYS = 30;
    public static final int DEFAULT_COMMITS = 500;
    public static final int DEFAULT_FILES = 500;
    public static final int DEFAULT_ZONE_DEPTH = 2;

    private GitActivityLimits() {
    }
}
