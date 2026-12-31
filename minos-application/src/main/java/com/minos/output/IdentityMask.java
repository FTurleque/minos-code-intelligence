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
    /** A version suffix that ends with a label of letters is read as a domain name. */
    private static final Pattern DOMAIN_END = Pattern.compile("\\.\\p{L}{2,63}+$");
    /** A host name with at least two labels. */
    private static final Pattern DOTTED_HOST =
            Pattern.compile("[\\p{L}\\p{N}-]{1,63}+(?:\\.[\\p{L}\\p{N}-]{1,63}+){1,8}+");
    private static final Pattern DOMAIN_LITERAL = Pattern.compile("\\[[^\\[\\]\\s]{1,255}+\\]");
    /** Punctuation that may stand between the local part of an address and its at sign. */
    private static final String BEFORE_AT = ")]}>,.\"'";
    private static final String CLOSING_MARKS = ")]}>\"'";
    private static final String OPENING_MARKS = "([{<\"'";
    private static final String DELIMITERS = "<>()[]{},;:";
    /** How far the local part of an address is looked for before its at sign. */
    private static final int MAX_LOCAL_PART = 256;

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
        return WORD.matcher(punctuatedAddresses(text)).replaceAll(word -> Matcher.quoteReplacement(
                holdsAnAddress(word.group()) ? MASK : word.group()));
    }

    /**
     * Masks what {@link #WORD} would cut apart: an address whose local part is followed or enclosed by punctuation, or
     * whose domain is a literal between brackets. Every look around an at sign has a fixed length.
     */
    private static String punctuatedAddresses(String text) {
        Matcher literal = DOMAIN_LITERAL.matcher(text);
        Matcher host = DOTTED_HOST.matcher(text);
        Matcher version = VERSION.matcher(text);
        StringBuilder masked = new StringBuilder();
        int copied = 0;
        for (int at = text.indexOf('@', 1); at >= 0; at = text.indexOf('@', at + 1)) {
            if (at <= copied || Character.isWhitespace(text.charAt(at - 1))) continue;
            boolean punctuated = BEFORE_AT.indexOf(text.charAt(at - 1)) >= 0;
            int end;
            if (literal.region(at + 1, text.length()).lookingAt()) {
                end = literal.end();
            } else if (punctuated && host.region(at + 1, text.length()).lookingAt()
                    && !isVersion(version, at + 1, host.end())) {
                end = host.end();
            } else {
                continue;
            }
            int start = punctuated ? startOfEnclosedLocalPart(text, at, copied) : startOfWord(text, at, copied);
            if (start == at) continue;
            masked.append(text, copied, start).append(MASK);
            copied = end;
        }
        return copied == 0 ? text : masked.append(text, copied, text.length()).toString();
    }

    private static int startOfWord(String text, int at, int floor) {
        int start = at;
        while (start > floor && at - start < MAX_LOCAL_PART && !Character.isWhitespace(text.charAt(start - 1))
                && DELIMITERS.indexOf(text.charAt(start - 1)) < 0) start--;
        return start;
    }

    /** The start of what precedes the at sign: its run of characters, extended to the bracket or quote its last one closes. */
    private static int startOfEnclosedLocalPart(String text, int at, int floor) {
        int lowest = Math.max(floor, at - MAX_LOCAL_PART);
        int start = at;
        int closing = CLOSING_MARKS.indexOf(text.charAt(at - 1));
        if (closing >= 0) {
            char opening = OPENING_MARKS.charAt(closing);
            int found = at - 2;
            while (found >= lowest && text.charAt(found) != opening) found--;
            if (found >= lowest) start = found;
        }
        while (start > lowest && !Character.isWhitespace(text.charAt(start - 1))) start--;
        return start;
    }

    private static boolean holdsAnAddress(String word) {
        // An at sign that starts the word is a handle or a package scope: the address needs something before it.
        int at = word.indexOf('@', 1);
        if (at < 0) return false;
        int end = word.length();
        while (end > at + 1 && CLOSING_PUNCTUATION.indexOf(word.charAt(end - 1)) >= 0) end--;
        return !isVersion(VERSION.matcher(word), at + 1, end);
    }

    private static boolean isVersion(Matcher version, int from, int to) {
        return version.region(from, to).matches() && !DOMAIN_END.matcher(version.group()).find();
    }
}
