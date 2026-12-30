package com.minos.integration.git;

import com.minos.domain.git.ActivityQuery;
import com.minos.domain.git.CommitActivity;
import com.minos.domain.git.FileActivity;
import com.minos.domain.git.ZoneActivity;
import com.minos.git.GitIntelligence;
import com.minos.integration.git.GitIntelligenceService.ActivityBudget;
import org.eclipse.jgit.lib.PersonIdent;
import org.eclipse.jgit.revwalk.RevCommit;
import org.eclipse.jgit.util.RawParseUtils;

import java.nio.charset.StandardCharsets;
import java.time.DateTimeException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * What one analysis keeps of the commits it reads. The author of the repository chooses the subjects, the names and
 * the paths: each text is bounded when it is kept, and so is the total of each nature. Whatever is cut or left out is
 * told in the limitations of the report, which never quote a text.
 */
final class RetainedActivity {

    static final String PATHS_TRUNCATED = "PATHS_TRUNCATED";
    private static final String COMMIT_TEXT_TRUNCATED = "COMMIT_TEXT_TRUNCATED";
    private static final String COMMIT_IDENTITY_UNREADABLE = "COMMIT_IDENTITY_UNREADABLE";
    private static final String FILE_TRACKING_TRUNCATED = "FILE_TRACKING_TRUNCATED";
    private static final String ZONE_TRACKING_TRUNCATED = "ZONE_TRACKING_TRUNCATED";

    private final ActivityQuery query;
    private final ActivityBudget budget;
    private final Set<String> limitations;
    private final RetainedChars commitTexts;
    private final RetainedChars tracking;
    private final List<CommitActivity> commits = new ArrayList<>();
    private final Map<String, MutableFileActivity> files = new HashMap<>();
    private final Map<String, MutableZoneActivity> zones = new HashMap<>();
    /** One instance per identity, shared by every file its author changed. */
    private final Map<String, String> identities = new HashMap<>();
    private int retainedPathCount;

    RetainedActivity(ActivityQuery query, ActivityBudget budget, Set<String> limitations) {
        this.query = query;
        this.budget = budget;
        this.limitations = limitations;
        this.commitTexts = new RetainedChars(budget.maxRetainedCommitTextChars());
        this.tracking = new RetainedChars(budget.maxRetainedTrackingChars());
    }

    List<CommitActivity> commits() {
        return commits;
    }

    Stream<FileActivity> files() {
        return files.values().stream().map(MutableFileActivity::freeze);
    }

    Stream<ZoneActivity> zones() {
        return zones.values().stream().map(MutableZoneActivity::freeze);
    }

    /**
     * The date of the committer. When it cannot be read, the report says so and the date is the one Git orders the
     * commit by, the origin of time if there is none.
     */
    Instant committedAt(RevCommit commit) {
        PersonIdent committer = parsed(commit::getCommitterIdent);
        if (committer != null) {
            Instant when = committer.getWhenAsInstant();
            // JGit answers the origin of time for a line without a date as for one that writes it.
            if (!when.equals(Instant.EPOCH) || writesTheOriginOfTime(commit.getRawBuffer())) return when;
        }
        limitations.add(COMMIT_IDENTITY_UNREADABLE);
        return Instant.ofEpochSecond(commit.getCommitTime());
    }

    private static boolean writesTheOriginOfTime(byte[] commit) {
        int start = RawParseUtils.committer(commit, 0);
        String line = RawParseUtils.decode(
                StandardCharsets.ISO_8859_1, commit, start, RawParseUtils.nextLF(commit, start));
        return line.substring(line.lastIndexOf('>') + 1).matches(" 0+ [+-]\\d{4}\\s*");
    }

    /** The author, {@code null} once declared when neither a name nor an address can be read. */
    private PersonIdent author(RevCommit commit) {
        PersonIdent author = parsed(commit::getAuthorIdent);
        if (author != null && !(author.getName().isBlank() && author.getEmailAddress().isBlank())) return author;
        limitations.add(COMMIT_IDENTITY_UNREADABLE);
        return null;
    }

    /** What JGit reads of the line of a person, {@code null} when it is malformed. */
    private static PersonIdent parsed(Supplier<PersonIdent> line) {
        try {
            return line.get();
        } catch (DateTimeException ignored) {
            // A date no calendar holds: JGit answers nothing of the line, not even the name.
            return null;
        }
    }

    /** Folds one commit into the tracked files and zones, then keeps what the report renders of it. */
    void record(RevCommit commit, Instant committedAt, List<String> changedPaths) {
        PersonIdent author = author(commit);
        List<String> paths = pathsWithinTheirLimit(changedPaths);
        track(commit.getName(), committedAt, identity(author), paths);
        List<String> renderedPaths = renderedPaths(paths);

        String subject = subject(commit.getShortMessage());
        String name = author == null ? "" : name(author.getName());
        String email = email(author);
        if (!commitTexts.admit((long) subject.length() + name.length() + email.length())) {
            limitations.add(COMMIT_TEXT_TRUNCATED);
            subject = "";
            name = "";
            email = GitIntelligence.MASKED_AUTHOR_EMAIL;
        }
        commits.add(new CommitActivity(commit.getName(), committedAt, name, email, subject, renderedPaths));
    }

    /**
     * Folds one commit's changed paths into the tracked file and zone activity, within budget.
     *
     * <p>An entry that already exists keeps being updated once a limit is reached: the budget bounds what is
     * <em>tracked</em>, not how accurately the tracked files and zones are counted. Refusing an update would
     * understate a file MINOS is already reporting on.</p>
     */
    private void track(String commitId, Instant committedAt, String identity, List<String> paths) {
        for (String path : paths) {
            MutableFileActivity file = files.get(path);
            if (file == null && files.size() < budget.maxTrackedFiles() && tracking.admit(path.length())) {
                file = new MutableFileActivity(path);
                files.put(path, file);
            }
            if (file == null) {
                limitations.add(FILE_TRACKING_TRUNCATED);
            } else {
                file.touch(commitId, committedAt);
                countAuthor(file, identity);
            }
            trackZone(path, committedAt);
        }
    }

    /**
     * An identity is never cut nor replaced by a digest: two authors would become one, or the address would stay
     * recognisable. One that cannot be kept whole is not counted.
     */
    private void countAuthor(MutableFileActivity file, String identity) {
        if (identity == null || identity.isBlank() || file.authors.contains(identity)) return;
        String shared = identities.get(identity);
        if (shared == null && identity.length() <= budget.maxAuthorIdentityChars()
                && tracking.admit(identity.length())) {
            identities.put(identity, identity);
            shared = identity;
        }
        if (shared != null && tracking.admit(0)) {
            file.authors.add(shared);
        } else {
            limitations.add(FILE_TRACKING_TRUNCATED);
        }
    }

    private void trackZone(String path, Instant committedAt) {
        String name = zone(path, query.zoneDepth());
        MutableZoneActivity zone = zones.get(name);
        if (zone == null && zones.size() < budget.maxTrackedZones() && tracking.admit(name.length())) {
            zone = new MutableZoneActivity(name);
            zones.put(name, zone);
        }
        if (zone == null) {
            limitations.add(ZONE_TRACKING_TRUNCATED);
            return;
        }
        zone.touch(committedAt);
        if (zone.paths.contains(path)) return;
        if (tracking.admit(path.length())) {
            zone.paths.add(path);
        } else {
            limitations.add(ZONE_TRACKING_TRUNCATED);
        }
    }

    private List<String> pathsWithinTheirLimit(List<String> paths) {
        List<String> kept = paths.stream().filter(path -> path.length() <= budget.maxPathChars()).toList();
        if (kept.size() < paths.size()) limitations.add(PATHS_TRUNCATED);
        return kept;
    }

    /** The first of {@code paths} this report is still allowed to render. */
    private List<String> renderedPaths(List<String> paths) {
        int count = 0;
        while (count < paths.size() && retainedPathCount < budget.maxRetainedChangedPaths()
                && tracking.admit(paths.get(count).length())) {
            count++;
            retainedPathCount++;
        }
        if (count < paths.size()) limitations.add(PATHS_TRUNCATED);
        return paths.subList(0, count);
    }

    /**
     * A subject longer than its limit, cut at the last space inside the limit or just after it. A word is never
     * rendered in part: half an e-mail address would no longer be recognised by the mask of the surfaces.
     */
    private String subject(String subject) {
        int limit = budget.maxSubjectChars();
        if (subject.length() <= limit) return subject;
        limitations.add(COMMIT_TEXT_TRUNCATED);
        int end = limit;
        while (end > 0 && !isSpace(subject.charAt(end))) end--;
        while (end > 0 && isSpace(subject.charAt(end - 1))) end--;
        return subject.substring(0, end);
    }

    /** The characters {@code \s} stands for in the pattern of the identity mask. */
    private static boolean isSpace(char character) {
        return character == ' ' || character >= '\t' && character <= '\r';
    }

    private String name(String name) {
        int limit = budget.maxAuthorNameChars();
        if (name.length() <= limit) return name;
        limitations.add(COMMIT_TEXT_TRUNCATED);
        boolean insideAPair = Character.isHighSurrogate(name.charAt(limit - 1))
                && Character.isLowSurrogate(name.charAt(limit));
        return name.substring(0, insideAPair ? limit - 1 : limit);
    }

    /** The address the caller asked for; one beyond the limit is masked, since its beginning would be another address. */
    private String email(PersonIdent author) {
        if (author == null || !query.includeAuthorEmails()) return GitIntelligence.MASKED_AUTHOR_EMAIL;
        String email = author.getEmailAddress();
        if (email.length() <= budget.maxAuthorEmailChars()) return email;
        limitations.add(COMMIT_TEXT_TRUNCATED);
        return GitIntelligence.MASKED_AUTHOR_EMAIL;
    }

    private static String identity(PersonIdent author) {
        if (author == null) return null;
        String email = author.getEmailAddress();
        if (email != null && !email.isBlank()) {
            return email.trim().toLowerCase(Locale.ROOT);
        }
        return author.getName();
    }

    private static String zone(String path, int depth) {
        String normalized = path.replace('\\', '/');
        int slash = normalized.lastIndexOf('/');
        if (slash < 0) {
            return "(root)";
        }
        String[] segments = normalized.substring(0, slash).split("/");
        int count = Math.min(depth, segments.length);
        return String.join("/", Arrays.copyOf(segments, count));
    }

    /** The characters kept of one nature; the first text refused closes the total, even to a shorter one. */
    private static final class RetainedChars {
        /** What an entry costs besides its characters: short texts in great number are bounded too. */
        private static final int ENTRY_COST = 64;

        private long remaining;

        private RetainedChars(long total) {
            this.remaining = total;
        }

        private boolean admit(long length) {
            long cost = length + ENTRY_COST;
            if (cost > remaining) {
                remaining = 0;
                return false;
            }
            remaining -= cost;
            return true;
        }
    }

    private static final class MutableFileActivity {
        private final String path;
        private int commitCount;
        private final Set<String> authors = new HashSet<>();
        private Instant lastChangedAt = Instant.EPOCH;
        private String lastCommitId;

        private MutableFileActivity(String path) {
            this.path = path;
        }

        private void touch(String commitId, Instant committedAt) {
            commitCount++;
            if (committedAt.isAfter(lastChangedAt)) {
                lastChangedAt = committedAt;
                lastCommitId = commitId;
            }
        }

        private FileActivity freeze() {
            return new FileActivity(path, commitCount, authors.size(), lastChangedAt, lastCommitId);
        }
    }

    private static final class MutableZoneActivity {
        private final String zone;
        private int commitTouches;
        private final Set<String> paths = new HashSet<>();
        private Instant lastChangedAt = Instant.EPOCH;

        private MutableZoneActivity(String zone) {
            this.zone = zone;
        }

        private void touch(Instant committedAt) {
            commitTouches++;
            if (committedAt.isAfter(lastChangedAt)) {
                lastChangedAt = committedAt;
            }
        }

        private ZoneActivity freeze() {
            return new ZoneActivity(zone, commitTouches, paths.size(), lastChangedAt);
        }
    }
}
