#!/usr/bin/env python3
"""Tests of scripts/ci/docker_explorer_checks.py, the judgements of scripts/ci/qualify-docker-explorer.sh.

No Docker here: every refusal of the qualification is proved on a description that is wrong in one place only,
starting from descriptions that pass. A field that is absent is a refusal too: nothing is conforming by default.
"""
from __future__ import annotations

import copy
import http.server
import io
import json
import socket
import sys
import tempfile
import threading
import unittest
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path
from unittest import mock

sys.path.insert(0, str(Path(__file__).resolve().parent))

import docker_explorer_checks as checks  # noqa: E402

PORT = 18765
# Assembled at run time: neither value is a credential, and no literal looks like one.
TOKEN = "T0" + "ab-_" * 10
PASSWORD = "cd12" * 12
ADDRESS = f"http://127.0.0.1:{PORT}/#token={TOKEN}"
LOG = ("MINOS explorer is listening on port " + str(PORT) + " (container interface), read-only.\n"
       "Open this address in a browser of this machine; it carries the session token, do not share it:\n"
       + ADDRESS + "\nexplorer: refused request: token\n")

EXPLORER = {
    "HostConfig": {
        "PortBindings": {f"{PORT}/tcp": [{"HostIp": "127.0.0.1", "HostPort": str(PORT)}]},
        "PublishAllPorts": False,
        "NetworkMode": "project_minos-runtime",
        "ReadonlyRootfs": True,
        "Privileged": False,
        "CapAdd": None,
        "CapDrop": ["ALL"],
        "SecurityOpt": ["no-new-privileges:true"],
        "LogConfig": {"Type": "json-file", "Config": {"max-size": "1m", "max-file": "2"}},
    },
    "Mounts": [
        {"Type": "bind", "Source": "/private/host/path", "Destination": "/var/lib/minos", "RW": False},
        {"Type": "volume", "Name": "tools", "Destination": "/var/lib/minos/tools", "RW": False},
    ],
    "NetworkSettings": {"Ports": {f"{PORT}/tcp": [{"HostIp": "127.0.0.1", "HostPort": str(PORT)}]}},
    "Config": {"Env": ["SOMETHING=private"]},
}
POSTGRES = {
    "HostConfig": {"PortBindings": {}, "PublishAllPorts": False, "NetworkMode": "project_minos-runtime"},
    "NetworkSettings": {"Ports": {"5432/tcp": None}},
}
READS = {
    "page": {"status": 200, "html": True},
    "documents": {"status": 200, "total": 12, "listed": 12},
    "detail": {"status": 200, "indexedContent": True, "divergence": "SOURCE_INTROUVABLE", "currentSource": False},
    "neighbors": {"status": 200},
    "search": {"status": 200},
}
REFUSALS = {"withoutToken": 401, "foreignHost": 403}
BURST = {"sent": 1000, "refused": 1000, "seconds": 4.0}


def problems(results: dict) -> dict:
    return {name: problem for name, problem in results.items() if problem is not None}


def changed(description: dict, path: list, value) -> dict:
    result = copy.deepcopy(description)
    target = result
    for key in path[:-1]:
        target = target[key]
    target[path[-1]] = value
    return result


def without(description: dict, path: list) -> dict:
    result = copy.deepcopy(description)
    target = result
    for key in path[:-1]:
        target = target[key]
    del target[path[-1]]
    return result


class ExposureTest(unittest.TestCase):
    def refused(self, results: dict, name: str, *fragments: str) -> None:
        found = problems(results)
        self.assertEqual([name], list(found), found)
        for fragment in fragments:
            self.assertIn(fragment, found[name])

    def test_the_shipped_configuration_passes(self) -> None:
        self.assertEqual({}, problems(checks.explorer_exposure(EXPLORER, PORT)))
        self.assertEqual({}, problems(checks.postgres_exposure(POSTGRES)))

    def test_a_port_bound_elsewhere_than_the_loopback_is_refused(self) -> None:
        for address in ("0.0.0.0", "::", "", "192.0.2.1"):
            for section in (["HostConfig", "PortBindings"], ["NetworkSettings", "Ports"]):
                with self.subTest(address=address, section=section):
                    wrong = changed(EXPLORER, [*section, f"{PORT}/tcp"],
                                    [{"HostIp": address, "HostPort": str(PORT)}])
                    self.refused(checks.explorer_exposure(wrong, PORT), "explorer.port", str(PORT), repr(address))

    def test_a_second_port_is_refused(self) -> None:
        for section in (["HostConfig", "PortBindings"], ["NetworkSettings", "Ports"]):
            with self.subTest(section=section):
                wrong = changed(EXPLORER, [*section, "9000/tcp"], [{"HostIp": "127.0.0.1", "HostPort": "9000"}])
                self.refused(checks.explorer_exposure(wrong, PORT), "explorer.port", "9000")

    def test_a_second_address_of_the_same_port_is_refused(self) -> None:
        wrong = changed(EXPLORER, ["NetworkSettings", "Ports", f"{PORT}/tcp"],
                        [{"HostIp": "127.0.0.1", "HostPort": str(PORT)}, {"HostIp": "::", "HostPort": str(PORT)}])
        self.refused(checks.explorer_exposure(wrong, PORT), "explorer.port", "'::'")

    def test_another_host_port_or_no_port_is_refused(self) -> None:
        other = changed(EXPLORER, ["NetworkSettings", "Ports", f"{PORT}/tcp"],
                        [{"HostIp": "127.0.0.1", "HostPort": "1"}])
        self.refused(checks.explorer_exposure(other, PORT), "explorer.port")
        self.refused(checks.explorer_exposure(changed(EXPLORER, ["NetworkSettings", "Ports"], {}), PORT),
                     "explorer.port")

    def test_every_exposed_port_published_is_refused(self) -> None:
        self.refused(checks.explorer_exposure(changed(EXPLORER, ["HostConfig", "PublishAllPorts"], True), PORT),
                     "explorer.port", "PublishAllPorts")

    def test_the_network_of_the_host_is_refused(self) -> None:
        self.refused(checks.explorer_exposure(changed(EXPLORER, ["HostConfig", "NetworkMode"], "host"), PORT),
                     "explorer.network", "host")
        self.refused(checks.postgres_exposure(changed(POSTGRES, ["HostConfig", "NetworkMode"], "host")),
                     "postgres.network", "host")

    def test_writable_data_is_refused(self) -> None:
        for index, name in ((0, "/var/lib/minos"), (1, "/var/lib/minos/tools")):
            with self.subTest(mount=name):
                self.refused(checks.explorer_exposure(changed(EXPLORER, ["Mounts", index, "RW"], True), PORT),
                             "explorer.data", name, "writable")

    def test_data_that_are_not_mounted_are_refused(self) -> None:
        self.refused(checks.explorer_exposure(changed(EXPLORER, ["Mounts"], []), PORT),
                     "explorer.data", "/var/lib/minos")

    def test_a_writable_root_is_refused(self) -> None:
        self.refused(checks.explorer_exposure(changed(EXPLORER, ["HostConfig", "ReadonlyRootfs"], False), PORT),
                     "explorer.root", "writable")

    def test_capabilities_are_refused(self) -> None:
        for path, value in ((["HostConfig", "CapDrop"], None), (["HostConfig", "CapDrop"], ["NET_RAW"]),
                            (["HostConfig", "CapAdd"], ["NET_ADMIN"]), (["HostConfig", "Privileged"], True)):
            with self.subTest(path=path, value=value):
                self.refused(checks.explorer_exposure(changed(EXPLORER, path, value), PORT),
                             "explorer.capabilities")

    def test_new_privileges_are_refused(self) -> None:
        for value in (None, [], ["no-new-privileges:false"], ["seccomp=unconfined"]):
            with self.subTest(value=value):
                self.refused(checks.explorer_exposure(changed(EXPLORER, ["HostConfig", "SecurityOpt"], value), PORT),
                             "explorer.privileges", "privileges")

    def test_the_short_form_of_no_new_privileges_passes(self) -> None:
        short = changed(EXPLORER, ["HostConfig", "SecurityOpt"], ["no-new-privileges"])
        self.assertEqual({}, problems(checks.explorer_exposure(short, PORT)))

    def test_an_unbounded_journal_is_refused(self) -> None:
        options = ["HostConfig", "LogConfig", "Config"]
        cases = [
            (changed(EXPLORER, ["HostConfig", "LogConfig", "Type"], "journald"), "driver"),
            (without(EXPLORER, [*options, "max-size"]), "max-size"),
            (without(EXPLORER, [*options, "max-file"]), "max-file"),
            (changed(EXPLORER, [*options, "max-size"], "-1"), "max-size"),
            (changed(EXPLORER, [*options, "max-size"], "0m"), "max-size"),
            (changed(EXPLORER, [*options, "max-file"], "0"), "max-file"),
            (changed(EXPLORER, options, None), "max-size"),
        ]
        for wrong, fragment in cases:
            with self.subTest(fragment=fragment, log=wrong["HostConfig"]["LogConfig"]):
                self.refused(checks.explorer_exposure(wrong, PORT), "explorer.journal", fragment)

    def test_a_published_postgresql_port_is_refused(self) -> None:
        binding = [{"HostIp": "127.0.0.1", "HostPort": "5432"}]
        for section in (["HostConfig", "PortBindings"], ["NetworkSettings", "Ports"]):
            with self.subTest(section=section):
                self.refused(checks.postgres_exposure(changed(POSTGRES, [*section, "5432/tcp"], binding)),
                             "postgres.port", "5432")
        self.refused(checks.postgres_exposure(changed(POSTGRES, ["HostConfig", "PublishAllPorts"], True)),
                     "postgres.port", "PublishAllPorts")

    def test_an_absent_field_is_a_refusal(self) -> None:
        for name, path in (
            ("explorer.port", ["HostConfig", "PortBindings"]),
            ("explorer.port", ["HostConfig", "PublishAllPorts"]),
            ("explorer.port", ["NetworkSettings", "Ports"]),
            ("explorer.port", ["NetworkSettings", "Ports", f"{PORT}/tcp", 0, "HostIp"]),
            ("explorer.network", ["HostConfig", "NetworkMode"]),
            ("explorer.data", ["Mounts"]),
            ("explorer.data", ["Mounts", 0, "RW"]),
            ("explorer.data", ["Mounts", 1, "RW"]),
            ("explorer.root", ["HostConfig", "ReadonlyRootfs"]),
            ("explorer.capabilities", ["HostConfig", "CapDrop"]),
            ("explorer.capabilities", ["HostConfig", "CapAdd"]),
            ("explorer.capabilities", ["HostConfig", "Privileged"]),
            ("explorer.privileges", ["HostConfig", "SecurityOpt"]),
            ("explorer.journal", ["HostConfig", "LogConfig"]),
        ):
            with self.subTest(name=name, path=path):
                self.refused(checks.explorer_exposure(without(EXPLORER, path), PORT), name)
        for name, path in (
            ("postgres.port", ["HostConfig", "PortBindings"]),
            ("postgres.port", ["HostConfig", "PublishAllPorts"]),
            ("postgres.port", ["NetworkSettings", "Ports"]),
            ("postgres.network", ["HostConfig", "NetworkMode"]),
        ):
            with self.subTest(name=name, path=path):
                self.refused(checks.postgres_exposure(without(POSTGRES, path)), name)

    def test_an_empty_description_fails_every_check(self) -> None:
        for results in (checks.explorer_exposure({}, PORT), checks.postgres_exposure({})):
            self.assertEqual(set(results), set(problems(results)))

    def test_the_kept_description_has_no_host_path_and_no_environment(self) -> None:
        kept = json.dumps(checks.reduced_description(EXPLORER))
        self.assertIn("/var/lib/minos", kept)
        for private in ("/private/host/path", "SOMETHING"):
            self.assertNotIn(private, kept)


class ReadsTest(unittest.TestCase):
    def test_answered_reads_pass(self) -> None:
        self.assertEqual({}, problems(checks.reads(READS)))
        self.assertEqual({}, problems(checks.refusals(REFUSALS)))

    def test_an_empty_list_is_named(self) -> None:
        for wrong in ({"status": 200, "total": 0, "listed": 0}, {"status": 200, "total": 3, "listed": 0},
                      {"status": 200, "total": 0, "listed": 3},
                      {"status": 200, "total": None, "listed": None}):
            with self.subTest(wrong=wrong):
                found = problems(checks.reads(changed(READS, ["documents"], wrong)))
                self.assertEqual(["read.documents"], list(found))
                self.assertIn("empty", found["read.documents"])

    def test_an_unexpected_status_is_named(self) -> None:
        for name in READS:
            for status in (404, 500, None):
                with self.subTest(name=name, status=status):
                    found = problems(checks.reads(changed(READS, [name, "status"], status)))
                    self.assertEqual([f"read.{name}"], list(found))
                    self.assertIn(str(status), found[f"read.{name}"])

    def test_an_absent_read_is_a_refusal(self) -> None:
        for name in READS:
            with self.subTest(name=name):
                self.assertEqual([f"read.{name}"], list(problems(checks.reads(without(READS, [name])))))

    def test_a_page_that_is_not_html_is_refused(self) -> None:
        self.assertEqual(["read.page"], list(problems(checks.reads(changed(READS, ["page", "html"], False)))))

    def test_the_detail_keeps_its_content_and_announces_the_missing_source(self) -> None:
        for path, value, fragment in ((["detail", "indexedContent"], False, "indexed content"),
                                      (["detail", "divergence"], "IDENTIQUE", "IDENTIQUE"),
                                      (["detail", "currentSource"], True, "source")):
            with self.subTest(path=path):
                found = problems(checks.reads(changed(READS, path, value)))
                self.assertEqual(["read.detail"], list(found))
                self.assertIn(fragment, found["read.detail"])

    def test_an_accepted_call_is_refused(self) -> None:
        for name, wanted in REFUSALS.items():
            for status in (200, 404, 401 if wanted == 403 else 403, None):
                with self.subTest(name=name, status=status):
                    found = problems(checks.refusals(changed(REFUSALS, [name], status)))
                    self.assertEqual([f"refusal.{name}"], list(found))
                    self.assertIn(str(wanted), found[f"refusal.{name}"])
        self.assertEqual({"refusal.withoutToken", "refusal.foreignHost"}, set(problems(checks.refusals({}))))


class StorageTest(unittest.TestCase):
    def test_an_index_in_postgresql_passes(self) -> None:
        self.assertEqual({}, problems(checks.storage(12, "12\n", "0\n")))

    def test_an_index_elsewhere_is_refused(self) -> None:
        for name, total, counted, local in (
            ("empty database", 12, "0", "0"), ("empty everywhere", 0, "0", "0"), ("another number", 12, "11", "0"),
            ("absent count", 12, "", "0"), ("unreadable count", 12, "unreadable", "0"), ("no count", 12, None, "0"),
            ("negative count", -1, "-1", "0"), ("local index", 12, "12", "3"),
            ("unreadable local index", 12, "12", "unreadable"), ("absent local index", 12, "12", None),
            ("unknown total", None, "12", "0"),
        ):
            with self.subTest(name=name):
                found = problems(checks.storage(total, counted, local))
                self.assertEqual(["storage.postgresql"], list(found))
                self.assertIn("the index is not in PostgreSQL", found["storage.postgresql"])


    def test_a_local_index_is_named_before_the_service_starts(self) -> None:
        # An empty index is left to the reads, which name the empty list.
        for counted, local in (("12", "0"), ("0", "0")):
            self.assertEqual({}, problems(checks.location(counted, local)))
        for counted, local in (("unreadable", "3"), ("12", "3"), ("12", "unreadable"), (None, "0"), ("12", None)):
            with self.subTest(counted=counted, local=local):
                self.assertIn("the index is not in PostgreSQL",
                              problems(checks.location(counted, local))["storage.postgresql"])


class BurstTest(unittest.TestCase):
    def test_a_summarised_burst_passes(self) -> None:
        for before, after in ((1, 1), (1, 2), (1, 3), (0, 2)):
            self.assertEqual({}, problems(checks.burst(BURST, before, after)))

    def test_a_burst_that_is_served_or_written_is_refused(self) -> None:
        for name, burst, before, after in (
            ("one answered", dict(BURST, refused=999), 1, 1), ("fewer sent", dict(BURST, sent=999, refused=999), 1, 1),
            ("too slow", dict(BURST, seconds=60.0), 1, 1), ("no duration", {"sent": 1000, "refused": 1000}, 1, 1),
            ("three lines", BURST, 1, 4), ("no line at all", BURST, 0, 0), ("lines lost", BURST, 3, 1),
            ("unreadable", BURST, None, 1), ("nothing", {}, 1, 1),
        ):
            with self.subTest(name=name):
                self.assertEqual(["refusal.burst"], list(problems(checks.burst(burst, before, after))))

    def test_the_lines_of_the_reason_are_counted(self) -> None:
        journal = ("explorer: refused request: token\nexplorer: refused requests: token (998 since the previous line)\n"
                   "explorer: refused request: host\nsomething about a token\n")
        self.assertEqual(2, checks.refused_token_lines(journal))


class SecretsTest(unittest.TestCase):
    def setUp(self) -> None:
        directory = tempfile.TemporaryDirectory(prefix="minos-explorer-checks-")
        self.addCleanup(directory.cleanup)
        self.root = Path(directory.name)
        self.secrets = {"session token": TOKEN, "PostgreSQL password": PASSWORD}

    def test_the_token_is_read_on_the_address_line_of_the_port_only(self) -> None:
        self.assertEqual(TOKEN, checks.session_token(LOG, PORT))
        self.assertIsNone(checks.session_token(LOG, PORT + 1))
        self.assertIsNone(checks.session_token("MINOS explorer is listening\n", PORT))
        self.assertIsNone(checks.session_token(f"http://127.0.0.1:{PORT}/#token=\n", PORT))

    def test_a_restarted_service_gives_its_last_token(self) -> None:
        self.assertEqual(TOKEN, checks.session_token(LOG.replace(TOKEN, "old" * 10) + LOG, PORT))

    def test_the_kept_journal_carries_a_mark_instead_of_the_token(self) -> None:
        kept = checks.redacted(LOG + "password=" + PASSWORD + "\n", self.secrets)
        self.assertNotIn(TOKEN, kept)
        self.assertNotIn(PASSWORD, kept)
        self.assertIn(f"http://127.0.0.1:{PORT}/#token={checks.REMOVED}", kept)

    def test_the_journal_is_cleaned_even_when_the_token_was_not_read(self) -> None:
        self.assertNotIn(TOKEN, checks.redacted(LOG, {}))

    def test_the_token_is_removed_wherever_the_journal_repeats_it(self) -> None:
        # The journal of a failure is cleaned without knowing the token: the address lines give it, one per start.
        earlier = "earlier" * 6
        journal = f"Bearer {TOKEN}\n{LOG}{ADDRESS.replace(TOKEN, earlier)}\nheader={TOKEN}, then {earlier}\n"
        kept = checks.redacted(journal, {})
        for value in (TOKEN, earlier):
            self.assertNotIn(value, kept)
        self.assertIn("header=" + checks.REMOVED, kept)

    def test_an_address_whose_token_has_another_form_is_cleaned_to_its_end(self) -> None:
        self.assertEqual(f"http://127.0.0.1:1/#token={checks.REMOVED} next\n",
                         checks.redacted("http://127.0.0.1:1/#token=ab%2Fcd.ef~gh next\n", {}))

    def test_clean_evidence_passes(self) -> None:
        (self.root / "explorer.log").write_text(checks.redacted(LOG, self.secrets), encoding="utf-8")
        self.assertEqual({}, problems(checks.evidence(self.root, self.secrets)))

    def test_a_secret_left_in_a_file_is_refused_without_repeating_it(self) -> None:
        (self.root / "nested").mkdir()
        for label, value in self.secrets.items():
            for name in ("explorer.log", "nested/other.json"):
                with self.subTest(secret=label, file=name):
                    target = self.root / name
                    target.write_bytes(b"\xff\x00before " + value.encode("utf-8") + b" after")
                    found = problems(checks.evidence(self.root, self.secrets))
                    self.assertEqual(["evidence.secrets"], list(found))
                    self.assertIn(name, found["evidence.secrets"])
                    self.assertIn(label, found["evidence.secrets"])
                    self.assertNotIn(value, found["evidence.secrets"])
                    target.unlink()

    def test_evidence_that_cannot_be_searched_is_refused(self) -> None:
        for secrets in ({}, dict(self.secrets, **{"session token": None}), dict(self.secrets, **{"session token": ""}),
                        {"session token": TOKEN}):
            with self.subTest(secrets=sorted(secrets)):
                (self.root / "explorer.log").write_text("clean", encoding="utf-8")
                self.assertEqual(["evidence.secrets"], list(problems(checks.evidence(self.root, secrets))))
        (self.root / "explorer.log").unlink()
        self.assertEqual(["evidence.secrets"], list(problems(checks.evidence(self.root, self.secrets))))


class FakeExplorer(http.server.BaseHTTPRequestHandler):
    """Answers like the service; ``empty`` serves an index without a document."""

    protocol_version = "HTTP/1.1"
    empty = False
    source = {"currentSource": None}

    def log_message(self, *arguments) -> None:
        pass

    def answer(self, status: int, body: bytes = b"", content_type: str = "application/json") -> None:
        self.send_response(status)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def handle_request(self) -> None:
        length = int(self.headers.get("Content-Length", "0"))
        body = json.loads(self.rfile.read(length)) if length else None
        if self.headers.get("Host") != f"127.0.0.1:{self.server.server_port}":
            self.server.foreign.append(self.headers.get("Authorization"))
            return self.answer(403)
        if self.path == "/":
            return self.answer(200, b"<!doctype html><html></html>", "text/html; charset=utf-8")
        if self.headers.get("Authorization") != "Bearer " + TOKEN:
            return self.answer(401)
        documents = [] if self.empty else [{"stableKey": "a key/1"}]
        routes = {
            "/api/v1/projects": {"projects": [{"projectId": "p1"}]},
            "/api/v1/projects/p1/documents": {"totalDocuments": len(documents), "documents": documents},
            "/api/v1/projects/p1/documents/a%20key%2F1": {
                "indexedContent": "text", "divergence": "SOURCE_INTROUVABLE", **self.source},
            "/api/v1/projects/p1/documents/a%20key%2F1/neighbors": {"neighbors": []},
        }
        if self.path == "/api/v1/projects/p1/search" and self.command == "POST" and body.get("query"):
            return self.answer(200, b'{"hits":[]}')
        if self.path in routes and self.command == "GET":
            return self.answer(200, json.dumps(routes[self.path]).encode("utf-8"))
        return self.answer(404)

    do_GET = do_POST = handle_request


class CommandTest(unittest.TestCase):
    """The commands the shell script calls, on a real socket and real files."""

    def setUp(self) -> None:
        directory = tempfile.TemporaryDirectory(prefix="minos-explorer-command-")
        self.addCleanup(directory.cleanup)
        root = Path(directory.name)
        self.work = root / "work"
        self.kept = root / "evidence"
        self.work.mkdir()
        self.kept.mkdir()
        self.password = root / "password"
        self.password.write_text(PASSWORD, encoding="utf-8")

    def serve(self, **answers) -> int:
        handler = type("Handler", (FakeExplorer,), answers)
        server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), handler)
        server.foreign = self.foreign = []
        thread = threading.Thread(target=server.serve_forever, daemon=True)
        thread.start()
        self.addCleanup(thread.join)
        self.addCleanup(server.server_close)
        self.addCleanup(server.shutdown)
        return server.server_port

    def command(self, *arguments: str, text: str = "") -> tuple[int, str]:
        output = io.StringIO()
        with mock.patch.object(sys, "stdin", io.StringIO(text)), redirect_stdout(output), redirect_stderr(output):
            status = checks.main(list(arguments))
        self.assertNotIn(TOKEN, output.getvalue())
        self.assertNotIn(PASSWORD, output.getvalue())
        return status, output.getvalue()

    def journal(self, port: int) -> str:
        return LOG.replace(str(PORT), str(port))

    def observe(self, port: int, **changes) -> None:
        def ported(description: dict) -> dict:
            return json.loads(json.dumps(description).replace(str(PORT), str(port)))
        files = {
            "explorer-container.json": json.dumps([ported(EXPLORER)]),
            "postgres-container.json": json.dumps([POSTGRES]),
            "postgres-documents.txt": "1\n", "local-index-files.txt": "0\n",
            "refused-before.txt": "1\n", "refused-after.txt": "1\n",
        }
        files.update(changes)
        for name, content in files.items():
            if content is not None:
                (self.work / name).write_text(content, encoding="utf-8")

    def judge(self, port: int, text: str | None = None) -> tuple[int, str]:
        return self.command("judge", "--port", str(port), "--work", str(self.work), "--evidence", str(self.kept),
                            "--password-file", str(self.password), text=self.journal(port) if text is None else text)

    def probe(self, port: int) -> None:
        status, output = self.command("probe", "--port", str(port), "--work", str(self.work), text=self.journal(port))
        self.assertEqual(0, status, output)
        status, output = self.command("burst", "--port", str(port), "--work", str(self.work))
        self.assertEqual(0, status, output)

    def test_a_conforming_service_passes_and_keeps_clean_evidence(self) -> None:
        port = self.serve()
        self.probe(port)
        self.observe(port)
        status, output = self.judge(port)
        self.assertEqual(0, status, output)
        report = json.loads((self.kept / "explorer-checks.json").read_text(encoding="utf-8"))
        self.assertEqual("PASS", report["result"])
        self.assertEqual({"PASS"}, {check["result"] for check in report["checks"]})
        self.assertEqual({"explorer-checks.json", "explorer-inspect.json", "explorer.log"},
                         {path.name for path in self.kept.iterdir()})
        self.assertIn(checks.REMOVED, (self.kept / "explorer.log").read_text(encoding="utf-8"))
        for path in [*self.kept.iterdir(), *self.work.iterdir()]:
            self.assertNotIn(TOKEN, path.read_text(encoding="utf-8"), path.name)

    def test_the_foreign_host_is_the_only_thing_wrong_with_its_request(self) -> None:
        self.probe(self.serve())
        self.assertEqual(["Bearer " + TOKEN], self.foreign)

    def test_an_empty_index_fails_and_is_named(self) -> None:
        port = self.serve(empty=True)
        self.probe(port)
        self.observe(port, **{"postgres-documents.txt": "0\n"})
        status, output = self.judge(port)
        self.assertEqual(1, status)
        self.assertIn("read.documents: the list of documents is empty", output)
        report = json.loads((self.kept / "explorer-checks.json").read_text(encoding="utf-8"))
        self.assertEqual("FAIL", report["result"])

    def test_a_detail_that_does_not_say_whether_the_source_exists_fails(self) -> None:
        for source in ({}, {"currentSource": {"content": "text"}}):
            with self.subTest(source=source):
                port = self.serve(source=source)
                self.probe(port)
                self.observe(port)
                status, output = self.judge(port)
                self.assertEqual(1, status)
                self.assertIn("read.detail", output)

    def test_a_secret_in_a_refused_value_is_neither_printed_nor_reported(self) -> None:
        port = self.serve()
        self.probe(port)
        for value in (TOKEN, PASSWORD):
            with self.subTest(secret="token" if value == TOKEN else "password"):
                wrong = changed(EXPLORER, ["HostConfig", "SecurityOpt"], [value])
                self.observe(port, **{"explorer-container.json": json.dumps([wrong]).replace(str(PORT), str(port))})
                status, output = self.judge(port)  # command() refuses a secret in the output
                self.assertEqual(1, status)
                self.assertIn("explorer.privileges", output)
                self.assertIn("evidence.secrets", output)
                self.assertFalse((self.kept / "explorer-inspect.json").exists())
                report = (self.kept / "explorer-checks.json").read_text(encoding="utf-8")
                self.assertNotIn(value, report)
                self.assertIn(checks.REMOVED, report)

    def test_an_absent_observation_fails(self) -> None:
        port = self.serve()
        self.probe(port)
        for name in ("explorer-container.json", "postgres-container.json", "postgres-documents.txt",
                     "local-index-files.txt", "refused-before.txt", "refused-after.txt", "reads.json", "burst.json"):
            with self.subTest(name=name):
                self.observe(port)
                saved = (self.work / name).read_text(encoding="utf-8")
                (self.work / name).unlink()
                self.assertEqual(1, self.judge(port)[0])
                (self.work / name).write_text(saved, encoding="utf-8")
        self.observe(port, **{"explorer-container.json": "not json"})
        self.assertEqual(1, self.judge(port)[0])

    def test_a_secret_already_in_the_evidence_fails_and_its_file_is_removed(self) -> None:
        port = self.serve()
        self.probe(port)
        self.observe(port)
        leak = self.kept / "earlier.txt"
        leak.write_text(PASSWORD, encoding="utf-8")
        status, output = self.judge(port)
        self.assertEqual(1, status)
        self.assertIn("earlier.txt", output)
        self.assertFalse(leak.exists())
        report = json.loads((self.kept / "explorer-checks.json").read_text(encoding="utf-8"))
        self.assertEqual("FAIL", report["result"])

    def test_a_journal_without_the_address_fails(self) -> None:
        port = self.serve()
        self.probe(port)
        self.observe(port)
        status, output = self.judge(port, text="no address here\n")
        self.assertEqual(1, status)
        self.assertIn("evidence.secrets", output)
        self.assertEqual(1, self.command("probe", "--port", str(port), "--work", str(self.work), text="")[0])
        self.assertEqual(1, self.command("has-address", "--port", str(port), text="")[0])
        self.assertEqual(0, self.command("has-address", "--port", str(port), text=self.journal(port))[0])

    def test_a_service_that_does_not_answer_fails(self) -> None:
        port = int(self.command("free-port")[1])
        status, _ = self.command("probe", "--port", str(port), "--work", str(self.work), text=self.journal(port))
        self.assertEqual(0, status, "a failed read is an observation, judged with the others")
        self.command("burst", "--port", str(port), "--work", str(self.work))
        self.observe(port)
        status, output = self.judge(port)
        self.assertEqual(1, status)
        for name in ("read.page", "read.documents", "refusal.withoutToken", "refusal.burst"):
            self.assertIn(name, output)

    def test_the_location_of_the_index_is_read_from_the_observations(self) -> None:
        self.observe(PORT)
        self.assertEqual(0, self.command("index-location", "--work", str(self.work))[0])
        self.observe(PORT, **{"postgres-documents.txt": "unreadable\n", "local-index-files.txt": "2\n"})
        status, output = self.command("index-location", "--work", str(self.work))
        self.assertEqual(1, status)
        self.assertIn("the index is not in PostgreSQL", output)

    def test_the_failure_journal_is_cleaned(self) -> None:
        target = self.kept / "explorer.log"
        status, _ = self.command("keep-log", "--output", str(target), "--password-file", str(self.password),
                                 text=f"Bearer {TOKEN}\n{LOG}token {TOKEN} {PASSWORD}")
        self.assertEqual(0, status)
        kept = target.read_text(encoding="utf-8")
        self.assertNotIn(TOKEN, kept)
        self.assertNotIn(PASSWORD, kept)

    def test_a_journal_is_not_kept_when_the_password_cannot_be_read(self) -> None:
        target = self.kept / "explorer.log"
        status, _ = self.command("keep-log", "--output", str(target), "--password-file", str(self.work / "none"),
                                 text=LOG)
        self.assertEqual(1, status)
        self.assertFalse(target.exists())

    def test_the_free_port_can_be_bound(self) -> None:
        with socket.create_server(("127.0.0.1", int(self.command("free-port")[1]))):
            pass

    def test_the_refused_lines_are_counted(self) -> None:
        self.assertEqual((0, "1\n"), self.command("count-refused", text=LOG))


if __name__ == "__main__":
    unittest.main()
