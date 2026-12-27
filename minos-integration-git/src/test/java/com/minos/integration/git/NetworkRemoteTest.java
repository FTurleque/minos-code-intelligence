package com.minos.integration.git;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.Random;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The grammar of the rendered remote addresses: what it recognises, and where each of its parts ends. */
class NetworkRemoteTest {

    private static final String MARKER = "zq7marker";
    /** What a rendered address looks like, written apart from the scanner; every quantifier is possessive. */
    private static final Pattern RENDERED = Pattern.compile("(?:(?i:https?|ssh|git)://[A-Za-z0-9.-]++(?::[0-9]{1,5}+)?+/"
            + "|[A-Za-z0-9._-]{2,}+:)(?:[A-Za-z0-9._~+/-]|%[2-7][0-9A-Fa-f])++");

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            https://example.com/org/repo.git               | https://example.com/org/repo
            http://example.com:8080/org/repo               | http://example.com:8080/org/repo
            git://example.com/repo.git                     | git://example.com/repo
            HTTPS://Example.com/Org/Repo                   | HTTPS://Example.com/Org/Repo
            https://user%40example.com:a$b@example.com/r   | https://example.com/r
            https://example.com/org/repo.git?a=b:c#d/e     | https://example.com/org/repo
            https://example.com/My%20Project/_git/c++      | https://example.com/My%20Project/_git/c++
            ssh://192.0.2.7:65535/~user/repo               | ssh://192.0.2.7:65535/~user/repo
            git@example.com:v3/org/My%20Project/repo       | example.com:v3/org/My%20Project/repo
            work_alias:org/repo.git                        | work_alias:org/repo
            https://example.com/org/repo.git/              | https://example.com/org/repo
            https://example.com/org/repo///                | https://example.com/org/repo
            https://example.com/org/repo/.git              | https://example.com/org/repo
            example.com:org/repo.git//                     | example.com:org/repo
            http://localhost:3000/org/repo.git             | http://localhost:3000/org/repo
            https://127.0.0.1:3000/org/repo                | https://127.0.0.1:3000/org/repo
            ssh://git@10.0.0.127/org/repo.git              | ssh://10.0.0.127/org/repo
            128.0.0.1:org/repo                             | 128.0.0.1:org/repo
            localhost.example.com:org/repo                 | localhost.example.com:org/repo
            mylocalhost:org/repo                           | mylocalhost:org/repo
            127.0.0.1.example.com:org/repo                 | 127.0.0.1.example.com:org/repo
            0xcafe-forge:org/repo                          | 0xcafe-forge:org/repo
            """)
    void aRecognisedAddressIsRendered(String value, String rendered) {
        assertEquals(rendered, NetworkRemote.rendered(value));
        assertTrue(RENDERED.matcher(rendered).matches(), rendered);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {
            " ", "repo", "://", "https://", "https://example.com", "https://example.com/", "https://example.com/.git",
            " https://example.com/org/repo", "https://example.com/org/repo ",
            "https://example.com:/org", "https://example.com:0/org", "https://example.com:65536/org",
            "https://example.com:123456/org", "https://example.com:12a/org", "https://example.com:1:2/org",
            "https://exa_mple.com/org", "https://.example.com/org", "https://example..com/org",
            "https://-example.com/org", "https://example-/org", "https://[2001:db8::1]/org",
            "https://a@b@example.com/org", "https://a b@example.com/org", "https://user:12/a@example.com/org",
            "https://user:12?a@example.com/org", "https://user:12/a?b@example.com/org",
            "https://user:12/a#b@example.com/org",
            "https://example.com/a%", "https://example.com/a%2", "https://example.com/%g0", "https://example.com/%0g",
            "https://example.com/%2F", "https://example.com/%5c", "https://example.com/%3A", "https://example.com/%3f",
            "https://example.com/%23", "https://example.com/%25", "https://example.com/%7F", "https://example.com/%C3%A9",
            "https://example.com/%\uff12\uff10", "https://\u0435xample.com/org", "https://example.com/a?\u0001",
            ":org/repo", "h:org/repo", "@example.com", "example.com:", "example.com:.git", "example.com:/",
            "user:word@example.com:org/repo", "a@b@example.com:org/repo", "a b@example.com:org/repo",
            "dir/example.com:org/repo", "example.com:org\\repo", "[example.com:22]:org/repo",
            "FILE:/srv/repo", "sftp:org/repo", "example.com:org/a://b",
            "git@git:org/repo.git", "smb:org/repo", "nfs:org/repo", "unix:org/repo", "wsl:org/repo", "dav:org/repo",
            "davs:org/repo", "about:org/repo", "vscode:org/repo", "example.com://", "https://example.com///"})
    void anyOtherValueIsWithheld(String value) {
        assertNull(NetworkRemote.rendered(value));
    }

    /** A host that names the machine itself: what follows it is a path of that machine. */
    @ParameterizedTest
    @ValueSource(strings = {
            "localhost", "LocalHost", "forge.localhost", "a.b.LOCALHOST", "127.0.0.1", "127.255.255.254", "0.0.0.0",
            "127.1", "2130706433", "0x7f.1", "0X7F000001", "0x", "0177.0.0.1", "127.0.0.01", "010.0.0.1", "1.2.3", "256.0.0.1",
            "1.2.3.4.5", "99999999999999999999", "00", "10.0.0.0x1"})
    void aHostThatNamesTheMachineIsWithheldExceptOverHttp(String host) {
        assertNull(NetworkRemote.rendered("ssh://git@" + host + "/srv/repo.git"));
        assertNull(NetworkRemote.rendered("SSH://" + host + ":2222/srv/repo.git"));
        assertNull(NetworkRemote.rendered("git://" + host + "/srv/repo.git"));
        assertNull(NetworkRemote.rendered(host + ":/srv/repo.git"));
        assertNull(NetworkRemote.rendered("git@" + host + ":srv/repo.git"));
        assertEquals("http://" + host + ":3000/org/repo", NetworkRemote.rendered("http://" + host + ":3000/org/repo.git"));
        assertEquals("https://" + host + "/org/repo", NetworkRemote.rendered("https://" + host + "/org/repo.git"));
    }

    /** Every classic spelling of an address of 127.0.0.0/8: one to four numbers, each decimal, octal or hexadecimal. */
    @Test
    void noSpellingOfALoopbackAddressIsRendered() {
        Random random = new Random(20261229L);
        for (int round = 0; round < 20_000; round++) {
            int parts = 1 + random.nextInt(4);
            long address = 0x7f00_0000L | random.nextInt(0x100_0000);
            StringBuilder host = new StringBuilder();
            for (int part = 0; part < parts; part++) {
                boolean last = part == parts - 1;
                int shift = last ? 0 : 24 - 8 * part;
                long number = last ? address & (0xffff_ffffL >>> 8 * part) : address >>> shift & 0xff;
                host.append(part == 0 ? "" : ".").append(switch (random.nextInt(3)) {
                    case 0 -> Long.toString(number);
                    case 1 -> "0" + Long.toOctalString(number);
                    default -> "0x" + Long.toHexString(number);
                });
            }
            assertNull(NetworkRemote.rendered("ssh://" + host + "/srv/repo"), host.toString());
            assertNull(NetworkRemote.rendered(host + ":/srv/repo"), host.toString());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"https://example.com/", "example.com:"})
    void aValueIsReadUpToTheLimitOfLength(String prefix) {
        String longest = prefix + "a".repeat(2_048 - prefix.length());

        assertEquals(longest, NetworkRemote.rendered(longest));
        assertNull(NetworkRemote.rendered(longest + "a"));
        assertNull(NetworkRemote.rendered(longest + "/"));
    }

    /** What precedes the last at sign is never rendered, whatever separators it holds; the seed is fixed. */
    @Test
    void whatPrecedesAnAtSignIsNeverRendered() {
        Random random = new Random(20261227L);
        int rendered = 0;
        for (int round = 0; round < 50_000; round++) {
            String credentials = noise(random, ":/?#@%\\[] .-_~+=&1aZ\t\u0001\u00e9") + MARKER
                    + noise(random, ":/?#@%\\[] .-_~+=&1aZ\t\u0001\u00e9");
            String value = random.nextBoolean() ? "https://" + credentials + "@example.com/org/repo"
                    : credentials + "@example.com:org/repo";

            String result = NetworkRemote.rendered(value);

            if (result != null) {
                rendered++;
                assertFalse(result.contains(MARKER), value);
            }
        }
        assertTrue(rendered > 0, "the property must also be checked on rendered values");
    }

    /** Whatever the value, a rendered address holds admitted characters only and is itself recognised. */
    @Test
    void aRenderedAddressHoldsAdmittedCharactersOnly() {
        Random random = new Random(20261228L);
        int rendered = 0;
        for (int round = 0; round < 50_000; round++) {
            StringBuilder value = new StringBuilder(random.nextBoolean() ? "ssh://git@example.com:22/org/repo.git"
                    : "git@example.com:org/repo.git");
            for (int change = random.nextInt(4); change > 0; change--) {
                value.insert(random.nextInt(value.length() + 1),
                        noise(random, ":/?#@%\\[] .-_~+=&1aZ20\r\n\t\u0001\u007f\u0085\u00e9\u202e"));
            }

            String result = NetworkRemote.rendered(value.toString());

            if (result != null) {
                rendered++;
                assertTrue(RENDERED.matcher(result).matches(), result);
                assertFalse(result.contains("@"), result);
            }
        }
        assertTrue(rendered > 0, "the property must also be checked on rendered values");
    }

    @Test
    void aHugeHostileValueIsReadOnce() {
        String filler = "a@:/%20?#".repeat(500_000);
        assertTimeoutPreemptively(Duration.ofSeconds(20), () -> {
            assertNull(NetworkRemote.rendered("https://" + filler));
            assertNull(NetworkRemote.rendered("example.com:" + filler));
            assertNull(NetworkRemote.rendered("a.".repeat(2_000_000) + ":org"));
            assertNull(NetworkRemote.rendered("https://example.com/" + "a".repeat(4_000_000) + "\\"));
        });
    }

    private static String noise(Random random, String alphabet) {
        StringBuilder noise = new StringBuilder();
        for (int length = random.nextInt(5); length > 0; length--) {
            noise.append(alphabet.charAt(random.nextInt(alphabet.length())));
        }
        return noise.toString();
    }
}
