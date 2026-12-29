package com.minos.output;

import com.minos.git.GitIntelligence;

import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Removes from a text written by a contributor what names a person by its form: an identity line such as
 * {@code Co-authored-by: Name <address>}, and an e-mail address. A name in plain prose has no form to recognise and
 * stays. The text comes from an untrusted repository, and nothing here limits its length: every pattern reads it once.
 */
final class IdentityMask {

    private static final String MASK = GitIntelligence.MASKED_AUTHOR_EMAIL;

    /** A whole word followed by a colon: the lookbehind and the possessive runs forbid any second reading. */
    private static final Pattern LABEL = Pattern.compile("(?<![\\p{L}\\p{N}-])([\\p{L}\\p{N}-]++)\\h*+:");
    private static final List<String> IDENTITY_LABELS = List.of("by", "cc", "from", "author", "co-author", "committer");

    private static final Pattern WORD = Pattern.compile("[^\\s<>()\\[\\]{},;:]++");
    /** What follows the at sign of a package reference such as {@code name@1.2.3}: it is not a host name. */
    private static final Pattern VERSION = Pattern.compile(
            "[v^~]?\\d{1,9}(?:\\.\\d{1,9}){0,2}|[v^~]?\\d{1,9}(?:\\.\\d{1,9}){2}[-+][\\w.+-]*+");
    private static final String CLOSING_PUNCTUATION = ".!?'\"`";

    private IdentityMask() {
    }

    /**
     * A commit subject without its identity lines nor its addresses. Git folds the lines of the first paragraph into
     * the subject, so nothing tells where an identity line ends: the subject is cut where the first one starts.
     */
    static String subject(String subject) {
        if (subject == null) return null;
        Matcher labels = LABEL.matcher(subject);
        while (labels.find()) {
            String label = labels.group(1).toLowerCase(Locale.ROOT);
            if (label.endsWith("-by") || IDENTITY_LABELS.contains(label)) {
                return addresses(subject.substring(0, labels.start())) + MASK;
            }
        }
        return addresses(subject);
    }

    /** {@code text} with a mask instead of each word that holds an e-mail address. */
    static String addresses(String text) {
        if (text == null || text.indexOf('@') < 0) return text;
        return WORD.matcher(text).replaceAll(word -> Matcher.quoteReplacement(
                holdsAnAddress(word.group()) ? MASK : word.group()));
    }

    private static boolean holdsAnAddress(String word) {
        // An at sign that starts the word is a handle or a package scope: the address needs something before it.
        int at = word.indexOf('@', 1);
        if (at < 0) return false;
        int end = word.length();
        while (end > at + 1 && CLOSING_PUNCTUATION.indexOf(word.charAt(end - 1)) >= 0) end--;
        return !VERSION.matcher(word).region(at + 1, end).matches();
    }
}
