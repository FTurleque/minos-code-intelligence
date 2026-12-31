package com.minos.cli.command;

import com.minos.architecture.ArchitectureRulesException;
import com.minos.cli.support.CliCommandSupport;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/** The {@code --rules} option, read and refused in one way by the commands that take an architecture rules file. */
final class RulesOption {

    static final String NAME = "--rules";

    private RulesOption() {
    }

    /** The message of {@link InvalidPathException} repeats the value: a path never reaches an error line. */
    static Path path(String value) {
        try {
            if (!value.isBlank()) {
                return Path.of(value);
            }
        } catch (InvalidPathException invalid) {
            // Refused below, without the value.
        }
        throw new IllegalArgumentException("--rules is not a file path");
    }

    static String failureMessage(Exception failure) {
        return failure instanceof ArchitectureRulesException refused
                ? CliCommandSupport.publicDiagnostic(refused.publicMessage())
                : CliCommandSupport.failureMessage(failure);
    }
}
