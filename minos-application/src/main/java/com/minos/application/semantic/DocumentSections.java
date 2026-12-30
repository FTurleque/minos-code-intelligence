package com.minos.application.semantic;

import com.minos.context.TokenEstimator;

import java.io.IOException;

/**
 * Cuts one text file into the sections a search in the documents returns. A Markdown section goes from one {@code #}
 * heading to the next; any other format is cut into blocks of lines. A section larger than an excerpt gives several
 * blocks, and a line larger than an excerpt gives several pieces, so that every word of the file can be found.
 *
 * <p>Lines are read one by one, without a Markdown parser: a heading underlined with {@code =} or {@code -} opens no
 * section, and a {@code #} line is not a heading inside a fenced code block, an HTML comment or the YAML header
 * of the page. A list is known by its marker alone: a code block left open by an item goes on after it.</p>
 */
final class DocumentSections {

    /**
     * One section, or a part of it. Line ends are normalized, and blank lines around the content are left out.
     *
     * @param heading   the text of the nearest Markdown heading, or {@code null}
     * @param truncated whether the content is only a part of its single line
     */
    record Section(int startLine, int endLine, String heading, String content, boolean truncated) {
    }

    /** Receives the sections in the order of the file; it may refuse one, which ends the reading. */
    @FunctionalInterface
    interface Consumer {
        void accept(Section section) throws IOException;
    }

    private static final int UTF8_BYTES_PER_TOKEN = 4;
    private static final int MAX_HEADING_TOKENS = 64;
    private static final int MAX_HEADING_INDENT = 3;
    private static final int MAX_HEADING_LEVEL = 6;
    private static final int MIN_FENCE_LENGTH = 3;
    private static final int MAX_LIST_MARKER_DIGITS = 9;
    /** From this indentation on, a line outside a list is code: it opens nothing. */
    private static final int CODE_INDENT = 4;
    private static final String COMMENT_START = "<!--";
    private static final String COMMENT_END = "-->";

    private final String text;
    private final boolean markdown;
    private final long maxBytes;
    private final Consumer consumer;

    private String heading;
    /** The character of the open code fence, or 0 outside a code block. */
    private char fence;
    private int fenceLength;
    /** Whether an HTML comment is open. */
    private boolean comment;
    /** Of the open code block or comment: the quotations around it, and its indentation. */
    private int blockQuotation;
    private int blockIndent;
    /** The marks of quotation read on the current line. */
    private int quotation;
    /** Whether the lines may still belong to a list. */
    private boolean list;
    private int headerLines;

    private final StringBuilder block = new StringBuilder();
    /** The length of the block up to the end of its last line that is not blank. */
    private int contentLength;
    private long blockBytes;
    private int startLine;
    private int endLine;

    private DocumentSections(String text, boolean markdown, int maxTokens, Consumer consumer) {
        this.text = text;
        this.markdown = markdown;
        this.maxBytes = (long) maxTokens * UTF8_BYTES_PER_TOKEN;
        this.consumer = consumer;
    }

    static void split(String text, boolean markdown, int maxTokens, Consumer consumer) throws IOException {
        new DocumentSections(text, markdown, maxTokens, consumer).split();
    }

    private void split() throws IOException {
        headerLines = markdown ? headerLines() : 0;
        int start = 0;
        for (int line = 1; start < text.length(); line++) {
            int end = lineEnd(start);
            if (markdown) readMarkup(line, start, end);
            append(line, start, end);
            start = nextLine(end);
        }
        flush();
    }

    private void readMarkup(int line, int start, int end) throws IOException {
        if (line <= headerLines) return;
        int at = skipQuotation(start, end, insideBlock() ? blockQuotation : Integer.MAX_VALUE);
        // A quotation takes with it the block opened inside.
        if (insideBlock() && quotation < blockQuotation) leaveBlock();
        if (insideBlock()) {
            if (comment ? text.substring(at, end).contains(COMMENT_END) : closesFence(at, end)) leaveBlock();
            return;
        }
        if (opensBlock(at, end)) return;
        int level = headingLevel(start, end);
        if (level == 0) return;
        flush();
        heading = title(text.substring(skipBlanks(start, end) + level, end));
    }

    private boolean insideBlock() {
        return fence != 0 || comment;
    }

    private void leaveBlock() {
        fence = 0;
        comment = false;
    }

    /** Goes past at most {@code limit} marks of quotation, and keeps their number. */
    private int skipQuotation(int start, int end, int limit) {
        int at = start;
        quotation = 0;
        while (quotation < limit) {
            int mark = skipBlanks(at, end);
            if (mark == end || text.charAt(mark) != '>') break;
            // The space after the mark belongs to it.
            at = mark + 1 < end && text.charAt(mark + 1) == ' ' ? mark + 2 : mark + 1;
            quotation++;
        }
        return at;
    }

    /** A code block or a comment may follow the marker of a list item; further than three spaces, only in a list. */
    private boolean opensBlock(int start, int end) {
        int at = skipBlanks(start, end);
        if (at == end) return false;
        int indent = width(start, at);
        int item = skipListMarker(at, end);
        if (item > at && (indent < CODE_INDENT || list)) list = true;
        else if (indent == 0) list = false;
        if (indent >= CODE_INDENT && !list) return false;
        at = skipBlanks(item, end);
        if (text.startsWith(COMMENT_START, at) && at + COMMENT_START.length() <= end) {
            comment = !text.substring(at + 2, end).contains(COMMENT_END);
        } else if (!opensFence(at, end)) {
            return false;
        }
        blockQuotation = quotation;
        blockIndent = width(start, at);
        return true;
    }

    private boolean opensFence(int at, int end) {
        if (at >= end || text.charAt(at) != '`' && text.charAt(at) != '~') return false;
        char mark = text.charAt(at);
        int length = runLength(at, end, mark);
        // A run of backticks followed by another on the same line is inline code.
        if (length < MIN_FENCE_LENGTH || mark == '`' && indexOf('`', at + length, end) >= 0) return false;
        fence = mark;
        fenceLength = length;
        return true;
    }

    private boolean closesFence(int start, int end) {
        int at = skipBlanks(start, end);
        int length = runLength(at, end, fence);
        return length >= fenceLength && skipBlanks(at + length, end) == end
                && width(start, at) < blockIndent + CODE_INDENT;
    }

    /** The columns between two positions of a line, a tab counting for four. */
    private int width(int start, int end) {
        int width = 0;
        for (int at = start; at < end; at++) width += text.charAt(at) == '\t' ? CODE_INDENT : 1;
        return width;
    }

    /** The lines of the YAML header that opens the page, from {@code ---} to the next {@code ---} or {@code ...}, or 0. */
    private int headerLines() {
        int start = 0;
        for (int line = 1; start < text.length(); line++) {
            int end = lineEnd(start);
            String written = text.substring(start, end).stripTrailing();
            if (line == 1 && !written.equals("---")) return 0;
            if (line > 1 && (written.equals("---") || written.equals("..."))) return line;
            start = nextLine(end);
        }
        return 0;
    }

    private int lineEnd(int start) {
        int end = start;
        while (end < text.length() && text.charAt(end) != '\n' && text.charAt(end) != '\r') end++;
        return end;
    }

    private int nextLine(int end) {
        return end + (text.startsWith("\r\n", end) ? 2 : 1);
    }

    private int skipListMarker(int start, int end) {
        if (start >= end) return start;
        int at = start;
        while (at < end && at - start < MAX_LIST_MARKER_DIGITS && text.charAt(at) >= '0' && text.charAt(at) <= '9') at++;
        boolean marker = at < end && (at == start ? "-*+".indexOf(text.charAt(at)) >= 0
                : text.charAt(at) == '.' || text.charAt(at) == ')');
        return marker && at + 1 < end && isBlank(text.charAt(at + 1)) ? at + 1 : start;
    }

    /** The number of {@code #} that open a heading, or 0. */
    private int headingLevel(int start, int end) {
        int at = start;
        while (at < end && at - start < MAX_HEADING_INDENT && text.charAt(at) == ' ') at++;
        int level = runLength(at, end, '#');
        if (level == 0 || level > MAX_HEADING_LEVEL) return 0;
        return at + level == end || isBlank(text.charAt(at + level)) ? level : 0;
    }

    /** The heading without its closing {@code #} signs, or {@code null} when nothing is left. */
    private static String title(String written) {
        String title = written.strip();
        int end = title.length();
        while (end > 0 && title.charAt(end - 1) == '#') end--;
        if (end == 0) return null;
        if (end < title.length() && isBlank(title.charAt(end - 1))) title = title.substring(0, end).strip();
        return TokenEstimator.truncate(title, MAX_HEADING_TOKENS);
    }

    private void append(int line, int start, int end) throws IOException {
        boolean blank = skipBlanks(start, end) == end;
        if (blank && block.isEmpty()) return;
        long bytes = utf8Length(start, end);
        if (bytes > maxBytes) {
            flush();
            cutLine(line, start, end);
            return;
        }
        if (blockBytes + 1 + bytes > maxBytes) {
            flush();
            if (blank) return;
        }
        if (block.isEmpty()) {
            startLine = line;
        } else {
            block.append('\n');
            blockBytes++;
        }
        block.append(text, start, end);
        blockBytes += bytes;
        if (!blank) {
            contentLength = block.length();
            endLine = line;
        }
    }

    private void flush() throws IOException {
        if (contentLength > 0) {
            consumer.accept(new Section(startLine, endLine, heading, block.substring(0, contentLength), false));
        }
        block.setLength(0);
        contentLength = 0;
        blockBytes = 0L;
    }

    private void cutLine(int line, int start, int end) throws IOException {
        int from = start;
        while (from < end) {
            int to = pieceEnd(from, end);
            if (skipBlanks(from, to) < to) {
                consumer.accept(new Section(line, line, heading, text.substring(from, to), true));
            }
            from = to;
        }
    }

    /** Where a piece that starts at {@code from} ends: after a separator when the second half of the piece has one. */
    private int pieceEnd(int from, int end) {
        long bytes = 0L;
        int to = from;
        while (to < end) {
            int codePoint = text.codePointAt(to);
            bytes += utf8Bytes(codePoint);
            if (bytes > maxBytes) break;
            to += Character.charCount(codePoint);
        }
        if (to >= end) return end;
        for (int cut = to; cut > from + (to - from) / 2; cut--) {
            char last = text.charAt(cut - 1);
            if (!Character.isLetterOrDigit(last) && !Character.isSurrogate(last)) return cut;
        }
        return to;
    }

    private long utf8Length(int start, int end) {
        long bytes = 0L;
        for (int at = start; at < end;) {
            int codePoint = text.codePointAt(at);
            bytes += utf8Bytes(codePoint);
            at += Character.charCount(codePoint);
        }
        return bytes;
    }

    private static int utf8Bytes(int codePoint) {
        if (codePoint <= 0x7F) return 1;
        if (codePoint <= 0x7FF) return 2;
        return codePoint <= 0xFFFF ? 3 : 4;
    }

    private int runLength(int start, int end, char character) {
        int at = start;
        while (at < end && text.charAt(at) == character) at++;
        return at - start;
    }

    private int indexOf(char character, int start, int end) {
        for (int at = start; at < end; at++) {
            if (text.charAt(at) == character) return at;
        }
        return -1;
    }

    private int skipBlanks(int start, int end) {
        int at = start;
        while (at < end && isBlank(text.charAt(at))) at++;
        return at;
    }

    private static boolean isBlank(char character) {
        return character == ' ' || character == '\t';
    }
}
