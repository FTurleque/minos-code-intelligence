package com.minos.output;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

class IdentityMaskTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '\0', value = {
            "fix the lexer Signed-off-by: Ada Test <ada@example.invalid>|fix the lexer [masked]",
            "Co-authored-by: Ada Test <ada@example.invalid>|[masked]",
            "fix REVIEWED-BY : Ada Test Tested-by: Grace Test|fix [masked]",
            "fix Signed off by: Ada Test|fix Signed off [masked]",
            "fix By: Ada Test|fix [masked]",
            "fix Cc: Ada Test|fix [masked]",
            "fix From: Ada Test|fix [masked]",
            "fix Author: Ada Test|fix [masked]",
            "fix Co-author: Ada Test|fix [masked]",
            "fix Committer: Ada Test|fix [masked]",
            "ada@example.invalid asked Author: Ada Test|[masked] asked [masked]"})
    void aSubjectIsCutAtItsFirstIdentityLine(String subject, String expected) {
        assertEquals(expected, IdentityMask.subject(subject));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '\0', value = {
            "thank ada@example.invalid.|thank [masked]",
            "thank Ada <ada@example.invalid>|thank Ada <[masked]>",
            "ada+git@localhost, grace@163.com|[masked], [masked]",
            "from 'ada@192.168.10.20'|from [masked]",
            "merge ada@example.invalid/fix|merge [masked]",
            "merge https://ada:token@example.invalid/a|merge https://ada:[masked]",
            "ada@example.invalid@1.2.3|[masked]"})
    void anAddressIsMasked(String subject, String expected) {
        assertEquals(expected, IdentityMask.subject(subject));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '\0', value = {
            "thank <ada>@example.invalid.|thank [masked].",
            "thank (ada)@example.invalid|thank [masked]",
            "cc {ada,grace}@example.invalid|cc [masked]",
            "cc {ada, grace}@example.invalid now|cc [masked] now",
            "see [ada]@example.invalid|see [masked]",
            "ping ada,@example.invalid|ping [masked]",
            "from ada@[192.168.10.20] today|from [masked] today",
            "from Ada <ada@[IPv6:2001:db8::1]>|from Ada <[masked]>",
            "from ada@10.1.2-mail.example.invalid|from [masked]",
            "thank \"ada lovelace\"@example.invalid|thank [masked]",
            "thank 'ada lovelace'@example.invalid|thank [masked]",
            "thank (ada).@example.invalid|thank [masked]",
            "thank ada)@example.invalid|thank [masked]",
            "from ada@[x@y] ok|from [masked] ok",
            "from ada@[10.0.0.1]grace@[10.0.0.2]|from [masked][masked]",
            "ping ada@. now|ping [masked] now"})
    void anAddressAroundPunctuationOrWithAnUnusualDomainIsMasked(String subject, String expected) {
        assertEquals(expected, IdentityMask.subject(subject));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "feat(author): stand by the standby: sort by name",
            "bump lodash@4.17.21, @types/node@20 and actions/checkout@v4",
            "bump @scope/kit@1.2.3-rc.1.",
            "reply to @ada @ noon",
            "reply (@ada) and [@grace](@grace)",
            "fix(core):@types/node@20, then a,@scope/kit",
            "fix(core):@annotation.name and keep;@annotation.name",
            "bump kit@1.2.3+build.7 and kit@2.0.0-beta.1",
            "restore the author from the backup",
            "bump (kit)@1.2.3 and see :@[192.168.10.20]",
            "",
            "Ada Test asked for it"})
    void aTextWithoutIdentityFormIsUnchanged(String subject) {
        assertEquals(subject, IdentityMask.subject(subject));
    }

    @Test
    void anAbsentTextStaysAbsent() {
        assertNull(IdentityMask.subject(null));
        assertNull(IdentityMask.addresses(null));
    }

    /** A quadratic reading of these texts takes minutes, and a recursive one overflows the stack. */
    @Test
    @Timeout(20)
    void aHugeHostileSubjectIsReadOnce() {
        for (String part : new String[]{"a", "a-", "@", "a@", "a ", " ", "-by", ".", "1.", ")@", "{a}@a.b", "@["}) {
            assertNotNull(IdentityMask.subject(part.repeat(2_000_000 / part.length())), part);
        }
    }
}
