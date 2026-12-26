package com.minos.architecture;

import java.io.IOException;

/** Transport-neutral use case: the module graph of a project checked against the rules of the operator. */
@FunctionalInterface
public interface ProjectArchitectureCheckQuery {

    /**
     * @throws ArchitectureRulesException when a rule names a module that the project does not have
     * @throws com.minos.diagnostics.UsageException when no symbol of the active snapshot records a module: such a
     *         snapshot is refused as by the module filter of the symbol search, never judged
     */
    ArchitectureCheckReport checkArchitecture(String projectIdentifier, ArchitectureRules rules) throws IOException;
}
