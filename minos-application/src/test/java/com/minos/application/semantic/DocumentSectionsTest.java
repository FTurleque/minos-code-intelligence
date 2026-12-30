package com.minos.application.semantic;

import com.minos.application.semantic.DocumentSections.Section;
import com.minos.context.TokenEstimator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** How one text is cut into the sections a search in the documents returns. */
class DocumentSectionsTest {

    @Test
    void aSectionGoesFromOneHeadingToTheNext() throws Exception {
        List<Section> sections = markdown("avant\n\n# Un\ntexte un\n\n## Deux ##\ntexte deux\nsuite\n\n### Trois\n");

        assertEquals(List.of(
                new Section(1, 1, null, "avant", false),
                new Section(3, 4, "Un", "# Un\ntexte un", false),
                new Section(6, 8, "Deux", "## Deux ##\ntexte deux\nsuite", false),
                new Section(10, 10, "Trois", "### Trois", false)), sections);
    }

    @ParameterizedTest
    @ValueSource(strings = {"\n", "\r\n", "\r"})
    void theLinesAreCountedWhateverTheirEnds(String end) throws Exception {
        assertEquals(List.of(new Section(3, 4, "T", "# T\nx", false)),
                markdown(String.join(end, "", "", "# T", "x", "")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"#titre", "####### sept", "    # code", "texte # milieu", "\\# non"})
    void aLineThatIsNoHeadingOpensNoSection(String line) throws Exception {
        List<Section> sections = markdown("# T\n" + line + "\nfin\n");

        assertEquals(1, sections.size(), sections.toString());
        assertEquals("T", sections.getFirst().heading());
    }

    @Test
    void anEmptyHeadingClosesTheSectionBeforeAndNamesNothing() throws Exception {
        List<Section> sections = markdown("# T\na\n#\nb\n## ##\nc\n# C#\nd\n");

        assertEquals("T", sections.get(0).heading());
        assertNull(sections.get(1).heading());
        assertNull(sections.get(2).heading());
        assertEquals("C#", sections.get(3).heading());
    }

    @ParameterizedTest
    @ValueSource(strings = {"```", "~~~", "````sh", "- ```yaml", "  12. ~~~"})
    void aHashInsideACodeBlockIsNoHeading(String opening) throws Exception {
        String fence = opening.contains("~") ? "~~~" : opening.contains("````") ? "````" : "```";
        List<Section> sections = markdown("# Avant\n" + opening + "\n# commentaire\n" + fence + "\n# Après\n");

        assertEquals(List.of("Avant", "Après"), sections.stream().map(Section::heading).toList());
        assertTrue(sections.getFirst().content().contains("# commentaire"));
    }

    @Test
    void aFenceIndentedByFourSpacesOpensOnlyInAList() throws Exception {
        assertEquals(List.of("Avant", "Titre"), headings("# Avant\n\n    ```\n\n# Titre\n"));
        assertEquals(List.of("Avant", "Titre"), headings("# Avant\n- pas\n\ntexte\n\n\t```\n\n# Titre\n"));
        assertEquals(List.of("Avant", "Après"),
                headings("# Avant\n1. pas\n\n      ```\n# commentaire\n      ```\n\n# Après\n"));
        // Four spaces further than its opening, a fence is a line of the code.
        assertEquals(List.of("Avant", "Après"), headings("# Avant\n```\n    ```\n# commentaire\n```\n# Après\n"));
    }

    @Test
    void aFenceInAQuotationEndsWithIt() throws Exception {
        assertEquals(List.of("Avant", "Après"),
                headings("# Avant\n> ```\n> # commentaire\n> ```\n# Après\n"));
        assertEquals(List.of("Avant", "Après"), headings("# Avant\n> ```\n> code\n\n# Après\n"));
        assertEquals(List.of("Avant", "Après"), headings("# Avant\n> > ~~~\n> citation\n# Après\n"));
        // Outside a quotation, the sign is a character of the code.
        assertEquals(List.of("Avant", "Après"), headings("# Avant\n```\n> ```\n# commentaire\n```\n# Après\n"));
    }

    @Test
    void theHeaderOfThePageHoldsNoHeading() throws Exception {
        List<Section> sections = markdown("---\n# commentaire\ntitle: Guide\n---\n# Titre\ntexte\n");
        assertEquals(2, sections.size(), sections.toString());
        assertNull(sections.getFirst().heading());
        assertTrue(sections.getFirst().content().contains("title: Guide"), "its words are still found");
        assertEquals("Titre", sections.getLast().heading());
        assertEquals("Titre", headings("---\r\n# commentaire\r\n...\r\n# Titre\r\n").getLast());

        // A line between two parts of a page is no header, nor is one that is never closed.
        assertEquals(List.of("A", "B"), headings("# A\n---\n# B\n---\n"));
        assertEquals("Titre", headings("---\n# Titre\ntexte\n").getLast());
    }

    @Test
    void aCommentHoldsNoHeading() throws Exception {
        assertEquals(List.of("Avant", "Après"), headings("# Avant\n<!--\n# caché\n```\n-->\n# Après\n"));
        assertEquals(List.of("Avant", "Après"), headings("# Avant\n<!-- une ligne -->\n# Après\n"));
        assertEquals(List.of("Avant", "Après"), headings("# Avant\n    <!--\n# Après\n"));
        assertEquals(List.of("Avant", "Après"), headings("# Avant\ntexte <!-- suite\n# Après\n"));
        assertEquals(List.of("Avant", "Après"), headings("# Avant\n```\n<!--\n```\n# Après\n"));
    }

    @Test
    void aFenceIsClosedOnlyByOneOfItsKindAndLength() throws Exception {
        List<Section> sections = markdown("````\n```\n# a\n~~~~\n# b\n```` suite\n# c\n`````\n# Fin\n");

        assertEquals(2, sections.size(), sections.toString());
        assertEquals("Fin", sections.get(1).heading());
    }

    @Test
    void inlineCodeOpensNoBlock() throws Exception {
        assertEquals("Titre", markdown("```en ligne``` et suite\n# Titre\n").getLast().heading());
    }

    @Test
    void aCodeBlockThatIsNeverClosedKeepsTheRestOfThePage() throws Exception {
        List<Section> sections = markdown("# T\n```\n# commentaire\nfin\n");

        assertEquals(List.of(new Section(1, 4, "T", "# T\n```\n# commentaire\nfin", false)), sections);
    }

    @Test
    void aTextWithoutAWordHasNoSection() throws Exception {
        assertEquals(List.of(), markdown(""));
        assertEquals(List.of(), markdown("\n  \n\t\n"));
        assertEquals(List.of(), blocks("\r\n\r\n"));
    }

    @Test
    void aConfigurationFileIsCutIntoBlocksOfLinesWithoutHeading() throws Exception {
        String text = java.util.stream.IntStream.rangeClosed(1, 500).mapToObj(line -> "# cle" + line + ": valeur")
                .collect(Collectors.joining("\n"));

        List<Section> sections = blocks(text);

        assertTrue(sections.size() > 1);
        int next = 1;
        for (Section section : sections) {
            assertNull(section.heading());
            assertFalse(section.truncated());
            assertEquals(next, section.startLine());
            assertTrue(TokenEstimator.estimate(section.content()) <= 100, section.toString());
            next = section.endLine() + 1;
        }
        assertEquals(501, next);
        assertEquals(text, sections.stream().map(Section::content).collect(Collectors.joining("\n")));
    }

    @Test
    void aLongSectionGivesSeveralBlocksThatKeepItsHeading() throws Exception {
        List<Section> sections = markdown("# Long\n" + "une ligne de texte\n".repeat(60));

        assertTrue(sections.size() > 1);
        assertTrue(sections.stream().allMatch(section -> "Long".equals(section.heading())));
    }

    @Test
    void aLineLongerThanAnExcerptIsCutBetweenWordsAndNothingIsLost() throws Exception {
        String line = "motaccentué 漢字 😀 ".repeat(200);

        List<Section> sections = blocks("avant\n" + line + "\naprès");

        assertEquals("avant", sections.getFirst().content());
        assertEquals("après", sections.getLast().content());
        List<Section> pieces = sections.subList(1, sections.size() - 1);
        for (Section piece : pieces) {
            assertEquals(2, piece.startLine());
            assertEquals(2, piece.endLine());
            assertTrue(piece.truncated());
            assertTrue(TokenEstimator.estimate(piece.content()) <= 100);
        }
        assertEquals(line, pieces.stream().map(Section::content).collect(Collectors.joining()));
        assertTrue(pieces.stream().limit(pieces.size() - 1L).noneMatch(
                piece -> Character.isLetterOrDigit(piece.content().charAt(piece.content().length() - 1))));
    }

    @Test
    void aLineWithoutSeparatorIsCutBetweenCharacters() throws Exception {
        String line = "😀".repeat(500);

        List<Section> pieces = blocks(line);

        assertEquals(line, pieces.stream().map(Section::content).collect(Collectors.joining()));
        assertTrue(pieces.stream().allMatch(piece -> !Character.isLowSurrogate(piece.content().charAt(0))));
    }

    @Test
    void aHeadingIsBounded() throws Exception {
        String heading = markdown("# " + "x".repeat(350) + "\n").getFirst().heading();

        assertEquals(256, heading.length());
    }

    private static List<String> headings(String text) throws IOException {
        return markdown(text).stream().map(Section::heading).toList();
    }

    private static List<Section> markdown(String text) throws IOException {
        return split(text, true);
    }

    private static List<Section> blocks(String text) throws IOException {
        return split(text, false);
    }

    private static List<Section> split(String text, boolean markdown) throws IOException {
        List<Section> sections = new ArrayList<>();
        DocumentSections.split(text, markdown, 100, sections::add);
        return sections;
    }
}
