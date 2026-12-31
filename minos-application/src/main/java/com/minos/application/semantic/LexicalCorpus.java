package com.minos.application.semantic;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToLongFunction;

/**
 * What the lexical signal of the hybrid search reads: for each document, its normalized text and the terms it holds,
 * words of compound identifiers included ({@link LexicalTextReader}). A query is read the same way. Its score is the
 * share of its terms that the document holds, plus a bonus when the text holds the whole normalized query. The text
 * itself is not segmented: the bonus only depends on what is written.
 */
final class LexicalCorpus {

    private static final double PHRASE_BONUS = 0.25;
    /** A term of the vocabulary beyond its characters: its node and its share of the table. */
    private static final long TERM_BYTES = 128L;

    private final String[] texts;
    /** Each distinct term of the corpus, by itself: the term kept carries its identifier. */
    private final Map<Term, Term> vocabulary;
    /** The documents that hold the term {@code n}, from {@code offsets[n]} to {@code offsets[n + 1]}. */
    private final int[] documents;
    private final int[] offsets;

    private LexicalCorpus(String[] texts, Map<Term, Term> vocabulary, int[] documents, int[] offsets) {
        this.texts = texts;
        this.vocabulary = vocabulary;
        this.documents = documents;
        this.offsets = offsets;
    }

    static LexicalCorpus of(List<String> contents) {
        return within(contents, Long.MAX_VALUE).orElseThrow();
    }

    /**
     * The corpus of {@code contents}, or empty as soon as its construction would hold about {@code maximumBytes}:
     * contents made of distinct words cost many times their own size.
     */
    static Optional<LexicalCorpus> within(List<String> contents, long maximumBytes) {
        long textBytes = 0L;
        String[] texts = new String[contents.size()];
        Builder builder = new Builder(contents.size());
        LexicalTextReader reader = new LexicalTextReader(builder);
        for (int document = 0; document < texts.length; document++) {
            texts[document] = reader.read(contents.get(document));
            builder.endDocument();
            textBytes += (long) texts[document].length() * Character.BYTES;
            if (textBytes > maximumBytes - builder.heldBytes()) return Optional.empty();
        }
        return Optional.of(builder.build(texts));
    }

    /** Gives an identifier to each new term, and keeps once per document those it receives. */
    private static final class Builder implements LexicalTextReader.TermConsumer {
        private final Map<Term, Term> vocabulary = new HashMap<>();
        private final Term read = new Term();
        /** For each document, the end of its terms in {@code termIds}. */
        private final int[] ends;
        private int[] termIds = new int[1_024];
        private int size;
        private int document;
        private long vocabularyBytes;

        Builder(int documents) {
            this.ends = new int[documents];
        }

        @Override
        public void accept(char[] characters, int start, int end) {
            read.set(characters, start, end);
            Term known = vocabulary.get(read);
            if (known == null) {
                known = read.copy(vocabulary.size());
                vocabulary.put(known, known);
                vocabularyBytes += TERM_BYTES + (long) (end - start) * Character.BYTES;
            } else if (known.lastDocument == document) {
                return;
            }
            known.lastDocument = document;
            if (size == termIds.length) termIds = Arrays.copyOf(termIds, Math.multiplyExact(size, 2));
            termIds[size++] = known.id;
        }

        void endDocument() {
            ends[document++] = size;
        }

        /** What is held now: a term of a document costs an identifier here, then two more while they are sorted. */
        long heldBytes() {
            return vocabularyBytes + 3L * size * Integer.BYTES;
        }

        /** Turns the terms of each document into the documents of each term, by counting. */
        LexicalCorpus build(String[] texts) {
            int[] offsets = new int[vocabulary.size() + 1];
            for (int index = 0; index < size; index++) offsets[termIds[index] + 1]++;
            for (int term = 0; term < vocabulary.size(); term++) offsets[term + 1] += offsets[term];
            int[] next = offsets.clone();
            int[] documents = new int[size];
            int index = 0;
            for (int holder = 0; holder < ends.length; holder++) {
                for (; index < ends[holder]; index++) documents[next[termIds[index]]++] = holder;
            }
            return new LexicalCorpus(texts, vocabulary, documents, offsets);
        }
    }

    /** A query read as the documents are, to score any number of them. */
    Query query(String query) {
        Set<Term> terms = new HashSet<>();
        String normalized = new LexicalTextReader((characters, start, end) -> {
            Term term = new Term();
            term.set(characters, start, end);
            terms.add(term.copy(0));
        }).read(query);
        int[] matched = new int[texts.length];
        for (Term term : terms) {
            Term known = vocabulary.get(term);
            if (known == null) continue;
            for (int index = offsets[known.id]; index < offsets[known.id + 1]; index++) matched[documents[index]]++;
        }
        return new Query(normalized, terms.size(), matched);
    }

    final class Query {
        private final String normalized;
        private final int termCount;
        /** For each document, how many terms of the query it holds. */
        private final int[] matched;

        private Query(String normalized, int termCount, int[] matched) {
            this.normalized = normalized;
            this.termCount = termCount;
            this.matched = matched;
        }

        double score(int document) {
            if (termCount == 0) return 0.0;
            // Every term present already gives the maximum: the bonus would add nothing.
            if (matched[document] == termCount) return 1.0;
            double bonus = texts[document].contains(normalized) ? PHRASE_BONUS : 0.0;
            return Math.clamp(matched[document] / (double) termCount + bonus, 0.0, 1.0);
        }
    }

    /**
     * Upper bound of the heap retained by this object, {@code textWeight} giving that of a string. A term of the
     * vocabulary counts its characters, its node and its share of the table.
     */
    long weight(ToLongFunction<String> textWeight) {
        long weight = 128L + ((long) documents.length + offsets.length) * Integer.BYTES;
        for (String text : texts) weight += Long.BYTES + textWeight.applyAsLong(text);
        for (Term term : vocabulary.keySet()) weight += TERM_BYTES + (long) term.end * Character.BYTES;
        return weight;
    }

    /**
     * A term as a range of characters, so that a term already known is found without creating a string. Comparable:
     * a map keeps its cost when an analyzed repository chooses terms of equal hashes.
     */
    private static final class Term implements Comparable<Term> {
        private char[] characters;
        private int start;
        private int end;
        private int hash;
        private int id;
        /** The last document read that holds this term, while the corpus is built. */
        private int lastDocument;

        void set(char[] characters, int start, int end) {
            this.characters = characters;
            this.start = start;
            this.end = end;
            int value = 0;
            for (int index = start; index < end; index++) value = 31 * value + characters[index];
            this.hash = value;
        }

        /** This term over its own characters, from 0, with an identifier. */
        Term copy(int id) {
            Term copy = new Term();
            copy.characters = Arrays.copyOfRange(characters, start, end);
            copy.end = end - start;
            copy.hash = hash;
            copy.id = id;
            return copy;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Term term && hash == term.hash
                    && Arrays.equals(characters, start, end, term.characters, term.start, term.end);
        }

        @Override
        public int hashCode() {
            return hash;
        }

        @Override
        public int compareTo(Term other) {
            return Arrays.compare(characters, start, end, other.characters, other.start, other.end);
        }
    }
}
