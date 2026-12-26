package com.minos.architecture;

import com.minos.diagnostics.PublicErrorMessages;
import com.minos.diagnostics.UsageException;
import com.minos.output.json.DeterministicJson;

import java.util.Arrays;
import java.util.stream.Collectors;

/**
 * The architecture rules cannot be applied: their file is unreadable or malformed, or they name a module that the
 * project does not have. The message names the defect and never the path of the file.
 */
public final class ArchitectureRulesException extends UsageException {

    private static final long serialVersionUID = 1L;

    private final String defect;

    /** @param defect constant text, without any value read from the rules */
    ArchitectureRulesException(String defect) {
        super(defect);
        this.defect = defect;
    }

    /** @param values what the rules contain at the origin of the defect: quoted after it */
    ArchitectureRulesException(String defect, String... values) {
        super(defect + ": " + Arrays.stream(values).map(DeterministicJson::quote).collect(Collectors.joining(", ")));
        this.defect = defect;
    }

    /** The message for a public output: when a quoted value looks like a path or a secret, the defect alone. */
    public String publicMessage() {
        return PublicErrorMessages.sanitize(getMessage(), defect);
    }
}
