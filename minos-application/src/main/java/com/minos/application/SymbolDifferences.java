package com.minos.application;

import java.util.List;

/** The symbols that differ in one way: how many, and the first ones in the order of their qualified names. */
public record SymbolDifferences(int count, List<SymbolDifference> items) {

    public SymbolDifferences {
        items = List.copyOf(items);
        if (count < items.size()) throw new IllegalArgumentException("count must not be lower than the items");
    }

    boolean truncated() {
        return items.size() < count;
    }
}
