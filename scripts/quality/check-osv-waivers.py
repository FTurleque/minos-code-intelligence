#!/usr/bin/env python3
"""Fail when an OSV waiver (osv-scanner.toml) is malformed and, with --watch, close to its expiry or useless (AUD-DEP-23).

OSV-Scanner applies an osv-scanner.toml to the lockfiles of its directory. This script reads every one of them.

Without option, on every pull request, no network and no opinion on the date. A file is refused when:

* it is not readable TOML, or holds anything but ``[[IgnoredVulns]]`` entries (a ``[[PackageOverrides]]`` waives every
  advisory of a package, present and future);
* an entry has no advisory (``id``), no ``reason``, no expiry, a key this script does not know, or repeats the
  advisory of another entry. The expiry is a YYYY-MM-DD date under ``ignoreUntil`` or ``effectiveUntil``, the name
  that OSV-Scanner v2.7.1 prefers and v2.7.0 does not know; both at once are refused;
* its directory holds none of the locks read here, or one of them cannot be read: ``*package-lock.json`` (npm, with a
  ``packages`` table), ``gradle.lockfile``, ``buildscript-gradle.lockfile``, ``verification-metadata.xml``. A waiver
  for another form, a ``pom.xml`` for instance, is refused until ``lock_reader`` has a reader for it, with its test.

No directory name is skipped: a file under ``build`` or ``node_modules``, tracked or not, is read like the others.

With --watch, once a week, the packages of these locks are sent to the OSV API (names and versions, nothing else). A
waiver fails when it expires in EXPIRY_NOTICE_DAYS days or less, when its expiry is more than MAXIMUM_DAYS days away,
or when OSV returns its exact identifier for no package locked in its directory; an alias (a CVE for a GHSA) is not
that identifier. A malformed file stops the watch before any query. No date ever fails a pull request.

Exit codes: 0 nothing to report; 1 a malformed waiver, an expiry too close or too far, or a useless waiver; 2 the
advisory service could not be read: those expiry alerts, known without it, are still shown, and nothing is said of the usefulness. A network
failure is never "the advisory is gone".

What this does not prove: that a reason is true, or that an advisory without a waiver is absent (that is the scan of
pr-ci.yml). Nor that the scan uses these files and these locks: this script reads neither its arguments (a ``--config``,
a wider ``--x-exclude``) nor the rules of Git (an ignored lock), and a waiver that only serves a lock it does
not read would be called useless; the message names the locks that were read. The script changes no file.

Self-test (no network, simulated answers): python scripts/quality/test_check_osv_waivers.py
"""
from __future__ import annotations

import argparse
import datetime
import json
import re
import sys
import tomllib
import xml.etree.ElementTree as ElementTree
from collections.abc import Callable
from dataclasses import dataclass
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import gate_cli  # noqa: E402 - after the script's directory is added to the path
from osv_client import Fetch, Query, ServiceUnavailable, fetch_json, query_advisories  # noqa: E402 - same reason

DEFAULT_ROOT = Path(__file__).resolve().parents[2]
LABEL = "OSV WAIVERS"
WAIVER_FILE = "osv-scanner.toml"
SKIPPED_DIRECTORIES = frozenset({".git"})
EXPIRY_KEYS = ("ignoreUntil", "effectiveUntil")
ENTRY_KEYS = frozenset({"id", "reason", *EXPIRY_KEYS})
# Three Monday runs before the expiry.
EXPIRY_NOTICE_DAYS = 21
# The longest a waiver may run without being read again.
MAXIMUM_DAYS = 180

GRADLE_COORDINATE = re.compile(r"^(?P<name>[^:=\s]+:[^:=\s]+):(?P<version>[^:=\s]+)=")


@dataclass(frozen=True)
class Waiver:
    advisory: str
    until: datetime.date


@dataclass(frozen=True)
class WaiverFile:
    """One osv-scanner.toml, with the locks of its directory and the packages they hold."""
    relative: str
    waivers: tuple[Waiver, ...]
    locks: tuple[str, ...]
    packages: frozenset[Query]

    def name_of(self, waiver: Waiver) -> str:
        return f"{self.relative}: {waiver.advisory}"


def npm_packages(content: bytes) -> set[Query]:
    lock = json.loads(content.decode("utf-8"))
    entries = lock.get("packages") if isinstance(lock, dict) else None
    if not isinstance(entries, dict):
        raise ValueError("no 'packages' table")
    found: set[Query] = set()
    for path, entry in entries.items():
        _, installed, name = path.rpartition("node_modules/")
        if not isinstance(entry, dict):
            raise ValueError(f"'{path}' is not a table")
        if not installed or entry.get("link"):  # the project itself or a local package: not in the npm registry
            continue
        version = entry.get("version")
        if not isinstance(version, str) or not version:
            raise ValueError(f"'{path}' has no version")
        found.add(Query("npm", entry.get("name", name), version))
    return found


def gradle_packages(content: bytes) -> set[Query]:
    found: set[Query] = set()
    for number, line in enumerate(content.decode("utf-8").splitlines(), start=1):
        if not line.strip() or line.startswith(("#", "empty=")):
            continue
        coordinate = GRADLE_COORDINATE.match(line)
        if not coordinate:
            raise ValueError(f"line {number} is not a coordinate")
        found.add(Query("Maven", coordinate["name"], coordinate["version"]))
    return found


def verified_packages(content: bytes) -> set[Query]:
    root = ElementTree.fromstring(content)
    if root.tag.rpartition("}")[2] != "verification-metadata":
        raise ValueError("not a Gradle verification metadata file")
    found: set[Query] = set()
    for component in root.findall("{*}components/{*}component"):
        group, name, version = (component.get(key) for key in ("group", "name", "version"))
        if not (group and name and version):
            raise ValueError("a component has no group, name or version")
        found.add(Query("Maven", f"{group}:{name}", version))
    return found


def lock_reader(name: str) -> Callable[[bytes], set[Query]] | None:
    """The reader of a lock, by its file name; None for a file that is not a lock this script reads."""
    if name.endswith("package-lock.json"):
        return npm_packages
    return {"gradle.lockfile": gradle_packages, "buildscript-gradle.lockfile": gradle_packages,
            "verification-metadata.xml": verified_packages}.get(name)


def read_entry(entry: object, where: str) -> tuple[Waiver | None, list[str]]:
    """(waiver, []), or (None, everything wrong with the entry)."""
    if not isinstance(entry, dict):
        return None, [f"{where} is not a table"]
    advisory, reason = entry.get("id"), entry.get("reason")
    failures: list[str] = []
    if isinstance(advisory, str) and advisory.strip():
        where = f"{where} ({advisory})"
    else:
        failures.append(f"{where}: 'id' must name one advisory")
    if not (isinstance(reason, str) and reason.strip()):
        failures.append(f"{where}: 'reason' must say why the advisory is waived")
    dated = [key for key in EXPIRY_KEYS if key in entry]
    until = entry[dated[0]] if dated else None
    if not dated:
        failures.append(f"{where}: no expiry date, write one under '{EXPIRY_KEYS[0]}' or '{EXPIRY_KEYS[1]}'")
    elif len(dated) > 1:
        failures.append(f"{where}: the expiry is under both '{EXPIRY_KEYS[0]}' and '{EXPIRY_KEYS[1]}', keep one")
    elif type(until) is not datetime.date:  # a datetime is a date for isinstance
        failures.append(f"{where}: '{dated[0]}' must be a YYYY-MM-DD date without quotes")
    failures += [f"{where}: unknown key '{key}'" for key in sorted(set(entry) - ENTRY_KEYS)]
    return (None, failures) if failures else (Waiver(advisory, until), [])


def read_waivers(path: Path, relative: str) -> tuple[list[Waiver], list[str]]:
    """(well-formed waivers of the file, failures)."""
    try:
        content = tomllib.loads(path.read_bytes().decode("utf-8"))
    except (OSError, ValueError) as error:
        return [], [f"{relative}: unreadable ({error})"]
    failures = [f"{relative}: '{key}' is not allowed, only [[IgnoredVulns]] entries waive one advisory at a time"
                for key in sorted(set(content) - {"IgnoredVulns"})]
    entries = content.get("IgnoredVulns", [])
    if not isinstance(entries, list):
        return [], [*failures, f"{relative}: IgnoredVulns must be written as [[IgnoredVulns]] entries"]
    waivers: list[Waiver] = []
    for number, entry in enumerate(entries, start=1):
        where = f"{relative}: entry {number}"
        waiver, problems = read_entry(entry, where)
        failures += problems
        if waiver and any(waiver.advisory == other.advisory for other in waivers):
            failures.append(f"{where} ({waiver.advisory}) repeats the advisory of another entry")
        elif waiver:
            waivers.append(waiver)
    return waivers, failures


def read_locks(directory: Path, relative: str) -> tuple[list[str], set[Query], list[str]]:
    """(names of the locks next to the waiver file, packages they hold, failures)."""
    names: list[str] = []
    packages: set[Query] = set()
    failures: list[str] = []
    for path in sorted(directory.iterdir()):
        reader = lock_reader(path.name)
        if not reader:
            continue
        names.append(path.name)
        try:
            packages |= reader(path.read_bytes())
        except (OSError, ValueError, ElementTree.ParseError) as error:
            failures.append(f"{Path(relative).with_name(path.name).as_posix()}: unreadable lock ({error}), the waivers "
                            f"of {relative} cannot be checked")
    if not names:
        failures.append(f"{relative}: no lock that this script reads in its directory (*package-lock.json, "
                        f"gradle.lockfile, buildscript-gradle.lockfile, verification-metadata.xml): add a reader for its lock "
                        f"to lock_reader in scripts/quality/check-osv-waivers.py, with its test")
    return names, packages, failures


def check(root: Path) -> tuple[list[str], list[WaiverFile]]:
    """(failures of form, waiver files read)."""
    failures: list[str] = []
    files: list[WaiverFile] = []
    for path in gate_cli.repository_files(root, SKIPPED_DIRECTORIES):
        if path.name != WAIVER_FILE:
            continue
        relative = path.relative_to(root).as_posix()
        waivers, problems = read_waivers(path, relative)
        locks, packages, unread = read_locks(path.parent, relative)
        failures += problems + unread
        files.append(WaiverFile(relative, tuple(waivers), tuple(locks), frozenset(packages)))
    return failures, files


def expiry_alerts(files: list[WaiverFile], today: datetime.date) -> dict[str, str]:
    """{waiver: alert} for the expiries within EXPIRY_NOTICE_DAYS days (or passed) or beyond MAXIMUM_DAYS; no network."""
    alerts: dict[str, str] = {}
    for file in files:
        for waiver in file.waivers:
            remaining = (waiver.until - today).days
            if remaining <= EXPIRY_NOTICE_DAYS:
                when = f"expires on {waiver.until}, in {remaining} day(s)" if remaining > 0 else (
                    f"expired on {waiver.until}")
                alerts[file.name_of(waiver)] = f"{when}: re-evaluate it before the scan blocks the pull requests"
            elif remaining > MAXIMUM_DAYS:
                alerts[file.name_of(waiver)] = (f"expires on {waiver.until}, in {remaining} day(s), beyond the "
                                                f"{MAXIMUM_DAYS} days a waiver may run: write a closer date")
    return alerts


def useless_waivers(files: list[WaiverFile], fetch: Fetch) -> dict[str, str]:
    """{waiver: alert} for the advisories that no lock of the directory needs; ServiceUnavailable without an answer."""
    queries = sorted({package for file in files if file.waivers for package in file.packages},
                     key=lambda query: (query.ecosystem, query.name, query.version))
    advisories = query_advisories(queries, fetch)
    alerts: dict[str, str] = {}
    for file in files:
        returned = {advisory for package in file.packages for advisory in advisories.get(package, ())}
        for waiver in file.waivers:
            if waiver.advisory not in returned:
                alerts[file.name_of(waiver)] = (
                    f"OSV returns this identifier for no package locked in this directory (locks read: "
                    f"{', '.join(file.locks)}): remove the waiver, or write the exact identifier that OSV returns, "
                    f"not an alias")
    return alerts


def utc_today() -> datetime.date:
    return datetime.datetime.now(datetime.timezone.utc).date()


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=(__doc__ or "").splitlines()[0])
    parser.add_argument("--root", type=Path, default=DEFAULT_ROOT)
    parser.add_argument("--watch", action="store_true", help="query OSV: expiries too close or too far and useless waivers fail")
    arguments = parser.parse_args(argv)
    failures, files = check(arguments.root)
    if gate_cli.report_failures(LABEL, failures):
        return 1
    waivers = [(file.name_of(waiver), waiver) for file in files for waiver in file.waivers]
    alerts: list[str] = []
    if arguments.watch:
        today = utc_today()
        expiries = expiry_alerts(files, today)
        try:
            useless = useless_waivers(files, fetch_json)
        except ServiceUnavailable as error:
            for name, alert in expiries.items():
                print(f"{LABEL} EXPIRY: {name}: {alert}", file=sys.stderr)
            print(f"{LABEL} UNAVAILABLE: {error}. No verdict was reached on the usefulness of the waivers.",
                  file=sys.stderr)
            return 2
        alerts = [f"{name}: {found[name]}" for name, _ in waivers for found in (expiries, useless) if name in found]
        print(f"{LABEL} WATCH (date={today}, notice={EXPIRY_NOTICE_DAYS} days, maximum={MAXIMUM_DAYS} days)")
        for name, waiver in waivers:
            print(f"  - {name} until {waiver.until}: {'alert' if name in expiries or name in useless else 'still needed'}")
    else:
        for name, waiver in waivers:
            print(f"  - {name} until {waiver.until}")
    sys.stdout.flush()
    if gate_cli.report_failures(LABEL, alerts):
        return 1
    print(f"{LABEL} SUCCESS (files={len(files)}, waivers={len(waivers)})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
