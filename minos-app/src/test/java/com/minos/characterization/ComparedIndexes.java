package com.minos.characterization;

import org.scip_code.scip.Document;
import org.scip_code.scip.Index;
import org.scip_code.scip.Occurrence;
import org.scip_code.scip.SymbolInformation;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Later indexes of the versioned TypeScript fixture, derived from its real artifact. */
final class ComparedIndexes {

    private static final String SIGNED_METHOD = "DefaultGreetingPort#greet().";

    private static final String MOVED_FILE = "packages/api/src/greeting-contract.ts";
    private static final String RENAMED_FILE = "packages/app/test/greeting-service.spec.ts";

    private ComparedIndexes() {
    }

    /** The versioned artifact, with a signature on one method: this version of the indexer gives none. */
    static Index former(Path artifact) throws IOException {
        try (InputStream input = Files.newInputStream(artifact)) {
            return signed(Index.parseFrom(input), "greet(name: string): string");
        }
    }

    /** The same code, one line lower in every file. */
    static Index shifted(Index former) {
        return documents(former, document -> {
            Document.Builder shifted = document.toBuilder();
            for (Occurrence.Builder occurrence : shifted.getOccurrencesBuilderList()) {
                List<Integer> range = new ArrayList<>(occurrence.getRangeList());
                range.set(0, range.getFirst() + 1);
                if (range.size() == 4) range.set(2, range.get(2) + 1);
                occurrence.clearRange().addAllRange(range);
            }
            return shifted.build();
        });
    }

    /** One file moved, one signature changed, one function replaced by another; every line is shifted too. */
    static Index changed(Index former) {
        Index signed = signed(shifted(former), "greet(name: string, polite: boolean): string");
        Index changed = documents(signed, document -> switch (path(document)) {
            case MOVED_FILE -> document.toBuilder().setRelativePath("packages/api/src/contract/greeting.ts").build();
            case RENAMED_FILE -> renamed(document);
            default -> document;
        });
        assertEquals(former.getDocumentsCount() - 2, changed.getDocumentsList().stream()
                .filter(signed.getDocumentsList()::contains).count(), "one file moved and one changed");
        return changed;
    }

    /** The artifact was written on Windows, with its separators. */
    private static String path(Document document) {
        return document.getRelativePath().replace('\\', '/');
    }

    private static Document renamed(Document document) {
        Document.Builder renamed = document.toBuilder();
        for (SymbolInformation.Builder symbol : renamed.getSymbolsBuilderList()) {
            symbol.setSymbol(renamed(symbol.getSymbol())).setDisplayName(renamed(symbol.getDisplayName()));
        }
        for (Occurrence.Builder occurrence : renamed.getOccurrencesBuilderList()) {
            occurrence.setSymbol(renamed(occurrence.getSymbol()));
        }
        return renamed.build();
    }

    private static String renamed(String value) {
        return value.replace("verifiesCrossProjectOverloads", "verifiesEveryOverload");
    }

    private static Index signed(Index index, String signature) {
        Index.Builder signed = index.toBuilder();
        int found = 0;
        for (Document.Builder document : signed.getDocumentsBuilderList()) {
            for (SymbolInformation.Builder symbol : document.getSymbolsBuilderList()) {
                if (!symbol.getSymbol().endsWith(SIGNED_METHOD)) continue;
                symbol.getSignatureDocumentationBuilder().setText(signature);
                found++;
            }
        }
        assertEquals(1, found, SIGNED_METHOD);
        return signed.build();
    }

    private static Index documents(Index index, UnaryOperator<Document> change) {
        Index.Builder changed = index.toBuilder().clearDocuments();
        index.getDocumentsList().forEach(document -> changed.addDocuments(change.apply(document)));
        return changed.build();
    }
}
