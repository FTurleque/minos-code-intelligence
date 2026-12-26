package com.minos.impact;

import java.io.IOException;

/** Transport-neutral use case: the potential impact of a set of changed files. */
@FunctionalInterface
public interface ProjectChangeImpactQuery {

    /**
     * @throws ChangedFilesUnavailableException when the request names no file and the changes cannot be determined
     */
    ChangeImpactReport analyzeChangeImpact(String projectIdentifier, ChangeImpactRequest request) throws IOException;
}
