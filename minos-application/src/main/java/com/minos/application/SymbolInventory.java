package com.minos.application;

import com.minos.domain.Symbol;
import com.minos.domain.SymbolKind;

import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;

/**
 * What a comparison keeps of a snapshot: how many symbols of the project carry each key, how many cannot be compared,
 * and which indexers produced them. It keeps no symbol, so the snapshot can be released.
 */
record SymbolInventory(Map<Key, Integer> symbols, int comparableCount, int uncomparableCount, Set<Indexer> indexers) {

    /**
     * What tells a symbol from another across two indexings. No position and no identifier: the identifier of a
     * symbol can hold its position. The name separates symbols that an indexer gives one qualified name.
     *
     * <p>Its order is the one of the report. It is total, and it also bounds the cost of a hash table of keys, whatever
     * their hash codes.</p>
     */
    record Key(SymbolKind kind, String qualifiedName, String signature, String file, String name)
            implements Comparable<Key> {

        private static final Comparator<String> NULL_FIRST = Comparator.nullsFirst(Comparator.naturalOrder());
        private static final Comparator<Key> ORDER = Comparator.comparing(Key::qualifiedName)
                .thenComparing(Key::kind)
                .thenComparing(Key::signature, NULL_FIRST)
                .thenComparing(Key::file, NULL_FIRST)
                .thenComparing(Key::name);

        @Override
        public int compareTo(Key other) {
            return ORDER.compare(this, other);
        }

        Key withoutFile() {
            return new Key(kind, qualifiedName, signature, null, name);
        }

        Key withoutSignature() {
            return new Key(kind, qualifiedName, null, file, name);
        }
    }

    record Indexer(String id, String version) { }

    /** The symbols of one group of keys: their number, and one of the keys. */
    record Group(int count, Key key) { }

    static SymbolInventory of(Collection<Symbol> symbols) {
        Map<Key, Integer> keys = new HashMap<>();
        Set<Indexer> indexers = new HashSet<>();
        int comparable = 0;
        int uncomparable = 0;
        for (Symbol symbol : symbols) {
            if (symbol.external()) continue;
            indexers.add(new Indexer(symbol.origin().providerId(), symbol.origin().providerVersion()));
            if (symbol.qualifiedName() == null || symbol.qualifiedName().isBlank()) {
                uncomparable++;
                continue;
            }
            comparable++;
            keys.merge(new Key(symbol.kind(), symbol.qualifiedName(), symbol.signature(), symbol.fileId(),
                    symbol.name()), 1, Integer::sum);
        }
        return new SymbolInventory(keys, comparable, uncomparable, indexers);
    }

    /** The symbols of the whole snapshot whose reduced key is among {@code wanted}, by reduced key. */
    Map<Key, Group> groups(UnaryOperator<Key> reduction, Set<Key> wanted) {
        Map<Key, Group> groups = new HashMap<>();
        symbols.forEach((key, count) -> {
            Key reduced = reduction.apply(key);
            if (wanted.contains(reduced)) {
                groups.merge(reduced, new Group(count, key),
                        (known, added) -> new Group(known.count() + added.count(), known.key()));
            }
        });
        return groups;
    }
}
