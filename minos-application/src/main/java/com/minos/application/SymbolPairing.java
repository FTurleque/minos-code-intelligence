package com.minos.application;

import com.minos.application.SymbolInventory.Group;
import com.minos.application.SymbolInventory.Key;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * Pairs the symbols of two inventories, in a fixed order: the same key, then the same key in another file, then the
 * same key with another signature. The last two pair only symbols that are alone, in the whole of both snapshots, to
 * carry what is left of their key; everything else is an addition or a removal. Nothing is guessed: a symbol that
 * changed both its file and its signature is removed, then added.
 */
final class SymbolPairing {

    /** A symbol of the former snapshot and what it became. */
    record Pair(Key before, Key after) { }

    private final SymbolInventory from;
    private final SymbolInventory to;
    private final Map<Key, Integer> added = new HashMap<>();
    private final Map<Key, Integer> removed = new HashMap<>();
    private final List<Pair> moved;
    private final List<Pair> signatureChanged;
    private int ambiguousKeyCount;

    SymbolPairing(SymbolInventory from, SymbolInventory to) {
        this.from = from;
        this.to = to;
        from.symbols().forEach((key, count) -> {
            Integer other = to.symbols().get(key);
            if (other == null) removed.put(key, count);
            else if (!other.equals(count)) ambiguousKeyCount++;
        });
        to.symbols().forEach((key, count) -> {
            if (!from.symbols().containsKey(key)) added.put(key, count);
        });
        this.moved = pair(Key::withoutFile, key -> key.file() != null);
        this.signatureChanged = pair(Key::withoutSignature, key -> true);
    }

    int ambiguousKeyCount() {
        return ambiguousKeyCount;
    }

    SymbolDifferences added(int limit) {
        return oneSided(added, limit);
    }

    SymbolDifferences removed(int limit) {
        return oneSided(removed, limit);
    }

    SymbolDifferences moved(int limit) {
        return paired(moved, limit, before -> new SymbolDifference.Previous.File(before.file()));
    }

    SymbolDifferences signatureChanged(int limit) {
        return paired(signatureChanged, limit, before -> new SymbolDifference.Previous.Signature(before.signature()));
    }

    /**
     * Takes out of the additions and of the removals the symbols that {@code reduction} pairs without ambiguity.
     * {@code pairable} refuses a symbol whose reduced field is needed to pair it: without a file, only a name would
     * tie the two symbols together. A signature is not needed, the file still ties them.
     */
    private List<Pair> pair(UnaryOperator<Key> reduction, Predicate<Key> pairable) {
        Set<Key> wanted = removed.keySet().stream().map(reduction).collect(Collectors.toSet());
        Map<Key, Group> before = from.groups(reduction, wanted);
        Map<Key, Group> after = to.groups(reduction, wanted);
        List<Pair> pairs = new ArrayList<>();
        for (Key reduced : wanted) {
            Group former = before.get(reduced);
            Group current = after.get(reduced);
            if (current == null || former.count() != 1 || current.count() != 1) continue;
            if (!pairable.test(former.key()) || !pairable.test(current.key())) continue;
            // The current symbol may already be paired: it then stays where it is, and the former one stays removed.
            if (added.remove(current.key()) == null) continue;
            removed.remove(former.key());
            pairs.add(new Pair(former.key(), current.key()));
        }
        pairs.sort(Comparator.comparing(Pair::after).thenComparing(Pair::before));
        return pairs;
    }

    private static SymbolDifferences oneSided(Map<Key, Integer> keys, int limit) {
        List<SymbolDifference> items = keys.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .flatMap(entry -> Collections.nCopies(entry.getValue(), entry.getKey()).stream())
                .limit(limit)
                .map(key -> difference(key, null))
                .toList();
        return new SymbolDifferences(total(keys.values()), items);
    }

    private static int total(Collection<Integer> counts) {
        return counts.stream().mapToInt(Integer::intValue).sum();
    }

    private static SymbolDifferences paired(List<Pair> pairs, int limit,
                                            Function<Key, SymbolDifference.Previous> previous) {
        return new SymbolDifferences(pairs.size(), pairs.stream().limit(limit)
                .map(pair -> difference(pair.after(), previous.apply(pair.before()))).toList());
    }

    private static SymbolDifference difference(Key key, SymbolDifference.Previous previous) {
        return new SymbolDifference(key.kind(), key.qualifiedName(), key.signature(), key.file(), previous);
    }
}
