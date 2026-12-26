package com.minos.architecture;

import java.util.List;
import java.util.Objects;

/**
 * One broken rule. {@code modules} holds relative paths: the source then the target of a forbidden dependency, or the
 * sorted modules of a cycle. {@code dependencyCount} counts the aggregated dependencies between these modules, and
 * {@code sampleDependencyIds} names a few of them.
 */
public record ArchitectureViolation(Type type, List<String> modules, int dependencyCount,
                                    List<String> sampleDependencyIds) {

    public enum Type {
        FORBIDDEN_DEPENDENCY,
        MODULE_CYCLE
    }

    public ArchitectureViolation {
        Objects.requireNonNull(type, "type");
        modules = List.copyOf(Objects.requireNonNull(modules, "modules"));
        sampleDependencyIds = List.copyOf(Objects.requireNonNull(sampleDependencyIds, "sampleDependencyIds"));
    }
}
