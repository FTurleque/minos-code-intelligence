package com.minos.integration.git;

import java.util.Locale;
import java.util.Set;

/**
 * The closed grammar of the remote addresses that the public surfaces render. The value comes from the configuration
 * of an analysed repository, which is untrusted: only what is recognised is rendered, and any other value is withheld
 * as a whole, never repaired.
 *
 * <pre>
 * url    = scheme "://" [ credentials "@" ] host [ ":" port ] "/" path [ "?" query ] [ "#" fragment ]
 * scp    = [ user "@" ] host ":" path
 * scheme = "https" | "http" | "ssh" | "git"
 * host   = labels of ASCII letters, digits and "-", separated by "."; "_" too in the SCP form
 * path   = ASCII letters, digits, "-", ".", "_", "~", "+", "/", and escapes of a space or of one of these but "/"
 * </pre>
 *
 * <p>Credentials, user, query and fragment are read, then dropped, with the slashes that end the path and its
 * {@code .git} suffix. The host of an SCP form has two characters or more (one letter is a Windows drive) and is not
 * in a closed list of names. A value of more than {@value #MAX_LENGTH} characters is withheld. Each value is read by
 * plain scans, without backtracking.</p>
 *
 * <p>Over {@code ssh}, {@code git} and in the SCP form, a host that names this machine is withheld too, since a path of
 * this machine follows it: {@code localhost} and its subdomains, 127.0.0.0/8, 0.0.0.0, and any host made of numbers
 * only that is not a plain IPv4 address. {@code http} and {@code https} keep it: a local forge serves repositories, not
 * paths.</p>
 *
 * <p>Two limits. The name that this machine bears, or that its configuration maps to itself, has no form to recognise.
 * Credentials are dropped where credentials are written: a secret typed as an ordinary segment of a path cannot be
 * told from a name.</p>
 */
final class NetworkRemote {

    private static final String GIT_SUFFIX = ".git";
    private static final String SCHEME_SEPARATOR = "://";
    private static final String HTTPS = "https";
    /** The longest value that is read, in characters. */
    static final int MAX_LENGTH = 2_048;
    private static final Set<String> SCHEMES = Set.of(HTTPS, "http", "ssh", "git");

    private static final Set<String> SCHEMES_OF_A_LOCAL_FORGE = Set.of(HTTPS, "http");
    private static final String LOCALHOST = "localhost";

    /** Closed list of names that, before a colon, are read as a scheme or a transport helper and not as a host. */
    private static final Set<String> NOT_AN_SCP_HOST = Set.of(HTTPS, "http", "ssh", "git", "file", "ftp", "ftps",
            "sftp", "scp", "rsync", "svn", "hg", "bzr", "ext", "fd", "s3", "amazon-s3", "codecommit", "bundle",
            "data", "mailto", "urn", "jdbc", "smb", "nfs", "unix", "wsl", "dav", "davs", "about", "vscode");

    private static final String USER = "-._+";
    private static final String URL_HOST = "-";
    /** The host of an SCP form may be an alias of the SSH configuration. */
    private static final String SCP_HOST = "-_";
    private static final String PATH = "-._~+/";
    /** What a URL may hold in the parts that are dropped; an at sign is not among them. */
    private static final String USER_INFO_PUNCTUATION = "-._~!$&'()*+,;=:%";
    private static final String QUERY_AND_FRAGMENT = USER_INFO_PUNCTUATION + "/?#[]";

    private static final int MAX_PORT = 65_535;
    private static final int MAX_PORT_DIGITS = 5;
    private static final int ESCAPE_LENGTH = 3;

    private NetworkRemote() {
    }

    /** The address to render for {@code value}, or {@code null} when the grammar does not recognise it. */
    static String rendered(String value) {
        if (value == null || value.length() > MAX_LENGTH) {
            return null;
        }
        int scheme = value.indexOf(SCHEME_SEPARATOR);
        return scheme < 0 ? scp(value)
                : url(value.substring(0, scheme), value.substring(scheme + SCHEME_SEPARATOR.length()));
    }

    static String trimGitSuffix(String value) {
        return value != null && value.endsWith(GIT_SUFFIX)
                ? value.substring(0, value.length() - GIT_SUFFIX.length()) : value;
    }

    /** A path as it is rendered: without the slashes that end it nor its suffix, in that order. */
    private static String trimPath(String path) {
        return trimSlashes(trimGitSuffix(trimSlashes(path)));
    }

    private static String trimSlashes(String path) {
        int end = path.length();
        while (end > 0 && path.charAt(end - 1) == '/') {
            end--;
        }
        return path.substring(0, end);
    }

    private static String url(String scheme, String rest) {
        int slash = rest.indexOf('/');
        String protocol = scheme.toLowerCase(Locale.ROOT);
        if (slash < 0 || !SCHEMES.contains(protocol)) {
            return null;
        }
        String authority = rest.substring(0, slash);
        int at = authority.indexOf('@');
        String credentials = authority.substring(0, Math.max(at, 0));
        String hostAndPort = authority.substring(at + 1);
        int end = endOfPath(rest, slash);
        String path = trimPath(rest.substring(slash, end));
        int colon = hostAndPort.indexOf(':');
        String host = colon < 0 ? hostAndPort : hostAndPort.substring(0, colon);
        boolean recognised = consistsOf(credentials, USER_INFO_PUNCTUATION)
                && isHost(host, URL_HOST)
                && (colon < 0 || isPort(hostAndPort.substring(colon + 1)))
                && (SCHEMES_OF_A_LOCAL_FORGE.contains(protocol) || !namesThisMachine(host))
                && isPath(path)
                && consistsOf(rest.substring(end), QUERY_AND_FRAGMENT);
        return recognised ? scheme + SCHEME_SEPARATOR + hostAndPort + path : null;
    }

    private static String scp(String value) {
        int colon = value.indexOf(':');
        if (colon < 0) {
            return null;
        }
        int at = value.lastIndexOf('@', colon);
        String user = value.substring(0, Math.max(at, 0));
        String host = value.substring(at + 1, colon);
        String path = trimPath(value.substring(colon + 1));
        boolean recognised = consistsOf(user, USER)
                && host.length() > 1
                && isHost(host, SCP_HOST)
                && !NOT_AN_SCP_HOST.contains(host.toLowerCase(Locale.ROOT))
                && !namesThisMachine(host)
                && isPath(path);
        return recognised ? host + ":" + path : null;
    }

    private static int endOfPath(String rest, int start) {
        int end = start;
        while (end < rest.length() && rest.charAt(end) != '?' && rest.charAt(end) != '#') {
            end++;
        }
        return end;
    }

    /**
     * Whether the form of a host says that it is this machine. System libraries also read one to four decimal, octal or
     * hexadecimal numbers as an address: such a spelling is not decoded, it is taken as local.
     */
    private static boolean namesThisMachine(String host) {
        String name = host.toLowerCase(Locale.ROOT);
        if (name.equals(LOCALHOST) || name.endsWith("." + LOCALHOST)) {
            return true;
        }
        String[] labels = name.split("\\.", -1);
        boolean plainAddress = labels.length == 4;
        for (String label : labels) {
            if (!isNumber(label)) {
                return false;
            }
            plainAddress &= isPlainByte(label);
        }
        return !plainAddress || "127".equals(labels[0]) || "0.0.0.0".equals(name);
    }

    private static boolean isNumber(String label) {
        boolean prefixed = label.startsWith("0x");
        for (int index = prefixed ? 2 : 0; index < label.length(); index++) {
            char digit = label.charAt(index);
            if (prefixed ? hexadecimal(digit) < 0 : digit < '0' || digit > '9') {
                return false;
            }
        }
        return true;
    }

    /** A decimal number from 0 to 255 without a leading zero. */
    private static boolean isPlainByte(String number) {
        if (number.length() > 3 || number.startsWith("0x") || number.length() > 1 && number.charAt(0) == '0') {
            return false;
        }
        return Integer.parseInt(number) <= 255;
    }

    private static boolean isPort(String value) {
        if (value.isEmpty() || value.length() > MAX_PORT_DIGITS) {
            return false;
        }
        int port = 0;
        for (int index = 0; index < value.length(); index++) {
            char digit = value.charAt(index);
            if (digit < '0' || digit > '9') {
                return false;
            }
            port = port * 10 + digit - '0';
        }
        return port > 0 && port <= MAX_PORT;
    }

    /** Labels that are not empty and neither start nor end with a hyphen. */
    private static boolean isHost(String value, String punctuation) {
        for (String label : value.split("\\.", -1)) {
            if (label.isEmpty() || label.startsWith("-") || label.endsWith("-") || !consistsOf(label, punctuation)) {
                return false;
            }
        }
        return true;
    }

    /** At least one character other than a slash, and an escape only for a character that needs none to be harmless. */
    private static boolean isPath(String value) {
        boolean named = false;
        int index = 0;
        while (index < value.length()) {
            char read = value.charAt(index);
            if (read == '%') {
                if (!isAdmittedEscape(value, index)) {
                    return false;
                }
                index += ESCAPE_LENGTH;
            } else if (isAsciiLetterOrDigit(read) || PATH.indexOf(read) >= 0) {
                index++;
            } else {
                return false;
            }
            named |= read != '/';
        }
        return named;
    }

    private static boolean isAdmittedEscape(String value, int percent) {
        if (percent + ESCAPE_LENGTH > value.length()) {
            return false;
        }
        int high = hexadecimal(value.charAt(percent + 1));
        int low = hexadecimal(value.charAt(percent + 2));
        if (high < 0 || low < 0) {
            return false;
        }
        char escaped = (char) (high * 16 + low);
        return escaped == ' ' || escaped != '/' && (isAsciiLetterOrDigit(escaped) || PATH.indexOf(escaped) >= 0);
    }

    /** The value of an ASCII hexadecimal digit, or -1: {@link Character#digit(char, int)} also reads other scripts. */
    private static int hexadecimal(char digit) {
        return digit < 128 ? Character.digit(digit, 16) : -1;
    }

    private static boolean consistsOf(String value, String punctuation) {
        for (int index = 0; index < value.length(); index++) {
            char read = value.charAt(index);
            if (!isAsciiLetterOrDigit(read) && punctuation.indexOf(read) < 0) {
                return false;
            }
        }
        return true;
    }

    private static boolean isAsciiLetterOrDigit(char value) {
        return value >= 'a' && value <= 'z' || value >= 'A' && value <= 'Z' || value >= '0' && value <= '9';
    }
}
