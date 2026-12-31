#!/usr/bin/env python3
"""Self-test of check-osv-waivers.py: temporary trees, a fixed date, simulated answers. No network: a real call fails."""
from __future__ import annotations

import contextlib
import datetime
import http.client
import importlib.util
import io
import json
import shutil
import sys
import tempfile
import types
import unittest
import urllib.request
import urllib.response
from pathlib import Path
from unittest import mock

_MODULE_PATH = Path(__file__).parent / "check-osv-waivers.py"
_SPEC = importlib.util.spec_from_file_location("check_osv_waivers", _MODULE_PATH)
gate = importlib.util.module_from_spec(_SPEC)
sys.modules[_SPEC.name] = gate  # a dataclass looks its own module up there
_SPEC.loader.exec_module(gate)
import osv_client  # noqa: E402 - the gate added the script's directory to the path

TODAY = datetime.date(2026, 6, 1)
ADVISORY = "GHSA-aaaa-bbbb-cccc"
PACKAGE = ("Maven", "org.example:tool", "1.2.3")


def waiver(advisory: str | None = ADVISORY, until: str | None = "2026-09-30", reason: str | None = "not reachable",
           keys: tuple[str, ...] = ("ignoreUntil",)) -> str:
    lines = ["[[IgnoredVulns]]"]
    lines += [f'id = "{advisory}"'] if advisory is not None else []
    lines += [f"{key} = {until}" for key in keys] if until is not None else []
    lines += [f'reason = "{reason}"'] if reason is not None else []
    return "\n".join(lines) + "\n"


def gradle_lock(*coordinates: str) -> str:
    return "# generated\n" + "".join(f"{coordinate}=classpath\n" for coordinate in coordinates) + "empty=\n"


def npm_lock(packages: dict[str, dict]) -> str:
    return json.dumps({"name": "root", "lockfileVersion": 3, "packages": {"": {"name": "root"}, **packages}})


def metadata(*components: tuple[str, str, str]) -> str:
    items = "".join(f'<component group="{group}" name="{name}" version="{version}"/>'
                    for group, name, version in components)
    return ('<?xml version="1.0" encoding="UTF-8"?>\n<verification-metadata '
            'xmlns="https://schema.gradle.org/dependency-verification"><configuration/>'
            f"<components>{items}</components></verification-metadata>\n")


LOCKS = {
    "tool-package-lock.json": npm_lock({"node_modules/@scope/tool": {"version": "1.2.3"}}),
    "gradle.lockfile": gradle_lock("org.example:tool:1.2.3"),
    "buildscript-gradle.lockfile": gradle_lock("org.example:tool:1.2.3"),
    "verification-metadata.xml": metadata(("org.example", "tool", "1.2.3")),
}


class FakeOsv:
    """Answers like the OSV batch API; records the packages asked."""

    def __init__(self, advisories: dict[tuple[str, str, str], list[str]] | None = None,
                 error: Exception | None = None):
        self.advisories = advisories or {}
        self.error = error
        self.calls = 0
        self.asked: list[tuple[str, str, str]] = []

    def __call__(self, url: str, payload: dict | None = None) -> object:
        self.calls += 1
        if self.error:
            raise self.error
        keys = [(query["package"]["ecosystem"], query["package"]["name"], query["version"])
                for query in payload["queries"]]
        self.asked += keys
        return {"results": [{"vulns": [{"id": identifier} for identifier in self.advisories[key]]}
                            if key in self.advisories else {} for key in keys]}


class CutAnswer:
    """An opener whose answers all stop before their end; counts the calls."""

    def __init__(self):
        self.calls = 0

    def __call__(self, request, timeout):
        self.calls += 1
        answer = mock.MagicMock()
        answer.__enter__.return_value.read.side_effect = http.client.IncompleteRead(b"{")
        return answer


class WaiverGateCase(unittest.TestCase):

    def setUp(self):
        directory = tempfile.TemporaryDirectory()
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.osv = FakeOsv({PACKAGE: [ADVISORY]})
        for patch in (mock.patch.object(gate, "fetch_json", lambda url, payload=None: self.osv(url, payload)),
                      mock.patch.object(gate, "utc_today", lambda: TODAY),
                      mock.patch.object(osv_client, "urlopen", side_effect=AssertionError("network call"))):
            patch.start()
            self.addCleanup(patch.stop)

    def write(self, relative: str, content: str | bytes) -> None:
        path = self.root / relative
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_bytes(content if isinstance(content, bytes) else content.encode("utf-8"))

    def tree(self, toml: str | bytes) -> None:
        """One waiver file next to a lock that holds the package of PACKAGE."""
        self.write("app/osv-scanner.toml", toml)
        self.write("app/gradle.lockfile", gradle_lock("org.example:tool:1.2.3"))

    def run_gate(self, *options: str) -> tuple[int, str, str]:
        """(exit code, standard output, standard error) of the entry point."""
        output, errors = io.StringIO(), io.StringIO()
        with contextlib.redirect_stdout(output), contextlib.redirect_stderr(errors):
            code = gate.main(["--root", str(self.root), *options])
        return code, output.getvalue(), errors.getvalue()


class WaiverShapeTest(WaiverGateCase):

    def assert_accepted(self, toml: str) -> None:
        self.tree(toml)
        code, output, errors = self.run_gate()
        self.assertEqual((0, ""), (code, errors))
        self.assertIn("SUCCESS", output)

    def assert_refused(self, toml: str | bytes, *expected: str) -> None:
        """Refused with one failure that names the file and each expected text; the well-formed twin is accepted."""
        self.assert_accepted(waiver())
        self.tree(toml)
        code, output, errors = self.run_gate()
        self.assertEqual(1, code, output)
        self.assertNotIn("SUCCESS", output)
        self.assertEqual(1, errors.count("FAILED"), errors)
        for text in ("app/osv-scanner.toml", *expected):
            self.assertIn(text, errors)

    def test_an_entry_without_an_expiry_date_is_refused(self):
        self.assert_refused(waiver(until=None), "entry 1", ADVISORY, "ignoreUntil", "effectiveUntil")

    def test_the_expiry_is_read_under_either_of_its_two_keys(self):
        for key in ("ignoreUntil", "effectiveUntil"):
            with self.subTest(key=key):
                self.assert_accepted(waiver(keys=(key,)))
                self.assertIn("2026-09-30", self.run_gate()[1])

    def test_an_expiry_written_under_both_keys_is_refused_even_when_they_agree(self):
        self.assert_refused(waiver(keys=("ignoreUntil", "effectiveUntil")), "entry 1", ADVISORY, "both")

    def test_an_expiry_that_is_not_a_plain_date_is_refused(self):
        for key in ("ignoreUntil", "effectiveUntil"):
            for until in ('"2026-12-31"', "2026-12-31T00:00:00Z", "20261231"):
                with self.subTest(key=key, until=until):
                    self.assert_refused(waiver(until=until, keys=(key,)), "entry 1", ADVISORY, key)

    def test_an_entry_without_a_reason_is_refused(self):
        for reason in (None, "", "  "):
            with self.subTest(reason=reason):
                self.assert_refused(waiver(reason=reason), "entry 1", ADVISORY, "reason")

    def test_an_entry_without_an_advisory_is_refused(self):
        for advisory in (None, "", "  "):
            with self.subTest(advisory=advisory):
                self.assert_refused(waiver(advisory=advisory), "entry 1", "'id'")

    def test_a_repeated_advisory_is_refused_and_two_different_ones_are_accepted(self):
        self.assert_accepted(waiver() + waiver("GHSA-dddd-eeee-ffff"))
        self.assert_refused(waiver() + waiver(until="2027-01-31"), "entry 2", ADVISORY, "repeats")

    def test_the_same_advisory_in_two_directories_is_not_a_repetition(self):
        self.write("other/osv-scanner.toml", waiver())
        self.write("other/gradle.lockfile", gradle_lock("org.example:tool:1.2.3"))
        self.assert_accepted(waiver())

    def test_a_waiver_of_a_whole_package_is_refused(self):
        override = '[[PackageOverrides]]\nname = "org.example:tool"\nignore = true\nreason = "x"\n'
        self.assert_refused(waiver() + override, "'PackageOverrides'")

    def test_any_other_key_is_refused(self):
        self.assert_refused('LoadPath = "elsewhere.toml"\n' + waiver(), "'LoadPath'")
        self.assert_refused(waiver() + "ignoreuntil = 2030-01-01\n", "entry 1", "'ignoreuntil'")

    def test_the_name_of_the_table_is_compared_with_its_case(self):
        self.assert_refused(waiver().replace("IgnoredVulns", "ignoredvulns"), "'ignoredvulns'")

    def test_ignored_vulns_that_is_not_a_list_of_entries_is_refused(self):
        self.assert_refused(waiver().replace("[[IgnoredVulns]]", "[IgnoredVulns]"), "IgnoredVulns")
        self.assert_refused(f'IgnoredVulns = ["{ADVISORY}"]\n', "entry 1")

    def test_every_malformed_entry_is_named_not_only_the_first(self):
        self.tree(waiver(reason=None) + waiver("GHSA-dddd-eeee-ffff", until=None))
        code, _, errors = self.run_gate()
        self.assertEqual(1, code)
        self.assertIn("entry 1", errors)
        self.assertIn("entry 2", errors)

    def test_an_unreadable_file_is_refused(self):
        self.assert_refused("[[IgnoredVulns]\nid = 1\n", "unreadable")
        self.assert_refused(b"# \xff\n" + waiver().encode("utf-8"), "unreadable")

    def test_a_directory_without_a_lock_that_the_gate_reads_is_refused(self):
        self.assert_accepted(waiver())
        (self.root / "app/gradle.lockfile").unlink()
        self.write("gradle.lockfile", gradle_lock("org.example:tool:1.2.3"))
        self.write("app/pnpm-lock.yaml", "lockfileVersion: '9.0'\n")
        code, _, errors = self.run_gate()
        self.assertEqual(1, code)
        self.assertIn("app/osv-scanner.toml", errors)
        self.assertIn("no lock", errors)

    def test_a_directory_with_only_a_pom_is_refused_with_the_way_out(self):
        self.write("app/osv-scanner.toml", waiver())
        self.write("app/pom.xml", "<project/>")
        code, _, errors = self.run_gate()
        self.assertEqual(1, code)
        for text in ("app/osv-scanner.toml", "no lock", "lock_reader", "test"):
            self.assertIn(text, errors)

    def test_each_of_the_four_forms_of_lock_is_enough(self):
        for name, content in LOCKS.items():
            with self.subTest(lock=name), tempfile.TemporaryDirectory() as directory:
                self.root = Path(directory)
                self.write("app/osv-scanner.toml", waiver())
                self.write(f"app/{name}", content)
                self.assertEqual(0, self.run_gate()[0])

    def test_a_lock_that_cannot_be_read_is_refused_by_name(self):
        broken = {"package-lock.json": ("{", '{"lockfileVersion": 1, "dependencies": {}}',
                                        npm_lock({"node_modules/tool": {}})),
                  "gradle.lockfile": ("org.example:tool\n", b"\xff\n"),
                  "verification-metadata.xml": ("<verification-metadata>", "<other/>",
                                                metadata(("org.example", "tool", "")))}
        for name, contents in broken.items():
            for content in contents:
                with self.subTest(lock=name, content=content), tempfile.TemporaryDirectory() as directory:
                    self.root = Path(directory)
                    self.write("app/osv-scanner.toml", waiver())
                    self.write(f"app/{name}", content)
                    code, _, errors = self.run_gate()
                    self.assertEqual(1, code)
                    self.assertIn(f"app/{name}: unreadable", errors)

    def test_an_expired_waiver_passes_without_the_watch_and_nothing_is_queried(self):
        self.assert_accepted(waiver(until="2020-01-01"))
        self.assertEqual(0, self.osv.calls)

    def test_a_copy_in_a_nested_checkout_is_not_read(self):
        self.assert_accepted(waiver())
        self.write(".claude/worktrees/x/osv-scanner.toml", "not toml")
        self.write("clone/.git/HEAD", "")
        self.write("clone/osv-scanner.toml", "not toml")
        self.assertEqual(0, self.run_gate()[0])

    def test_no_directory_name_hides_a_waiver_file(self):
        for name in ("build", "target", "node_modules", ".gradle", ".idea"):
            with self.subTest(directory=name), tempfile.TemporaryDirectory() as directory:
                self.root = Path(directory)
                self.write(f"app/{name}/osv-scanner.toml", waiver(reason=None))
                self.write(f"app/{name}/gradle.lockfile", gradle_lock("org.example:tool:1.2.3"))
                code, _, errors = self.run_gate()
                self.assertEqual(1, code)
                self.assertIn(f"app/{name}/osv-scanner.toml", errors)

    def repository_waivers(self) -> list[Path]:
        return [path for path in gate.gate_cli.repository_files(gate.DEFAULT_ROOT, gate.SKIPPED_DIRECTORIES)
                if path.name == "osv-scanner.toml"]

    def test_the_repository_is_accepted_and_counted(self):
        self.root = gate.DEFAULT_ROOT
        code, output, errors = self.run_gate()
        self.assertEqual((0, ""), (code, errors))
        self.assertIn(f"files={len(self.repository_waivers())}, waivers=", output)
        self.assertEqual(0, self.osv.calls)

    def test_next_to_the_real_locks_an_entry_is_accepted_with_a_reason_and_refused_without(self):
        (self.root / "minos-intellij").mkdir()
        for name in ("gradle.lockfile", "buildscript-gradle.lockfile"):
            shutil.copyfile(gate.DEFAULT_ROOT / "minos-intellij" / name, self.root / "minos-intellij" / name)
        self.write("minos-intellij/osv-scanner.toml", waiver())
        self.assertEqual(0, self.run_gate()[0])
        self.write("minos-intellij/osv-scanner.toml", waiver(reason=None))
        code, _, errors = self.run_gate()
        self.assertEqual(1, code)
        self.assertIn("reason", errors)


class WaiverWatchTest(WaiverGateCase):

    def days(self, count: int) -> str:
        return (TODAY + datetime.timedelta(days=count)).isoformat()

    def test_an_expiry_in_exactly_21_days_is_an_alert(self):
        for key in ("ignoreUntil", "effectiveUntil"):
            with self.subTest(key=key):
                self.tree(waiver(until=self.days(21), keys=(key,)))
                code, _, errors = self.run_gate("--watch")
                self.assertEqual(1, code)
                for text in ("app/osv-scanner.toml", ADVISORY, "2026-06-22", "re-evaluate"):
                    self.assertIn(text, errors)
                self.assertNotIn("remove", errors)

    def test_an_expiry_in_22_days_is_listed_and_accepted(self):
        self.tree(waiver(until=self.days(22)))
        code, output, errors = self.run_gate("--watch")
        self.assertEqual((0, ""), (code, errors))
        for text in ("app/osv-scanner.toml", ADVISORY, "2026-06-23", "SUCCESS"):
            self.assertIn(text, output)

    def test_an_expiry_in_exactly_180_days_is_listed_and_accepted(self):
        self.tree(waiver(until=self.days(180)))
        code, output, errors = self.run_gate("--watch")
        self.assertEqual((0, ""), (code, errors))
        for text in (ADVISORY, self.days(180), "still needed"):
            self.assertIn(text, output)

    def test_an_expiry_beyond_180_days_is_an_alert(self):
        for key in ("ignoreUntil", "effectiveUntil"):
            for count in (181, 3650):
                with self.subTest(key=key, days=count):
                    self.tree(waiver(until=self.days(count), keys=(key,)))
                    code, _, errors = self.run_gate("--watch")
                    self.assertEqual(1, code)
                    self.assertEqual(1, errors.count("FAILED"), errors)
                    for text in ("app/osv-scanner.toml", ADVISORY, self.days(count), "180 days"):
                        self.assertIn(text, errors)
                    self.assertNotIn("remove", errors)

    def test_an_expiry_beyond_180_days_never_fails_a_pull_request(self):
        self.tree(waiver(until=self.days(3650)))
        code, output, errors = self.run_gate()
        self.assertEqual((0, ""), (code, errors))
        self.assertIn("SUCCESS", output)
        self.assertEqual(0, self.osv.calls)

    def test_an_unreachable_service_still_shows_an_expiry_beyond_180_days(self):
        self.osv.error = gate.ServiceUnavailable("simulated outage")
        for count, shown in ((180, False), (181, True)):
            with self.subTest(days=count):
                self.tree(waiver(until=self.days(count)))
                code, _, errors = self.run_gate("--watch")
                self.assertEqual(2, code)
                self.assertEqual(shown, f"{ADVISORY}: expires on {self.days(count)}" in errors, errors)

    def test_an_expiry_already_passed_is_an_alert(self):
        for count in (0, -1, -400):
            with self.subTest(days=count):
                self.tree(waiver(until=self.days(count)))
                code, _, errors = self.run_gate("--watch")
                self.assertEqual(1, code)
                self.assertIn(self.days(count), errors)

    def test_an_advisory_returned_only_for_a_lock_of_another_directory_is_to_be_removed(self):
        self.write("app/osv-scanner.toml", waiver())
        self.write("app/gradle.lockfile", gradle_lock("org.example:other:9.0"))
        self.write("other/osv-scanner.toml", waiver())
        self.write("other/gradle.lockfile", gradle_lock("org.example:tool:1.2.3"))
        code, _, errors = self.run_gate("--watch")
        self.assertEqual(1, code)
        self.assertEqual(1, errors.count("FAILED"), errors)
        for text in ("app/osv-scanner.toml", ADVISORY, "remove", "gradle.lockfile"):
            self.assertIn(text, errors)

    def test_another_advisory_on_the_same_package_does_not_keep_a_waiver_useful(self):
        self.tree(waiver())
        self.osv.advisories = {PACKAGE: ["GHSA-dddd-eeee-ffff", ADVISORY + "x", ADVISORY.lower()]}
        code, _, errors = self.run_gate("--watch")
        self.assertEqual(1, code)
        self.assertIn("remove", errors)

    def test_a_waiver_written_under_an_alias_is_told_to_use_the_identifier_that_osv_returns(self):
        self.tree(waiver("CVE-2026-0001"))
        code, _, errors = self.run_gate("--watch")
        self.assertEqual(1, code)
        for text in ("CVE-2026-0001", "remove the waiver, or", "exact identifier", "alias"):
            self.assertIn(text, errors)

    def test_both_causes_are_reported_together(self):
        self.tree(waiver(until=self.days(3)))
        self.osv.advisories = {}
        code, _, errors = self.run_gate("--watch")
        self.assertEqual(1, code)
        self.assertIn("re-evaluate", errors)
        self.assertIn("remove", errors)

    def test_an_unreachable_service_still_shows_the_close_expiries_and_says_nothing_of_usefulness(self):
        self.osv.error = gate.ServiceUnavailable("simulated outage")
        for count, shown in ((21, True), (22, False)):
            with self.subTest(days=count):
                self.tree(waiver(until=self.days(count)))
                code, output, errors = self.run_gate("--watch")
                self.assertEqual(2, code)
                self.assertIn("UNAVAILABLE", errors)
                self.assertIn("No verdict", errors)
                self.assertEqual(shown, f"{ADVISORY}: expires on {self.days(count)}" in errors, errors)
                for text in ("FAILED", "SUCCESS", "remove", "still needed"):
                    self.assertNotIn(text, output + errors)

    def test_an_answer_cut_short_is_an_unavailable_service(self):
        self.tree(waiver())
        with (mock.patch.object(gate, "fetch_json", osv_client.fetch_json),
              mock.patch.object(osv_client, "urlopen", CutAnswer()), mock.patch.object(osv_client.time, "sleep")):
            code, _, errors = self.run_gate("--watch")
        self.assertEqual(2, code)
        self.assertIn("UNAVAILABLE", errors)

    def test_a_malformed_waiver_stops_the_watch_before_any_query(self):
        self.tree(waiver(reason=None))
        code, _, errors = self.run_gate("--watch")
        self.assertEqual(1, code)
        self.assertIn("reason", errors)
        self.assertEqual(0, self.osv.calls)

    def test_a_tree_without_waivers_queries_nothing_and_succeeds(self):
        self.write("app/gradle.lockfile", gradle_lock("org.example:tool:1.2.3"))
        self.assertEqual(0, self.run_gate("--watch")[0])
        self.assertEqual(0, self.osv.calls)

    def test_the_advisory_is_found_in_each_of_the_four_forms_of_lock(self):
        for name, content in LOCKS.items():
            package = ("npm", "@scope/tool", "1.2.3") if name.endswith(".json") else PACKAGE
            with self.subTest(lock=name), tempfile.TemporaryDirectory() as directory:
                self.root = Path(directory)
                self.write("app/osv-scanner.toml", waiver())
                self.write(f"app/{name}", content)
                self.osv = FakeOsv({package: [ADVISORY]})
                self.assertEqual(0, self.run_gate("--watch")[0])
                self.osv = FakeOsv({(*package[:2], "1.2.4"): [ADVISORY]})
                self.assertEqual(1, self.run_gate("--watch")[0])

    def test_npm_names_come_from_the_path_or_the_alias_and_local_packages_are_not_sent(self):
        self.write("app/osv-scanner.toml", waiver())
        self.write("app/package-lock.json", npm_lock({
            "node_modules/a/node_modules/@scope/b": {"version": "1.0.0"},
            "node_modules/alias": {"name": "real", "version": "2.0.0"},
            "node_modules/linked": {"resolved": "packages/linked", "link": True},
            "packages/linked": {"version": "3.0.0"}}))
        self.run_gate("--watch")
        self.assertEqual([("npm", "@scope/b", "1.0.0"), ("npm", "real", "2.0.0")], sorted(self.osv.asked))


class OsvClientTest(unittest.TestCase):
    """The reader shared with the watch of the catalogue: every answer it cannot use is an unavailable service."""

    def setUp(self):
        patch = mock.patch.object(osv_client.time, "sleep")
        patch.start()
        self.addCleanup(patch.stop)

    def read(self, body: bytes) -> object:
        with mock.patch.object(osv_client, "urlopen", lambda request, timeout: contextlib.closing(io.BytesIO(body))):
            return osv_client.fetch_json(osv_client.OSV_BATCH)

    def test_an_answer_cut_short_is_asked_three_times_then_unavailable(self):
        opener = CutAnswer()
        with mock.patch.object(osv_client, "urlopen", opener), self.assertRaises(osv_client.ServiceUnavailable):
            osv_client.fetch_json(osv_client.OSV_BATCH)
        self.assertEqual(3, opener.calls)

    def test_a_redirection_is_refused_and_its_target_is_never_asked(self):
        asked: list[str] = []

        def answer(handler, request):
            asked.append(request.full_url)
            headers = http.client.HTTPMessage()
            headers["Location"] = "https://elsewhere.example/"
            response = urllib.response.addinfourl(io.BytesIO(b"{}"), headers, request.full_url, status)
            response.msg = "simulated"
            return response

        for status in (301, 302, 303, 307, 308):
            for payload in (None, {"queries": []}):
                with self.subTest(status=status, payload=payload):
                    asked.clear()
                    with (mock.patch.object(urllib.request.HTTPSHandler, "https_open", answer),
                          self.assertRaises(osv_client.ServiceUnavailable)):
                        osv_client.fetch_json(osv_client.OSV_BATCH, payload)
                    self.assertEqual({osv_client.OSV_BATCH}, set(asked))

    def test_an_answer_is_read_up_to_the_bound_and_refused_above(self):
        with mock.patch.object(osv_client, "MAX_ANSWER_BYTES", 10):
            self.assertEqual("12345678", self.read(b'"12345678"'))
            with self.assertRaisesRegex(osv_client.ServiceUnavailable, "10 bytes"):
                self.read(b'"123456789"')

    def test_an_answer_nested_too_deep_is_unavailable(self):
        self.assertEqual([[]], self.read(b"[[]]"))
        with self.assertRaises(osv_client.ServiceUnavailable):
            self.read(b"[" * 200_000 + b"]" * 200_000)


class UtcTodayTest(unittest.TestCase):

    def test_the_date_is_the_one_of_utc_not_of_the_machine(self):
        class Evening(datetime.datetime):
            @classmethod
            def now(cls, tz=None):
                local = datetime.datetime(2026, 6, 1, 23, 30, tzinfo=datetime.timezone(datetime.timedelta(hours=-5)))
                return local.astimezone(tz) if tz else local.replace(tzinfo=None)

        clock = types.SimpleNamespace(datetime=Evening, timezone=datetime.timezone, date=datetime.date)
        with mock.patch.object(gate, "datetime", clock):
            self.assertEqual(datetime.date(2026, 6, 2), gate.utc_today())


if __name__ == "__main__":
    unittest.main()
