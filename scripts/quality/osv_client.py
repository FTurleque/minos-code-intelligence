"""Client of the OSV batch API shared by the scheduled watches of `scripts/quality`: the query, the JSON reader with
its retries, and the refusal of any unusable answer (an unreadable service is never "no advisory").

This module is not a gate: it has neither `check-` in its name nor a self-test of its own. It is exercised by the
self-tests of the scripts that import it (`check-embedded-tools-advisories.py --self-test`,
`test_check_osv_waivers.py`), with simulated answers and no network.
"""
from __future__ import annotations

import http.client
import json
import time
import urllib.error
import urllib.request
from collections.abc import Callable
from dataclasses import dataclass

OSV_BATCH = "https://api.osv.dev/v1/querybatch"
OSV_BATCH_SIZE = 500
# Far above a full answer (one identifier and one date per advisory): reached, the answer is not the expected one.
MAX_ANSWER_BYTES = 32 * 1024 * 1024
OSV_MAX_PAGES = 20
USER_AGENT = "minos-embedded-tools-advisory-watch"
TIMEOUT_SECONDS = 30
ATTEMPTS = 3
RETRY_PAUSE_SECONDS = 2

Fetch = Callable[[str, "dict | None"], object]


class ServiceUnavailable(Exception):
    """An advisory or schedule service could not be read: there is no verdict."""


@dataclass(frozen=True)
class Query:
    ecosystem: str
    name: str
    version: str


class RefusedRedirection(urllib.request.HTTPRedirectHandler):
    """The addresses are constants: an answer that points elsewhere is an HTTP error, its target is never asked."""

    def redirect_request(self, req, fp, code, msg, headers, newurl):
        return None


_OPENER = urllib.request.build_opener(RefusedRedirection)


def urlopen(request: urllib.request.Request, timeout: float):
    return _OPENER.open(request, timeout=timeout)


def fetch_json(url: str, payload: dict | None = None) -> object:
    """GET (or POST ``payload`` as JSON) and parse the JSON answer; ServiceUnavailable after ATTEMPTS failures.

    A redirection, an answer cut short and one that is not readable JSON are such failures. An answer larger than
    MAX_ANSWER_BYTES is ServiceUnavailable at once.
    """
    data = None if payload is None else json.dumps(payload).encode("utf-8")
    request = urllib.request.Request(url, data=data, headers={
        "Accept": "application/json", "Content-Type": "application/json", "User-Agent": USER_AGENT})
    last: Exception | None = None
    for attempt in range(ATTEMPTS):
        try:
            with urlopen(request, timeout=TIMEOUT_SECONDS) as response:
                content = response.read(MAX_ANSWER_BYTES + 1)
            if len(content) > MAX_ANSWER_BYTES:
                raise ServiceUnavailable(f"{url}: the answer is larger than {MAX_ANSWER_BYTES} bytes")
            return json.loads(content.decode("utf-8"))
        except (urllib.error.URLError, http.client.HTTPException, OSError, ValueError, RecursionError) as error:
            last = error
            if attempt + 1 < ATTEMPTS:
                time.sleep(RETRY_PAUSE_SECONDS)
    raise ServiceUnavailable(f"{url}: {type(last).__name__}: {last}")


def query_advisories(queries: list[Query], fetch: Fetch) -> dict[Query, list[str]]:
    """The advisory identifiers OSV knows for each query (all pages); ServiceUnavailable on any unusable answer."""
    found: dict[Query, list[str]] = {query: [] for query in queries}
    pending: list[tuple[Query, str | None]] = [(query, None) for query in queries]
    for _ in range(OSV_MAX_PAGES):
        if not pending:
            return found
        following: list[tuple[Query, str | None]] = []
        for start in range(0, len(pending), OSV_BATCH_SIZE):
            chunk = pending[start:start + OSV_BATCH_SIZE]
            body = {"queries": [
                {"package": {"ecosystem": query.ecosystem, "name": query.name}, "version": query.version,
                 **({"page_token": token} if token else {})}
                for query, token in chunk]}
            answer = fetch(OSV_BATCH, body)
            results = answer.get("results") if isinstance(answer, dict) else None
            if not isinstance(results, list) or len(results) != len(chunk):
                raise ServiceUnavailable(f"{OSV_BATCH}: the answer does not hold one result per query "
                                         f"({len(chunk)} asked)")
            for (query, _), result in zip(chunk, results):
                vulnerabilities = result.get("vulns", []) if isinstance(result, dict) else None
                if not isinstance(vulnerabilities, list):
                    raise ServiceUnavailable(f"{OSV_BATCH}: unreadable result for {query.ecosystem} {query.name}")
                for vulnerability in vulnerabilities:
                    identifier = vulnerability.get("id") if isinstance(vulnerability, dict) else None
                    if not isinstance(identifier, str) or not identifier:
                        raise ServiceUnavailable(f"{OSV_BATCH}: an advisory without an identifier for "
                                                 f"{query.ecosystem} {query.name}")
                    found[query].append(identifier)
                if result.get("next_page_token"):
                    following.append((query, result["next_page_token"]))
        pending = following
    raise ServiceUnavailable(f"{OSV_BATCH}: more than {OSV_MAX_PAGES} pages of results, the answer is not complete")
