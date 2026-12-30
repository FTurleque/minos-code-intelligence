package com.minos.application;

import com.minos.architecture.ArchitectureRules;

import java.io.IOException;
import java.util.Objects;

/** Transport-neutral use case: the facts of a project that tell its state, on one page and without a verdict. */
@FunctionalInterface
public interface ProjectHealthQuery {

    /**
     * @throws com.minos.architecture.ArchitectureRulesException when a rule names a module that the project does not
     *                                                           have
     * @throws IOException when the registry or the snapshot cannot be read
     */
    ProjectHealthReport health(String projectIdentifier, HealthRequest request) throws IOException;

    /**
     * What to look at.
     *
     * @param rules     the forbidden dependencies to look for; cycles are looked for whatever they say
     * @param days      history window, from 1 to {@link GitActivityLimits#MAX_DAYS}
     * @param freshness whether to compare the files with the snapshot, which reads the whole tree
     */
    record HealthRequest(ArchitectureRules rules, int days, boolean freshness) {
        public HealthRequest {
            Objects.requireNonNull(rules, "rules");
            if (days < 1 || days > GitActivityLimits.MAX_DAYS) {
                throw new IllegalArgumentException("days must be between 1 and " + GitActivityLimits.MAX_DAYS);
            }
        }
    }
}
