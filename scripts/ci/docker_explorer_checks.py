#!/usr/bin/env python3
"""Judges what scripts/ci/qualify-docker-explorer.sh observes of the ``minos-explorer`` Compose service.

This file never calls Docker. The functions judge three kinds of observations: the answers of the service, the
descriptions given by ``docker inspect`` (what Docker applies, not what the Compose file asks for) and the files
kept as evidence. Each returns ``{check name: problem or None}``; an absent or unreadable value is a problem,
never a conformity.

The session token opens the API while the container lives. It is read on the standard input, stays in the memory
of this process, and is never printed, written or accepted as an argument. The PostgreSQL password is read from
the private file whose path is given.
"""
from __future__ import annotations

import argparse
import http.client
import json
import re
import socket
import sys
import time
import urllib.parse
from pathlib import Path

DATA_ROOT = "/var/lib/minos"
LOOPBACK = "127.0.0.1"
REMOVED = "[removed]"
BURST_REQUESTS = 1000
BURST_SECONDS = 60
BURST_LINES = 2
REQUEST_SECONDS = 30
SESSION_TOKEN = "session token"
DATABASE_PASSWORD = "PostgreSQL password"
SECRET_NAMES = (SESSION_TOKEN, DATABASE_PASSWORD)

ADDRESS = re.compile(r"http://127\.0\.0\.1:(\d+)/#token=([A-Za-z0-9_-]+)")
ANY_TOKEN = re.compile(r"(#token=)[^\s\"]+")
TOKEN_VALUE = re.compile(r"#token=([A-Za-z0-9_-]+)")
REFUSED_TOKEN = re.compile(r"explorer: refused requests?: token\b")
COUNT = re.compile(r"\d+")
LOG_SIZE = re.compile(r"[1-9]\d*[kmg]?")
LOG_FILES = re.compile(r"[1-9]\d*")

Results = dict


class _Absent:
    def __repr__(self) -> str:
        return "absent"


ABSENT = _Absent()


def field(description, *path):
    """The value at ``path``, or ABSENT: ``None`` is a value Docker writes, a missing key is not."""
    for key in path:
        if isinstance(description, dict) and key in description:
            description = description[key]
        elif isinstance(description, list) and isinstance(key, int) and key < len(description):
            description = description[key]
        else:
            return ABSENT
    return description


# --- What Docker applies ----------------------------------------------------------------------------------------

def _bindings(description: dict, *path) -> list | None:
    """Every published (container port, host address, host port) of a section, or None when it is absent."""
    section = field(description, *path)
    if section is not None and not isinstance(section, dict):
        return None
    return [(port, field(binding, "HostIp"), field(binding, "HostPort"))
            for port, bindings in (section or {}).items() for binding in (bindings or [])]


PORT_SECTIONS = (("HostConfig", "PortBindings"), ("NetworkSettings", "Ports"))


def _published(description: dict, wanted: list) -> str | None:
    if field(description, "HostConfig", "PublishAllPorts") is not False:
        return f"PublishAllPorts is {field(description, 'HostConfig', 'PublishAllPorts')!r}, not False"
    for path in PORT_SECTIONS:
        found = _bindings(description, *path)
        name = ".".join(path)
        if found is None:
            return f"{name} is absent"
        if found != wanted:
            shown = ", ".join(f"{port} on {address!r} port {host_port!r}" for port, address, host_port in found)
            expected = ", ".join(f"{port} on {address!r}" for port, address, _ in wanted)
            return f"{name} publishes {shown or 'nothing'}; expected {expected or 'nothing'}"
    return None


def _network(description: dict) -> str | None:
    mode = field(description, "HostConfig", "NetworkMode")
    if not isinstance(mode, str) or not mode or mode == "host" or mode.startswith("container:"):
        return f"the network mode is {mode!r}: the container must have its own network"
    return None


def _data(description: dict) -> str | None:
    mounts = field(description, "Mounts")
    if not isinstance(mounts, list):
        return "the mounts are absent"
    if DATA_ROOT not in [field(mount, "Destination") for mount in mounts]:
        return f"{DATA_ROOT} is not mounted"
    writable = [str(field(mount, "Destination")) for mount in mounts if field(mount, "RW") is not False]
    return f"writable mounts: {', '.join(writable)}" if writable else None


def _root(description: dict) -> str | None:
    value = field(description, "HostConfig", "ReadonlyRootfs")
    return None if value is True else f"the root is writable (ReadonlyRootfs is {value!r})"


def _capabilities(description: dict) -> str | None:
    dropped = field(description, "HostConfig", "CapDrop")
    added = field(description, "HostConfig", "CapAdd")
    privileged = field(description, "HostConfig", "Privileged")
    if not isinstance(dropped, list) or "ALL" not in dropped:
        return f"the capabilities are not all dropped (CapDrop is {dropped!r})"
    if added is not None and added != []:
        return f"capabilities are added (CapAdd is {added!r})"
    return None if privileged is False else f"the container is privileged (Privileged is {privileged!r})"


def _privileges(description: dict) -> str | None:
    options = field(description, "HostConfig", "SecurityOpt")
    if isinstance(options, list) and {"no-new-privileges", "no-new-privileges:true"} & set(options):
        return None
    return f"the container may gain privileges (SecurityOpt is {options!r})"


def _journal(description: dict) -> str | None:
    driver = field(description, "HostConfig", "LogConfig", "Type")
    if driver != "json-file":
        return f"the log driver is {driver!r}, not 'json-file'"
    for option, accepted in (("max-size", LOG_SIZE), ("max-file", LOG_FILES)):
        value = field(description, "HostConfig", "LogConfig", "Config", option)
        if not isinstance(value, str) or not accepted.fullmatch(value):
            return f"the journal is not bounded ({option} is {value!r})"
    return None


def explorer_exposure(description: dict, port: int) -> Results:
    return {
        "explorer.port": _published(description, [(f"{port}/tcp", LOOPBACK, str(port))]),
        "explorer.network": _network(description),
        "explorer.data": _data(description),
        "explorer.root": _root(description),
        "explorer.capabilities": _capabilities(description),
        "explorer.privileges": _privileges(description),
        "explorer.journal": _journal(description),
    }


def postgres_exposure(description: dict) -> Results:
    return {"postgres.port": _published(description, []), "postgres.network": _network(description)}


def reduced_description(description: dict) -> dict:
    """The fields judged above and no other: the rest names directories of the host and the environment."""
    host = field(description, "HostConfig")
    kept = ("PortBindings", "PublishAllPorts", "NetworkMode", "ReadonlyRootfs", "Privileged", "CapAdd", "CapDrop",
            "SecurityOpt", "LogConfig")
    mounts = field(description, "Mounts")
    return {
        "HostConfig": {name: host[name] for name in kept if name in host} if isinstance(host, dict) else None,
        "Mounts": [{name: mount[name] for name in ("Type", "Destination", "RW") if name in mount}
                   for mount in mounts if isinstance(mount, dict)] if isinstance(mounts, list) else None,
        "NetworkSettings": {"Ports": None if field(description, "NetworkSettings", "Ports") is ABSENT
                            else field(description, "NetworkSettings", "Ports")},
    }


# --- What the service answers -----------------------------------------------------------------------------------

def _status(observed, wanted: int) -> str | None:
    status = field(observed, "status") if isinstance(observed, dict) else observed
    return None if status == wanted else f"answered {status!r}, expected {wanted}"


def _documents(observed) -> str | None:
    for name in ("total", "listed"):
        value = field(observed, name)
        if not isinstance(value, int) or value < 1:
            return f"the list of documents is empty ({name}: {value!r})"
    return None


def _detail(observed) -> str | None:
    if field(observed, "indexedContent") is not True:
        return "the detail has no indexed content"
    if field(observed, "divergence") != "SOURCE_INTROUVABLE" or field(observed, "currentSource") is not False:
        return ("the project is not mounted, but its source is not announced as missing "
                f"(divergence: {field(observed, 'divergence')!r})")
    return None


def _page(observed) -> str | None:
    return None if field(observed, "html") is True else "the page is not an HTML document"


def reads(observed: dict) -> Results:
    content = {"page": _page, "documents": _documents, "detail": _detail}
    results = {}
    for name in ("page", "documents", "detail", "neighbors", "search"):
        answer = field(observed, name)
        problem = _status(answer, 200)
        if problem is None and name in content:
            problem = content[name](answer)
        results[f"read.{name}"] = problem
    return results


def refusals(observed: dict) -> Results:
    return {"refusal.withoutToken": _status(field(observed, "withoutToken"), 401),
            "refusal.foreignHost": _status(field(observed, "foreignHost"), 403)}


def refused_token_lines(journal: str) -> int:
    return len(REFUSED_TOKEN.findall(journal))


def burst(observed: dict, before, after) -> Results:
    sent, refused, seconds = (field(observed, name) for name in ("sent", "refused", "seconds"))
    problem = None
    if sent != BURST_REQUESTS or refused != BURST_REQUESTS:
        problem = f"{refused!r} requests refused of {sent!r} sent, expected {BURST_REQUESTS} of {BURST_REQUESTS}"
    elif not isinstance(seconds, (int, float)) or seconds >= BURST_SECONDS:
        problem = f"the burst took {seconds!r} s, expected less than {BURST_SECONDS} s"
    elif before is None or after is None:
        problem = "the lines of the journal were not counted"
    elif after < 1 or after < before:
        problem = f"the journal does not show the refusals ({before} line(s) before, {after} after)"
    elif after - before > BURST_LINES:
        problem = f"the journal gained {after - before} lines, expected at most {BURST_LINES}"
    return {"refusal.burst": problem}


# --- Where the index is ----------------------------------------------------------------------------------------

def parsed_count(text: str | None) -> int | None:
    text = (text or "").strip()
    return int(text) if COUNT.fullmatch(text) else None


def _elsewhere(problem: str | None) -> Results:
    return {"storage.postgresql": None if problem is None else f"the index is not in PostgreSQL: {problem}"}


def location(counted: str | None, local_files: str | None) -> Results:
    """Where the index is, before the service starts. Without its configuration MINOS uses its local storage."""
    local = parsed_count(local_files)
    if local is None:
        return _elsewhere("the local semantic index of the data directory could not be looked for")
    if local > 0:
        return _elsewhere(f"the data directory has {local} file(s) of a local semantic index")
    return _elsewhere("its documents could not be counted in the database" if parsed_count(counted) is None else None)


def storage(total, counted: str | None, local_files: str | None) -> Results:
    """The same, and the documents of the database are those the explorer lists."""
    results, documents = location(counted, local_files), parsed_count(counted)
    if results["storage.postgresql"] is None and (documents < 1 or documents != total):
        return _elsewhere(f"the database has {documents} document(s), the explorer {total!r}")
    return results


# --- Secrets ----------------------------------------------------------------------------------------------------

def session_token(journal: str, port: int) -> str | None:
    """The token of the last address written for ``port``: a restarted service writes a new one."""
    found = [token for written, token in ADDRESS.findall(journal) if written == str(port)]
    return found[-1] if found else None


def redacted(text: str, secrets: dict) -> str:
    """``text`` without the given values, nor any token an address of the text gives, wherever they are repeated."""
    values = {value for value in secrets.values() if value} | set(TOKEN_VALUE.findall(text))
    text = ANY_TOKEN.sub(lambda match: match.group(1) + REMOVED, text)
    for value in sorted(values, key=len, reverse=True):
        text = text.replace(value, REMOVED)
    return text


def files_with_secrets(directory: Path, secrets: dict) -> dict:
    """{file: names of the secrets it contains}; the values are searched as bytes, whatever the file is."""
    found = {}
    for path in sorted(directory.rglob("*")):
        if path.is_file():
            content = path.read_bytes()
            names = [name for name, value in secrets.items() if value and value.encode("utf-8") in content]
            if names:
                found[path] = names
    return found


def evidence(directory: Path, secrets: dict) -> Results:
    unknown = [name for name in SECRET_NAMES if not secrets.get(name)]
    problem = None
    if unknown:
        problem = f"the evidence cannot be searched: {', '.join(unknown)} not read"
    elif not any(path.is_file() for path in directory.rglob("*")):
        problem = "there is no evidence to search"
    else:
        found = files_with_secrets(directory, secrets)
        if found:
            problem = "; ".join(f"{path.relative_to(directory).as_posix()} contains the {' and the '.join(names)}"
                                for path, names in found.items())
    return {"evidence.secrets": problem}


# --- Observing the service over HTTP ----------------------------------------------------------------------------

class Client:
    """One connection to the published port; the answer of a request is (status, content type, body)."""

    def __init__(self, port: int, token: str | None = None) -> None:
        self.port = port
        self.token = token
        self.connection = http.client.HTTPConnection(LOOPBACK, port, timeout=REQUEST_SECONDS)

    def request(self, method: str, path: str, body: dict | None = None, host: str | None = None):
        payload = None if body is None else json.dumps(body).encode("utf-8")
        try:
            self.connection.putrequest(method, path, skip_host=True)
            self.connection.putheader("Host", host or f"{LOOPBACK}:{self.port}")
            if self.token:
                self.connection.putheader("Authorization", f"Bearer {self.token}")
            if payload is not None:
                self.connection.putheader("Content-Type", "application/json")
                self.connection.putheader("Content-Length", str(len(payload)))
            self.connection.endheaders(payload)
            answer = self.connection.getresponse()
            return answer.status, answer.getheader("Content-Type") or "", answer.read()
        except (OSError, http.client.HTTPException):
            # An answer that never came is an observation: its absent status is judged like a wrong one.
            self.connection.close()
            return None, "", b""

    def document(self, method: str, path: str, body: dict | None = None) -> tuple:
        status, _, content = self.request(method, path, body)
        try:
            value = json.loads(content)
        except ValueError:
            value = None
        return status, value if isinstance(value, dict) else {}

    def close(self) -> None:
        self.connection.close()


def observe_reads(port: int, token: str) -> dict:
    client = Client(port, token)
    try:
        status, content_type, body = client.request("GET", "/")
        observed = {"page": {"status": status, "html": content_type.startswith("text/html") and bool(body)}}
        _, projects = client.document("GET", "/api/v1/projects")
        project = field(projects, "projects", 0, "projectId")
        if not isinstance(project, str):
            return observed
        root = "/api/v1/projects/" + urllib.parse.quote(project, safe="") + "/"
        status, page = client.document("GET", root + "documents")
        documents = page.get("documents") if isinstance(page.get("documents"), list) else []
        observed["documents"] = {"status": status, "total": page.get("totalDocuments"), "listed": len(documents)}
        key = field(documents, 0, "stableKey")
        if isinstance(key, str):
            path = root + "documents/" + urllib.parse.quote(key, safe="")
            status, detail = client.document("GET", path)
            observed["detail"] = {"status": status, "indexedContent": bool(detail.get("indexedContent")),
                                  "divergence": detail.get("divergence"),
                                  # None: the detail does not say it, which is refused like a source found.
                                  "currentSource": detail["currentSource"] is not None
                                  if "currentSource" in detail else None}
            observed["neighbors"] = {"status": client.document("GET", path + "/neighbors")[0]}
        observed["search"] = {"status": client.document("POST", root + "search", {"query": "GreetingService"})[0]}
        return observed
    finally:
        client.close()


def observe_refusals(port: int, token: str) -> dict:
    anonymous, known = Client(port), Client(port, token)
    try:
        # The second call carries the right token: the foreign Host is the only thing wrong with it.
        return {"withoutToken": anonymous.request("GET", "/api/v1/projects")[0],
                "foreignHost": known.request("GET", "/api/v1/projects", host=f"attacker.example:{port}")[0]}
    finally:
        anonymous.close()
        known.close()


def observe_burst(port: int) -> dict:
    client = Client(port)
    started = time.monotonic()
    sent = refused = 0
    try:
        while sent < BURST_REQUESTS and time.monotonic() - started < BURST_SECONDS:
            sent += 1
            status = client.request("GET", "/api/v1/projects")[0]
            if status is None:
                break  # an unanswered request already fails the burst: do not wait for the others
            refused += status == 401
    finally:
        client.close()
    return {"sent": sent, "refused": refused, "seconds": round(time.monotonic() - started, 3)}


# --- Commands of the shell script -------------------------------------------------------------------------------

def _write_json(path: Path, value) -> None:
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def _observation(path: Path) -> str | None:
    """An observation of the script, or None: a missing one becomes a named refusal of the check that needs it."""
    try:
        return path.read_text(encoding="utf-8")
    except (OSError, UnicodeDecodeError):
        return None


def _json_observation(path: Path):
    try:
        return json.loads(_observation(path) or "")
    except ValueError:
        return {}


def probe(options) -> int:
    token = session_token(sys.stdin.read(), options.port)
    if token is None:
        print("the address of the session is not in the journal of the container", file=sys.stderr)
        return 1
    observed = {"reads": observe_reads(options.port, token), "refusals": observe_refusals(options.port, token)}
    _write_json(options.work / "reads.json", observed)
    return 0


def index_location(options) -> int:
    problem = location(_observation(options.work / "postgres-documents.txt"),
                       _observation(options.work / "local-index-files.txt"))["storage.postgresql"]
    if problem is not None:
        print(f"storage.postgresql: {problem}", file=sys.stderr)
    return int(problem is not None)


def judge(options) -> int:
    journal = sys.stdin.read()
    secrets = {SESSION_TOKEN: session_token(journal, options.port),
               DATABASE_PASSWORD: (_observation(options.password_file) or "").strip()}
    explorer = field(_json_observation(options.work / "explorer-container.json"), 0)
    postgres = field(_json_observation(options.work / "postgres-container.json"), 0)
    observed = _json_observation(options.work / "reads.json")
    answers = field(observed, "reads")
    results = {
        **reads(answers),
        **storage(field(answers, "documents", "total"), _observation(options.work / "postgres-documents.txt"),
                  _observation(options.work / "local-index-files.txt")),
        **refusals(field(observed, "refusals")),
        **burst(_json_observation(options.work / "burst.json"),
                parsed_count(_observation(options.work / "refused-before.txt")),
                parsed_count(_observation(options.work / "refused-after.txt"))),
        **explorer_exposure(explorer, options.port),
        **postgres_exposure(postgres),
    }
    _write_json(options.evidence / "explorer-inspect.json",
                {"minos-explorer": reduced_description(explorer), "minos-postgres": reduced_description(postgres)})
    (options.evidence / "explorer.log").write_text(redacted(journal, secrets), encoding="utf-8")

    # The report is written before the search, so that the search covers it, then with the result of the search.
    report = options.evidence / "explorer-checks.json"
    _write_report(report, results)
    results.update(evidence(options.evidence, secrets))
    for path in files_with_secrets(options.evidence, secrets):
        path.unlink()  # the workflow uploads the evidence of a failure too
    # A refused value is quoted by its problem: the report and the output repeat it without the secrets.
    results = {name: None if problem is None else redacted(problem, secrets) for name, problem in results.items()}
    _write_report(report, results)

    failed = {name: problem for name, problem in results.items() if problem is not None}
    for name, problem in failed.items():
        print(f"{name}: {problem}", file=sys.stderr)
    if failed:
        return 1
    print(f"minos-explorer: {len(results)} checks passed")
    return 0


def _write_report(path: Path, results: Results) -> None:
    _write_json(path, {
        "result": "PASS" if all(problem is None for problem in results.values()) else "FAIL",
        "checks": [{"name": name, "result": "PASS" if problem is None else "FAIL", "problem": problem}
                   for name, problem in results.items()]})


def keep_log(options) -> int:
    password = (_observation(options.password_file) or "").strip()
    if not password:
        print("the journal is not kept: the password to remove from it could not be read", file=sys.stderr)
        return 1
    options.output.write_text(redacted(sys.stdin.read(), {DATABASE_PASSWORD: password}), encoding="utf-8")
    return 0


def free_port(options) -> int:
    with socket.create_server((LOOPBACK, 0)) as server:
        print(server.getsockname()[1])
    return 0


def main(arguments: list | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)

    def command(name: str, action, *names: str) -> None:
        added = commands.add_parser(name)
        added.set_defaults(action=action)
        for option in names:
            added.add_argument("--" + option, required=True, type=int if option == "port" else Path)

    command("free-port", free_port)
    command("has-address", lambda options: int(session_token(sys.stdin.read(), options.port) is None), "port")
    command("index-location", index_location, "work")
    command("probe", probe, "port", "work")
    command("burst", lambda options: _write_json(options.work / "burst.json", observe_burst(options.port)) or 0,
            "port", "work")
    command("count-refused", lambda options: print(refused_token_lines(sys.stdin.read())) or 0)
    command("judge", judge, "port", "work", "evidence", "password-file")
    command("keep-log", keep_log, "output", "password-file")
    options = parser.parse_args(arguments)
    return options.action(options)


if __name__ == "__main__":
    sys.exit(main())
