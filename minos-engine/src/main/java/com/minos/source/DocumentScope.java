package com.minos.source;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** What a search in the documents of a project reads: one closed list of formats per scope, never both at once. */
public enum DocumentScope {
    /** Markdown pages. */
    DOCUMENTATION(Set.of("md", "markdown")),
    /** Configuration files, read as text. */
    CONFIGURATION(Set.of("yaml", "yml", "json", "toml", "xml", "properties"));

    private final Set<String> extensions;

    DocumentScope(Set<String> extensions) {
        this.extensions = extensions;
    }

    /** The name of this scope on every surface. */
    public String wireName() {
        return name().toLowerCase(Locale.ROOT);
    }

    /** The scope a surface names; the comparison is exact, and any other value has no scope. */
    public static Optional<DocumentScope> ofWireName(String name) {
        for (DocumentScope scope : values()) {
            if (scope.wireName().equals(name)) return Optional.of(scope);
        }
        return Optional.empty();
    }

    /** Whether files of this extension, already in lower case and without its dot, belong to this scope. */
    boolean holdsExtension(String extension) {
        return extensions.contains(extension);
    }
}
