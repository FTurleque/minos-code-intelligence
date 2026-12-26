package com.minos.bootstrap.semantic;

import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

/**
 * The lexical score of the hybrid search without identifier segmentation, copied from {@code HybridSearchService} at
 * commit {@code 29975f807}: the reference that a text without any compound identifier must keep, bit for bit. Never
 * align it with the production code: it would then compare the production code with itself.
 */
final class UnsegmentedLexicalScore {

    private UnsegmentedLexicalScore() {
    }

    static double score(String query, String content) {
        String normalizedQuery = normalize(query);
        Set<String> terms = terms(normalizedQuery);
        String normalizedContent = normalize(content);
        if (terms.isEmpty()) return 0.0;
        int matched = 0;
        for (String term : terms) if (containsTerm(normalizedContent, term)) matched++;
        double overlap = matched / (double) terms.size();
        double phraseBonus = !normalizedQuery.isBlank() && normalizedContent.contains(normalizedQuery) ? 0.25 : 0.0;
        return Math.clamp(overlap + phraseBonus, 0.0, 1.0);
    }

    private static Set<String> terms(String normalized) {
        Set<String> terms = new HashSet<>();
        if (normalized.isBlank()) return terms;
        for (String term : normalized.split("\\s+")) {
            if (term.length() >= 2) terms.add(term);
        }
        return terms;
    }

    private static String normalize(String value) {
        if (value == null) return "";
        String lower = value.toLowerCase(Locale.ROOT);
        StringBuilder normalized = new StringBuilder(lower.length());
        boolean separating = false;
        int offset = 0;
        while (offset < lower.length()) {
            int codePoint = lower.codePointAt(offset);
            offset += Character.charCount(codePoint);
            if (isTermCodePoint(codePoint)) { normalized.appendCodePoint(codePoint); separating = false; }
            else if (!separating && !normalized.isEmpty()) { normalized.append(' '); separating = true; }
        }
        int length = normalized.length();
        if (length > 0 && normalized.charAt(length - 1) == ' ') normalized.setLength(length - 1);
        return normalized.toString();
    }

    private static boolean isTermCodePoint(int codePoint) {
        if (codePoint == '_' || Character.isLetter(codePoint)) return true;
        int type = Character.getType(codePoint);
        return type == Character.DECIMAL_DIGIT_NUMBER || type == Character.LETTER_NUMBER || type == Character.OTHER_NUMBER;
    }

    private static boolean containsTerm(String normalizedContent, String term) {
        int from = 0;
        while (from <= normalizedContent.length() - term.length()) {
            int index = normalizedContent.indexOf(term, from);
            if (index < 0) return false;
            int end = index + term.length();
            boolean leftBoundary = index == 0 || normalizedContent.charAt(index - 1) == ' ';
            boolean rightBoundary = end == normalizedContent.length() || normalizedContent.charAt(end) == ' ';
            if (leftBoundary && rightBoundary) return true;
            from = index + 1;
        }
        return false;
    }
}
