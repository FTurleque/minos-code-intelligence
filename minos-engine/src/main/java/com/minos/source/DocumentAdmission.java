package com.minos.source;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Which files a search in the documents of a project may open, judged on the project-relative path alone: no file is
 * read to answer. The list of formats and the list of refused names are closed, and no setting changes them.
 *
 * <p>A name is refused rather than guessed: {@code password-policy.md} is refused although it may be an ordinary page.
 * The caller reports how many files were refused, so that their absence is not taken for an answer. A sensitive value
 * in a file with an ordinary name is not detected here.</p>
 */
public final class DocumentAdmission {

    private static final String ENVIRONMENT_FILE_PREFIX = ".env";
    private static final List<String> REFUSED_FRAGMENTS = List.of(
            "secret", "password", "passwd", "credential", "token",
            "apikey", "api-key", "api_key", "private-key", "private_key");
    /** Refused at the start of a name: further in it, a page often only speaks about them. */
    private static final List<String> REFUSED_PREFIXES = List.of(
            "mot-de-passe", "mots-de-passe", "mot_de_passe", "mots_de_passe", "motdepasse", "motsdepasse");
    private static final Set<String> REFUSED_NAMES = Set.of(
            ".npmrc", ".pypirc", "settings.xml", "settings-security.xml", ".yarnrc.yml", "auth.json",
            "gradle.properties");
    /** Refused only in the directory of the tool that keeps a secret there: alone, these names are ordinary. */
    private static final Set<String> REFUSED_PATHS = Set.of(".docker/config.json", ".claude/settings.local.json");
    private static final String TERRAFORM_VALUES = ".tfvars.json";
    /** Refused as the whole name, extension aside: a page whose name starts with them may be an ordinary one. */
    private static final Set<String> REFUSED_STEMS = Set.of("identifiant", "identifiants", "jeton", "jetons");
    /** For a file that is not a page: refused anywhere in each name, at its start, or anywhere in that of the file. */
    private static final List<String> REFUSED_CONFIGURATION_WORDS = List.of(
            "service-account", "service_account", "serviceaccount", "kubeconfig");
    private static final List<String> REFUSED_CONFIGURATION_PREFIXES = List.of("identifiants", "jeton");
    private static final List<String> REFUSED_CONFIGURATION_FRAGMENTS = List.of(
            "mot-de-passe", "mots-de-passe", "mot_de_passe", "mots_de_passe", "motdepasse", "motsdepasse",
            "identifiants", "jeton");

    private DocumentAdmission() {
    }

    /** Whether the extension of {@code relativePath} belongs to {@code scope}, whatever its case. */
    public static boolean inScope(DocumentScope scope, String relativePath) {
        String name = relativePath.substring(lastSeparator(relativePath) + 1);
        int dot = name.lastIndexOf('.');
        return dot >= 0 && scope.holdsExtension(name.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    /** Whether one component of {@code relativePath}, a directory or the file, bears the name of a secret. */
    public static boolean secretNamed(String relativePath) {
        String[] names = relativePath.toLowerCase(Locale.ROOT).replace('\\', '/').split("/", -1);
        boolean page = inScope(DocumentScope.DOCUMENTATION, relativePath);
        for (int index = 0; index < names.length; index++) {
            String name = names[index];
            if (refusedName(name) || !page && (startsWithAny(name, REFUSED_CONFIGURATION_PREFIXES)
                    || containsAny(name, REFUSED_CONFIGURATION_WORDS))
                    || index > 0 && REFUSED_PATHS.contains(names[index - 1] + '/' + name)) return true;
        }
        return !page && containsAny(names[names.length - 1], REFUSED_CONFIGURATION_FRAGMENTS);
    }

    private static boolean refusedName(String name) {
        int dot = name.indexOf('.');
        return name.startsWith(ENVIRONMENT_FILE_PREFIX) || REFUSED_NAMES.contains(name)
                || name.endsWith(TERRAFORM_VALUES) || containsAny(name, REFUSED_FRAGMENTS)
                || startsWithAny(name, REFUSED_PREFIXES)
                || REFUSED_STEMS.contains(dot < 0 ? name : name.substring(0, dot));
    }

    private static boolean startsWithAny(String name, List<String> prefixes) {
        for (String prefix : prefixes) {
            if (name.startsWith(prefix)) return true;
        }
        return false;
    }

    private static boolean containsAny(String name, List<String> fragments) {
        for (String fragment : fragments) {
            if (name.contains(fragment)) return true;
        }
        return false;
    }

    private static int lastSeparator(String path) {
        return Math.max(path.lastIndexOf('/'), path.lastIndexOf('\\'));
    }
}
