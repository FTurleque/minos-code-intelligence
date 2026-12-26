package com.minos.architecture;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The rules that a module graph is checked against. They come from the operator, never from the analysed repository:
 * a repository that supplied its own rules could allow itself everything.
 */
public record ArchitectureRules(List<ForbiddenDependency> forbidden, boolean acyclic) {

    /** A report has one violation at most for each rule, and one for each cycle: this keeps it bounded. */
    public static final int MAX_FORBIDDEN_DEPENDENCIES = 1_000;

    public ArchitectureRules {
        forbidden = List.copyOf(Objects.requireNonNull(forbidden, "forbidden"));
        if (forbidden.size() > MAX_FORBIDDEN_DEPENDENCIES) {
            throw new ArchitectureRulesException(
                    "at most " + MAX_FORBIDDEN_DEPENDENCIES + " forbidden dependencies can be checked at once");
        }
        Set<ForbiddenDependency> known = new HashSet<>();
        for (ForbiddenDependency rule : forbidden) {
            if (!known.add(rule)) {
                throw new ArchitectureRulesException("a forbidden dependency is repeated", rule.from(), rule.to());
            }
        }
    }

    /** How many rules are checked: each forbidden dependency, and the absence of cycles when it is asked for. */
    public int count() {
        return forbidden.size() + (acyclic ? 1 : 0);
    }

    /** Two different modules, each named by its path relative to the project root, with {@code /}; empty for the root module. */
    public record ForbiddenDependency(String from, String to) {
        public ForbiddenDependency {
            Objects.requireNonNull(from, "from");
            Objects.requireNonNull(to, "to");
            if (from.equals(to)) {
                throw new ArchitectureRulesException("a forbidden dependency must name two different modules", from);
            }
        }
    }
}
