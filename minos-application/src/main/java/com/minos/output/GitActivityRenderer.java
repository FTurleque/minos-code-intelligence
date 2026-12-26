package com.minos.output;

import com.minos.domain.git.ActivityReport;
import com.minos.domain.git.CommitActivity;
import com.minos.domain.git.FileActivity;
import com.minos.domain.git.RepositoryView;
import com.minos.domain.git.ZoneActivity;
import com.minos.output.json.DeterministicJson;

import java.util.LinkedHashMap;
import java.util.Map;

import static com.minos.output.json.DeterministicJson.object;

/**
 * JSON of a Git activity report, in two forms: the complete one for a caller on the machine, and one without the
 * identity of the authors nor the path of the work tree for an answer that leaves it.
 */
public final class GitActivityRenderer {

    private GitActivityRenderer() {
    }

    /** Every fact of the report, author name, author address as the query asked for it and work tree included. */
    public static String render(ActivityReport report) {
        return render(report, true);
    }

    /**
     * The report without the keys that name an author or locate the work tree: they are absent, not masked. The commit
     * subjects lose their identity lines and addresses, the branch and the remote their addresses. Paths are rendered
     * as they are: they designate files to the other tools.
     */
    public static String renderWithoutIdentity(ActivityReport report) {
        return render(report, false);
    }

    private static String render(ActivityReport report, boolean identity) {
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("nature", "FACTUAL_ACTIVITY");
        root.put("importanceInference", false);
        root.put("repository", repositoryMap(report.repository(), identity));
        root.put("query", object(
                "since", report.query().since().toString(),
                "maxCommits", report.query().maxCommits(),
                "maxFiles", report.query().maxFiles(),
                "zoneDepth", report.query().zoneDepth()
        ));
        root.put("scannedCommitCount", report.scannedCommitCount());
        root.put("historyTruncated", report.historyTruncated());
        root.put("filesTruncated", report.filesTruncated());
        root.put("recentCommits", report.recentCommits().stream().map(commit -> commitMap(commit, identity)).toList());
        root.put("files", report.files().stream().map(GitActivityRenderer::fileMap).toList());
        root.put("zones", report.zones().stream().map(GitActivityRenderer::zoneMap).toList());
        root.put("limitations", report.limitations());
        return DeterministicJson.render(root);
    }

    private static Map<String, Object> repositoryMap(RepositoryView repository, boolean identity) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("repositoryId", repository.repositoryId());
        if (identity) map.put("workTree", repository.workTree());
        map.put("originRemote", identity ? repository.originRemote() : IdentityMask.addresses(repository.originRemote()));
        map.put("branch", identity ? repository.branch() : IdentityMask.addresses(repository.branch()));
        map.put("headCommit", repository.headCommit());
        map.put("detachedHead", repository.detachedHead());
        map.put("shallow", repository.shallow());
        map.put("clean", repository.clean());
        map.put("limitations", repository.limitations());
        return map;
    }

    private static Map<String, Object> commitMap(CommitActivity commit, boolean identity) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("commitId", commit.commitId());
        map.put("committedAt", commit.committedAt().toString());
        if (identity) {
            map.put("authorName", commit.authorName());
            map.put("authorEmail", commit.authorEmail());
        }
        map.put("message", identity ? commit.message() : IdentityMask.subject(commit.message()));
        map.put("changedPaths", commit.changedPaths());
        return map;
    }

    private static Map<String, Object> fileMap(FileActivity file) {
        return object(
                "path", file.path(),
                "commitCount", file.commitCount(),
                "uniqueAuthorCount", file.uniqueAuthorCount(),
                "lastChangedAt", file.lastChangedAt().toString(),
                "lastCommitId", file.lastCommitId()
        );
    }

    private static Map<String, Object> zoneMap(ZoneActivity zone) {
        return object(
                "zone", zone.zone(),
                "commitTouches", zone.commitTouches(),
                "distinctFileCount", zone.distinctFileCount(),
                "lastChangedAt", zone.lastChangedAt().toString()
        );
    }
}
