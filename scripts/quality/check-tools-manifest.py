#!/usr/bin/env python3
"""Fail when the tools MINOS ships are described more than once, or described differently.

The single description is the packaged catalogue
``minos-provider-scip/src/main/resources/com/minos/adapter/scip/runtime/embedded-tools.json``: for every
tool, its version, its pinned artifact (URL, SHA-256, size, license) and whether the Windows distribution
embeds it. Three consumers read it and one gate checks all of them:

* the Java runtime managers (they read it at run time; no 64-hex SHA-256 or 40-hex commit may be
  written in ``minos-provider-scip/src/main/java``);
* ``docker/Dockerfile.mcp.release`` (its ``ARG`` lines must carry exactly the catalogue values;
  ``scripts/release/sync-tools-manifest.py --write`` rewrites them; no other SHA-256 may appear; the
  toolchain versions of its provider inventory are read from the installed binaries, never typed);
* the Windows distribution build (``scripts/release/build-embedded-tools.py``, called by
  ``build-windows-distribution.ps1``; neither may carry a list or a hash of its own).

Every SHA-256 ``ARG`` the catalogue gives the image (key ``sha256`` of ``dockerArgs``) is checked before its archive
is used: exactly one ``RUN`` instruction consumes it; that instruction starts with ``set -e`` (``-eux`` and the like)
and holds no ``|| true``, ``|| :``, ``set +e``, ``set +o errexit`` nor ``trap``; it holds once the line
``printf '%s  %s\\n' "${ARG}" <file> | sha256sum -c -``, with no ``||`` after it; ``<file>`` is written by a
``curl -o`` (``-Lo``, ``-fsSLo``) of that instruction, under the same text, double quotes aside; and no command before
that line names ``<file>``, nor its base name (the last segment, a shell variable included, ``${x}`` and ``$x``
alike) unless a ``/`` precedes it, as at the end of a download URL; only ``curl`` that writes it and ``rm -f`` that
removes it may. That instruction holds no shell glob (``*``, ``?``, ``[...]``) outside quotes, before or after the
check: a glob would name a file the check did not read. The list of ``ARG`` comes from the catalogue, so a tool added to
it is covered.

The jars Coursier resolves for the image come from no ``curl``: their ``ARG`` (key ``classpathSha256`` of the
``dockerArgs`` of a provider) pins the SHA-256 of the sorted ``<sha256>  <jar name>`` lines. The same rules hold for it,
except that ``<file>`` is written by one command, ``xargs sha256sum`` over the list ``cs fetch ... > <list>`` wrote, and
named before the check by no other than ``cat <file>``, which shows the jars of a mismatch; that no other command names
``<list>`` before the check; that ``cs fetch`` is the only call of ``cs`` before the check; that every call of ``cs``
after it carries ``--mode offline`` before any `` -- `` and is no ``cs fetch``; and that no other ``RUN`` instruction
calls a ``cs`` subcommand. ``cs`` is seen under any path and behind options without a separate value. Not seen: ``cs``
behind a variable or another name, a jar read straight from the Coursier cache, and another downloader.

The shell is read in the forms the Dockerfile uses, and another form is refused rather than understood: a command
starts with ``curl``, ``if curl`` or ``rm -f`` (not ``until curl`` or ``VAR=x curl``), the output option is a short
``-o`` (not ``--output``), single quotes are part of the name, and a ``;`` ends a command even between quotes. What
this does not prove: that the checked file is the one used on disk. Not seen: a use of the base name behind a ``/``
(``./<name>`` or ``"$dir"/<name>`` when the check reads a path with a directory), or chained to ``curl`` or ``rm -f``
with ``&&``, ``||`` or ``|``; a file picked by another program (``find``, a directory given to a tool); nor that the
image builds (the Docker qualification does).

``ScipIndexerCatalog`` keeps the provider versions the product advertises: the catalogue must say the same.

With ``--distribution <dir>`` the gate also checks a built distribution: ``tools/TOOLS-MANIFEST.json``
lists exactly the components the catalogue marks as embedded for that platform, every listed file is
present with the recorded size and SHA-256 (a pinned artifact must carry the catalogue's hash), nothing
else is shipped under ``tools/``, and the SBOM and the notices name every embedded component.

Self-test: scripts/quality/test_check_tools_manifest.py.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
from pathlib import Path

DEFAULT_ROOT = Path(__file__).resolve().parents[2]
CATALOG = Path("minos-provider-scip/src/main/resources/com/minos/adapter/scip/runtime/embedded-tools.json")
DOCKERFILE = Path("docker/Dockerfile.mcp.release")
PROVIDER_CATALOG = Path("minos-provider-scip/src/main/java/com/minos/adapter/scip/ScipIndexerCatalog.java")
MANAGER = Path("minos-provider-scip/src/main/java/com/minos/adapter/scip/runtime/install/ManagedScipProviderRuntimeManager.java")
JAVA_SOURCES = Path("minos-provider-scip/src/main/java")
BUILD_SCRIPT = Path("scripts/release/build-windows-distribution.ps1")
PAYLOAD_BUILDER = Path("scripts/release/build-embedded-tools.py")
SYNC_SCRIPT = Path("scripts/release/sync-tools-manifest.py")
MANIFEST_NAME = "TOOLS-MANIFEST.json"

NODE_RUNTIME = "nodejs"

PLATFORMS = frozenset({"windows-x64", "linux-x64", "any"})
SHA256 = re.compile(r"\b[0-9a-f]{64}\b")
COMMIT = re.compile(r"\b[0-9a-f]{40}\b")
ARG_LINE = re.compile(r"^\s*ARG\s+(?P<name>[A-Za-z_][A-Za-z0-9_]*)=(?P<value>\S*)\s*$")
# The provider inventory of the image: the fields that carry the version of a toolchain copied from a base
# image, as they are written (JSON quotes escaped or not) in the RUN instruction that produces the file.
INVENTORY_FILE = "provider-inventory.json"
INVENTORY_VERSION_FIELD = re.compile(r'\\?"(?P<field>sdk|toolchain|runtime)\\?"\s*:\s*\\?"(?P<value>[^"\\]*)\\?"')
SHELL_VARIABLE = re.compile(r"\$\{[A-Za-z_][A-Za-z0-9_]*\}|\$[A-Za-z_][A-Za-z0-9_]*")

# Provider id -> the constant or literal of ScipIndexerCatalog that carries its version.
PROVIDER_VERSION_CONSTANTS = {
    "scip-python": "SCIP_PYTHON_VERSION",
    "scip-clang": "SCIP_CLANG_VERSION",
    "scip-dotnet": "SCIP_DOTNET_VERSION",
    "scip-go": "SCIP_GO_VERSION",
    "rust-analyzer-scip": "RUST_ANALYZER_SCIP_VERSION",
}
PROVIDER_VERSION_LITERALS = ("scip-java", "scip-typescript")


def sha256_of(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as stream:
        for chunk in iter(lambda: stream.read(1024 * 1024), b""):
            digest.update(chunk)
    return digest.hexdigest()


def load_catalog(root: Path, failures: list[str]) -> dict | None:
    path = root / CATALOG
    if not path.is_file():
        failures.append(f"{CATALOG}: the tools catalogue is missing")
        return None
    try:
        catalog = json.loads(path.read_text(encoding="utf-8"))
    except json.JSONDecodeError as error:
        failures.append(f"{CATALOG}: not valid JSON ({error})")
        return None
    return catalog


def check_catalog_shape(catalog: dict, failures: list[str]) -> None:
    if catalog.get("formatVersion") != 1:
        failures.append(f"{CATALOG}: formatVersion must be 1")
    seen: set[tuple[str, str]] = set()
    payloads: set[str] = set()
    ids: set[str] = set()
    for artifact in catalog.get("artifacts", []):
        name = f"artifact {artifact.get('id')}@{artifact.get('platform')}"
        for field in ("id", "platform", "version", "format", "url", "sha256", "license"):
            if not isinstance(artifact.get(field), str) or not artifact[field].strip():
                failures.append(f"{CATALOG}: {name} lacks the text field {field}")
        if artifact.get("platform") not in PLATFORMS:
            failures.append(f"{CATALOG}: {name} has an unknown platform")
        if not re.fullmatch(r"[0-9a-f]{64}", str(artifact.get("sha256", ""))):
            failures.append(f"{CATALOG}: {name} needs a lowercase hex SHA-256")
        if not str(artifact.get("url", "")).startswith("https://"):
            failures.append(f"{CATALOG}: {name} must be downloaded over HTTPS")
        key = (str(artifact.get("id")), str(artifact.get("platform")))
        if key in seen:
            failures.append(f"{CATALOG}: {name} is described twice")
        seen.add(key)
        ids.add(str(artifact.get("id")))
        if artifact.get("embedded"):
            payload = artifact.get("payload")
            if not payload:
                failures.append(f"{CATALOG}: embedded {name} names no payload file")
            elif payload in payloads:
                failures.append(f"{CATALOG}: payload {payload} is named twice")
            else:
                payloads.add(payload)
            if int(artifact.get("sizeBytes", 0) or 0) <= 0:
                failures.append(f"{CATALOG}: embedded {name} needs its exact sizeBytes")
    for component in catalog.get("assembled", []):
        name = f"assembled {component.get('id')}@{component.get('platform')}"
        for field in ("id", "platform", "provider", "version", "recipe", "license"):
            if not isinstance(component.get(field), str) or not component[field].strip():
                failures.append(f"{CATALOG}: {name} lacks the text field {field}")
        ids.add(str(component.get("id")))
        if component.get("embedded"):
            payload = component.get("payload")
            if not payload:
                failures.append(f"{CATALOG}: embedded {name} names no payload file")
            elif payload in payloads:
                failures.append(f"{CATALOG}: payload {payload} is named twice")
            else:
                payloads.add(payload)
    for provider in catalog.get("providers", []):
        for component in provider.get("components", []):
            if component not in ids:
                failures.append(f"{CATALOG}: provider {provider.get('id')} needs the undescribed component {component}")


def check_node_runtime(catalog: dict, failures: list[str]) -> None:
    """Every platform MINOS ships runs its Node providers on the same major line: a platform left on an older
    major is the drift this guards (one of them stops receiving fixes while the other proves the provider runs
    on the newer line)."""
    described = sorted((str(artifact.get("platform")), str(artifact.get("version")))
                       for artifact in catalog.get("artifacts", []) if artifact.get("id") == NODE_RUNTIME)
    if len({version.split(".")[0] for _, version in described}) > 1:
        failures.append(f"{CATALOG}: the Node runtime must be of the same major version on every platform ("
                        + ", ".join(f"{platform} is {version}" for platform, version in described) + ")")


def check_classpath_locks(root: Path, catalog: dict, failures: list[str]) -> None:
    """A coursier-fetch component names its lock; the lock pins the same coordinate and version, every jar of the
    resolved classpath by name, size and SHA-256, and the artifact itself. A version changed without a regenerated
    lock is the drift this guards (the installation on a user's machine verifies against this file)."""
    for component in catalog.get("assembled", []):
        if component.get("recipe") != "coursier-fetch":
            continue
        name = f"assembled {component.get('id')}@{component.get('platform')}"
        lock_name = component.get("lock")
        if not isinstance(lock_name, str) or not lock_name.strip():
            failures.append(f"{CATALOG}: {name} must name its lock file")
            continue
        path = root / CATALOG.parent / lock_name
        try:
            lock = json.loads(path.read_text(encoding="utf-8"))
        except (OSError, ValueError):
            failures.append(f"{CATALOG.parent / lock_name}: the lock of {name} is missing or unreadable")
            continue
        coordinate = str(component.get("coordinate", ""))
        if lock.get("coordinate") != coordinate or lock.get("version") != component.get("version"):
            failures.append(f"{CATALOG.parent / lock_name}: coordinate and version must be those of {name} "
                            f"({coordinate}); regenerate the lock")
        jars = lock.get("jars")
        if not isinstance(jars, list) or not jars:
            failures.append(f"{CATALOG.parent / lock_name}: the lock lists no jar")
            continue
        names: set[str] = set()
        for jar in jars:
            jar_name = jar.get("name") if isinstance(jar, dict) else None
            if (not isinstance(jar_name, str) or not jar_name.endswith(".jar") or jar_name in names
                    or not re.fullmatch(r"[0-9a-f]{64}", str(jar.get("sha256", "")))
                    or not isinstance(jar.get("size"), int) or jar["size"] <= 0):
                failures.append(f"{CATALOG.parent / lock_name}: malformed or duplicated jar entry {jar_name!r}")
                continue
            names.add(jar_name)
        artifact = coordinate.split(":")[1] if coordinate.count(":") == 2 else ""
        if f"{artifact}-{component.get('version')}.jar" not in names:
            failures.append(f"{CATALOG.parent / lock_name}: the lock does not pin the {coordinate} jar itself")
        check_forced_versions(CATALOG.parent / lock_name, lock, coordinate, names, failures)


FORCED_MODULE = re.compile(r"[^\s:]+:[^\s:]+")


def check_forced_versions(lock_path: Path, lock: dict, coordinate: str, names: set[str], failures: list[str]) -> None:
    """A forced version (ADR BE-0065) corrects one transitive dependency for one advisory: the module is
    ``organisation:name``, forced once, with a version, an advisory and a reason, its jar is pinned by the lock, and
    it is never the provider itself. Absent or empty: nothing is forced."""
    forced = lock.get("forcedVersions", [])
    if not isinstance(forced, list):
        failures.append(f"{lock_path}: forcedVersions must be a list")
        return
    provider = ":".join(coordinate.split(":")[:2])
    seen: set[str] = set()
    for entry in forced:
        if not isinstance(entry, dict):
            failures.append(f"{lock_path}: forced version {entry!r} must be an object")
            continue
        module = entry.get("module")
        fields = [entry.get(field) for field in ("version", "advisory", "reason")]
        if (not isinstance(module, str) or FORCED_MODULE.fullmatch(module) is None
                or not all(isinstance(value, str) and value.strip() for value in fields)):
            failures.append(f"{lock_path}: forced version {module!r} needs an organisation:name module, a version, "
                            "an advisory and a reason")
            continue
        if module in seen:
            failures.append(f"{lock_path}: the module {module} is forced twice")
            continue
        seen.add(module)
        if module == provider:
            failures.append(f"{lock_path}: the lock cannot force {module} itself, only a dependency of it")
            continue
        jar = f"{module.split(':')[1]}-{entry['version'].strip()}.jar"
        if jar not in names:
            failures.append(f"{lock_path}: the lock does not pin {jar}, the jar of the forced module {module}")


def java_constant(source: str, name: str) -> str | None:
    match = re.search(rf'\b{re.escape(name)}\s*=\s*"([^"]+)"', source)
    return match.group(1) if match else None


def check_provider_versions(root: Path, catalog: dict, failures: list[str]) -> None:
    path = root / PROVIDER_CATALOG
    if not path.is_file():
        failures.append(f"{PROVIDER_CATALOG}: the provider catalogue is missing")
        return
    source = path.read_text(encoding="utf-8")
    expected: dict[str, str | None] = {}
    for provider_id, constant in PROVIDER_VERSION_CONSTANTS.items():
        expected[provider_id] = java_constant(source, constant)
    for provider_id in PROVIDER_VERSION_LITERALS:
        match = re.search(rf'new IndexerDescriptor\(\s*"{re.escape(provider_id)}",\s*"([^"]+)"', source)
        expected[provider_id] = match.group(1) if match else None
    described = {provider["id"]: provider for provider in catalog.get("providers", [])}
    for provider_id, version in expected.items():
        if version is None:
            failures.append(f"{PROVIDER_CATALOG}: cannot read the version of {provider_id}")
        elif provider_id not in described:
            failures.append(f"{CATALOG}: provider {provider_id} (version {version}) is not described")
        elif described[provider_id].get("version") != version:
            failures.append(
                f"{CATALOG}: provider {provider_id} is {described[provider_id].get('version')} "
                f"but ScipIndexerCatalog says {version}")
    for provider_id in described:
        if provider_id not in expected:
            failures.append(f"{CATALOG}: provider {provider_id} is not a provider of ScipIndexerCatalog")
    manager = root / MANAGER
    if manager.is_file():
        text = manager.read_text(encoding="utf-8")
        for provider_id, constant in (("scip-java", "SCIP_JAVA_VERSION"), ("scip-typescript", "SCIP_TYPESCRIPT_VERSION")):
            value = java_constant(text, constant)
            if provider_id in described and value != described[provider_id].get("version"):
                failures.append(f"{MANAGER}: {constant} is {value} but the tools catalogue says "
                                f"{described[provider_id].get('version')}")
    rust = next((a for a in catalog.get("artifacts", []) if a.get("id") == "rust-analyzer"), None)
    release = java_constant(source, "RUST_ANALYZER_SCIP_RELEASE")
    if rust is not None and release is not None and rust.get("version") != release:
        failures.append(f"{CATALOG}: rust-analyzer release is {rust.get('version')} but ScipIndexerCatalog says {release}")


def expected_docker_args(catalog: dict) -> dict[str, tuple[str, str]]:
    """ARG name -> (value, where it comes from) for everything the catalogue says the image carries."""
    expected: dict[str, tuple[str, str]] = {}
    conflicts: list[str] = []

    def put(name: str, value: str, origin: str) -> None:
        if name in expected and expected[name][0] != value:
            conflicts.append(f"{name}: {expected[name][1]} says {expected[name][0]} but {origin} says {value}")
        expected.setdefault(name, (value, origin))

    for provider in catalog.get("providers", []):
        for kind, name in (provider.get("dockerArgs") or {}).items():
            put(name, provider["version" if kind == "version" else kind], f"provider {provider['id']}")
    for artifact in catalog.get("artifacts", []):
        for kind, name in (artifact.get("dockerArgs") or {}).items():
            put(name, artifact["version" if kind == "version" else kind], f"artifact {artifact['id']}@{artifact['platform']}")
    if conflicts:
        raise ValueError("; ".join(conflicts))
    return expected


def check_dockerfile(root: Path, catalog: dict, failures: list[str]) -> None:
    path = root / DOCKERFILE
    if not path.is_file():
        failures.append(f"{DOCKERFILE}: the release Dockerfile is missing")
        return
    try:
        expected = expected_docker_args(catalog)
    except ValueError as error:
        failures.append(f"{CATALOG}: inconsistent Dockerfile ARG mapping ({error})")
        return
    actual: dict[str, tuple[str, int]] = {}
    lines = path.read_text(encoding="utf-8").splitlines()
    for number, line in enumerate(lines, start=1):
        match = ARG_LINE.match(line)
        if match:
            actual[match.group("name")] = (match.group("value"), number)
    for name, (value, origin) in sorted(expected.items()):
        if name not in actual:
            failures.append(f"{DOCKERFILE}: ARG {name} is missing (the catalogue, {origin}, says {value})")
        elif actual[name][0] != value:
            failures.append(f"{DOCKERFILE}:{actual[name][1]}: ARG {name} is {actual[name][0]} "
                            f"but the catalogue ({origin}) says {value}")
    mapped_hashes = {value for value, _ in expected.values() if SHA256.fullmatch(value)}
    for name, (value, number) in sorted(actual.items(), key=lambda item: item[1][1]):
        if name.endswith("_SHA256") and name not in expected:
            failures.append(f"{DOCKERFILE}:{number}: ARG {name} pins a hash the catalogue does not describe")
    for number, line in enumerate(lines, start=1):
        stripped = line.strip()
        if stripped.startswith("#") or stripped.upper().startswith("FROM ") or ARG_LINE.match(line):
            continue
        for found in SHA256.findall(line):
            if found not in mapped_hashes:
                failures.append(f"{DOCKERFILE}:{number}: a SHA-256 is written here instead of coming from an ARG of the catalogue")


def dockerfile_instructions(lines: list[str]) -> list[list[tuple[int, str]]]:
    """The instructions of a Dockerfile, each as its numbered physical lines (a trailing backslash continues one)."""
    instructions: list[list[tuple[int, str]]] = []
    current: list[tuple[int, str]] = []
    for number, line in enumerate(lines, start=1):
        current.append((number, line))
        if not line.rstrip().endswith("\\"):
            instructions.append(current)
            current = []
    if current:
        instructions.append(current)
    return instructions


SET_ERREXIT = re.compile(r"^\s*RUN\s+set\s+-(?P<options>[A-Za-z]+)\b")
DISARMING = (
    (re.compile(r"\|\|\s*(?:true|:)(?=[\s;]|$)"), "|| true"),
    (re.compile(r"\bset\s+\+[A-Za-z]*e"), "set +e"),
    (re.compile(r"\bset\b[^;&|]*?\s\+[A-Za-z]*o\s+errexit\b"), "set +o errexit"),
    (re.compile(r"\btrap\b"), "trap"),
)
COMMAND_START = re.compile(r"^(?:if\s+)?(?P<command>curl\b|rm\s+-f\b)")
OPENING_KEYWORDS = ("do", "then", "else")
BRACED_VARIABLE = re.compile(r"\$\{(?P<name>[A-Za-z_][A-Za-z0-9_]*)\}")
SHELL_OPERATOR = re.compile(r"&&|\|\|?")
QUOTED = re.compile(r"""\\.|"(?:\\.|[^"\\])*"|'[^']*'""")
SHELL_GLOB = re.compile(r"(?<!\$)[*?]|\[(?=[^\s\]])")
CURL_COMMAND = re.compile(r"^(?:RUN\s+)?(?:if\s+)?curl\s")
CURL_OUTPUT = re.compile(r"\s-[A-Za-z]*o\s+(?P<target>(?:\"[^\"]*\"|[^\s\"])+)")
CLASSPATH_DIGEST = "classpathSha256"
COURSIER_COMMAND = re.compile(r"(?<![\w.-])cs(?:\s+-\S+)*\s+(?P<command>[a-z][a-z-]*)(?![\w./-])")
OFFLINE_MODE = re.compile(r"\s--mode\s+offline(?![\w-])")
FETCH_LIST = re.compile(r"^(?:if\s+)?cs\s+fetch\s[^|&<>]*>\s*(?P<list>\"[^\"]*\"|[^\s\";|&]+)$")
HASHED_LIST = re.compile(r"^xargs\s+sha256sum\s+<\s*(?P<list>\"[^\"]*\"|[^\s\";|&]+)")


def archive_check(name: str) -> re.Pattern[str]:
    """The only accepted check of the archive pinned by ``name``; the last command of a chain may end without ``\\``."""
    return re.compile(r"^\s*printf '%s  %s\\n' \"\$\{" + re.escape(name)
                      + r"\}\" (?P<file>\"[^\"]+\"|\S+) \| sha256sum -c -;?\s*\\?\s*$")


def shell_commands(lines: list[tuple[int, str]]) -> list[tuple[int, str]]:
    """(first line, text) of each shell command of a RUN instruction: ``;`` ends one, ``\\`` alone continues it."""
    commands: list[tuple[int, str]] = []
    continued = False
    for number, line in lines:
        body = line.rstrip()
        body = body[:-1] if body.endswith("\\") else body
        if body.lstrip().startswith("#"):
            continue
        pieces = body.split(";")
        for index, piece in enumerate(pieces):
            text = piece.strip()
            if index == 0 and continued and commands:
                commands[-1] = (commands[-1][0], f"{commands[-1][1]} {text}".strip())
            elif text:
                commands.append((number, text))
        tail = pieces[-1].strip()
        continued = bool(tail) and tail.split()[-1] not in OPENING_KEYWORDS
    return commands


def names(text: str, token: str) -> bool:
    """Whether ``text`` names the file ``token`` (a path or a shell variable), not a longer name that starts like it."""
    return re.search(re.escape(token) + r"(?![A-Za-z0-9_])", text) is not None


def names_base_name(text: str, token: str) -> bool:
    """Whether ``text`` names the file ``token`` by its base name alone, as after ``cd``.

    The base name preceded by a ``/`` is another path, or the end of a download URL, and does not count. A literal
    name is a whole word: ``mycs.gz`` and ``cs.gz.sig`` are other files than ``cs.gz``. A variable starts at its ``$``.
    """
    plain_text, plain_token = (BRACED_VARIABLE.sub(r"$\g<name>", value) for value in (text, token))
    base = plain_token.rsplit("/", 1)[-1]
    if not base:
        return False
    if base.startswith("$"):
        before, after = r"(?<!/)", r"(?![A-Za-z0-9_])"
    else:
        before, after = r"(?<![A-Za-z0-9_./-])", r"(?![A-Za-z0-9_-]|\.[A-Za-z0-9_])"
    return re.search(before + re.escape(base) + after, plain_text) is not None


def curl_targets(code: list[tuple[int, str]]) -> set[str]:
    """The files the ``curl`` commands of a RUN instruction write through ``-o``, quotes removed."""
    targets: set[str] = set()
    for _number, command in shell_commands(code):
        for part in SHELL_OPERATOR.split(command):
            if CURL_COMMAND.match(part.strip()):
                targets.update(match.group("target").strip('"') for match in CURL_OUTPUT.finditer(part))
    return targets


def check_archive_checks(root: Path, catalog: dict, failures: list[str]) -> int:
    """Every SHA-256 ARG of the catalogue is checked, fail-closed, before its archive is used; returns how many are."""
    path = root / DOCKERFILE
    if not path.is_file():
        return 0  # check_dockerfile reports the missing file
    try:
        expected = expected_docker_args(catalog)
    except ValueError:
        return 0  # check_dockerfile reports the inconsistent mapping
    hash_args = sorted(name for name, (value, _origin) in expected.items() if SHA256.fullmatch(value))
    lines = path.read_text(encoding="utf-8").splitlines()
    declared = {match.group("name"): number for number, match in
                ((number, ARG_LINE.match(line)) for number, line in enumerate(lines, start=1)) if match}
    runs = [instruction for instruction in dockerfile_instructions(lines)
            if instruction[0][1].lstrip().upper().startswith("RUN ")]
    verified = 0
    for name in hash_args:
        consumer = single_consumer(name, runs, declared.get(name, 0), failures)
        if consumer is not None and archive_check_failures(name, consumer, origin_rules(name, catalog), failures):
            verified += 1
    coursier_elsewhere_failures(catalog, runs, failures)
    return verified


def resolved_args(catalog: dict) -> set[str]:
    """The ARG that pin jars resolved by Coursier."""
    return {provider["dockerArgs"][CLASSPATH_DIGEST] for provider in catalog.get("providers", [])
            if CLASSPATH_DIGEST in (provider.get("dockerArgs") or {})}


def origin_rules(name: str, catalog: dict):
    """The rules proper to the way the file checked by ARG ``name`` is obtained: resolved by Coursier, or downloaded."""
    return classpath_failures if name in resolved_args(catalog) else download_failures


def single_consumer(name: str, runs: list[list[tuple[int, str]]], declared_at: int,
                    failures: list[str]) -> list[tuple[int, str]] | None:
    """The one RUN instruction that consumes ARG ``name``; none (with a failure) when no or several RUN consume it."""
    reference = re.compile(r"\$\{?" + re.escape(name) + r"(?![A-Za-z0-9_])")
    consumers = [run for run in runs if any(reference.search(line) for _number, line in run)]
    if not consumers:
        failures.append(f"{DOCKERFILE.as_posix()}:{declared_at}: ARG {name} is consumed by no RUN instruction: the "
                        "archive it pins is never verified")
        return None
    if len(consumers) > 1:
        numbers = ", ".join(str(run[0][0]) for run in consumers)
        failures.append(f"{DOCKERFILE.as_posix()}:{consumers[1][0][0]}: ARG {name} is consumed by {len(consumers)} "
                        f"RUN instructions (lines {numbers}); verify it in exactly one")
        return None
    return consumers[0]


def archive_check_failures(name: str, run: list[tuple[int, str]], origin_failures, failures: list[str]) -> bool:
    """Whether the RUN instruction that consumes ``name`` checks its archive fail-closed before any use;
    ``origin_failures`` holds the rules proper to the way the checked file is obtained."""
    before = len(failures)
    first = run[0][0]
    options = SET_ERREXIT.match(run[0][1])
    if not options or "e" not in options.group("options"):
        failures.append(f"{DOCKERFILE.as_posix()}:{first}: the RUN instruction that verifies ARG {name} does not start with "
                        "`set -e`: a failed check would not stop it")
    code = [(number, line) for number, line in run if not line.lstrip().startswith("#")]
    if disarming_failures(name, code, failures):
        return False
    pattern = archive_check(name)
    checks = [(number, pattern.match(line).group("file")) for number, line in code if pattern.match(line)]
    if len(checks) != 1:
        failures.append(f"{DOCKERFILE.as_posix()}:{first}: ARG {name} is checked {len(checks)} times in the form "
                        f"`printf '%s  %s\\n' \"${{{name}}}\" <file> | sha256sum -c -`; expected exactly once")
        return False
    glob_failures(name, code, failures)
    origin_failures(name, code, checks[0], failures)
    return len(failures) == before


def download_failures(name: str, code: list[tuple[int, str]], check: tuple[int, str], failures: list[str]) -> None:
    """The rules of an archive ``curl`` downloads."""
    downloaded_file_failures(name, code, check, failures)
    use_before_check_failures(name, code, check, failures)


def coursier_calls(command: str) -> list[tuple[str, bool]]:
    """(subcommand, offline) of each call of Coursier in a shell command; what follows `` -- `` goes to the application."""
    calls = []
    for part in SHELL_OPERATOR.split(command):
        own = part.split(" -- ", 1)[0]
        calls += [(match.group("command"), OFFLINE_MODE.search(own) is not None) for match in COURSIER_COMMAND.finditer(own)]
    return calls


def classpath_failures(name: str, code: list[tuple[int, str]], check: tuple[int, str], failures: list[str]) -> None:
    """The rules of the jars Coursier resolves: hashed from the fetched list, not used before the check, and nothing
    downloaded after it."""
    check_line, file = check
    where = DOCKERFILE.as_posix()
    commands = shell_commands(code)
    before = [(number, command) for number, command in commands if number < check_line]
    token = file.strip('"')
    fetched = {match.group("list").strip('"') for _number, command in before
               for match in [FETCH_LIST.match(command)] if match}
    writers = [command for _number, command in before if names(command, token) and command != f"cat {token}"]
    hashed = HASHED_LIST.match(writers[0]) if len(writers) == 1 else None
    if hashed is None or hashed.group("list").strip('"') not in fetched:
        failures.append(f"{where}:{check_line}: the file read by the check of ARG {name} is not written from the SHA-256 "
                        "of the jars `cs fetch` listed")
    for number, command in before:
        for listed in sorted(fetched):
            if names(command, listed) and not FETCH_LIST.match(command) and not HASHED_LIST.match(command) \
                    and not coursier_calls(command):
                failures.append(f"{where}:{number}: {listed} is used before the check of ARG {name} (only `cs fetch` may "
                                "write it and `xargs sha256sum` read it)")
    for number, command in commands:
        for coursier, offline in coursier_calls(command):
            if number < check_line and coursier != "fetch":
                failures.append(f"{where}:{number}: `cs {coursier}` runs before the check of ARG {name}")
            elif number > check_line and (coursier == "fetch" or not offline):
                failures.append(f"{where}:{number}: `cs {coursier}` after the check of ARG {name} may download jars it "
                                "did not read; use `--mode offline`")


def coursier_elsewhere_failures(catalog: dict, runs: list[list[tuple[int, str]]], failures: list[str]) -> None:
    """Reports a call of Coursier in a RUN instruction that checks no resolved jars: nothing verifies what it downloads."""
    resolved = resolved_args(catalog)
    if not resolved:
        return
    for run in runs:
        if any(f"${{{name}}}" in line for name in resolved for _number, line in run):
            continue
        for number, command in shell_commands(run):
            for coursier, _offline in coursier_calls(command):
                failures.append(f"{DOCKERFILE.as_posix()}:{number}: `cs {coursier}` runs outside the RUN instruction that "
                                f"checks ARG {', '.join(sorted(resolved))}")


def disarming_failures(name: str, code: list[tuple[int, str]], failures: list[str]) -> bool:
    """Reports what disarms the check of ``name``; returns whether its ``sha256sum`` line is followed by ``||``."""
    neutralised = False
    for number, line in code:
        disarmed = [label for pattern, label in DISARMING if pattern.search(line)]
        for label in disarmed:
            failures.append(f"{DOCKERFILE.as_posix()}:{number}: the RUN instruction that verifies ARG {name} disarms "
                            f"its check (`{label}`)")
        followed = "sha256sum" in line and f"${{{name}}}" in line and "||" in line
        if followed and not disarmed:
            failures.append(f"{DOCKERFILE.as_posix()}:{number}: the check of ARG {name} is followed by `||`: a "
                            "mismatch would not fail")
        neutralised = neutralised or followed
    return neutralised


def glob_failures(name: str, code: list[tuple[int, str]], failures: list[str]) -> None:
    """Reports a shell glob in the RUN instruction of ``name``: the file it expands to is not the checked one."""
    for number, line in code:
        if SHELL_GLOB.search(QUOTED.sub(" ", line)):
            failures.append(f"{DOCKERFILE.as_posix()}:{number}: the RUN instruction that verifies ARG {name} holds a "
                            "shell glob: name the checked file")


def downloaded_file_failures(name: str, code: list[tuple[int, str]], check: tuple[int, str],
                             failures: list[str]) -> None:
    """Reports a check of ``name`` that reads a file no ``curl`` of its RUN instruction writes."""
    check_line, file = check
    token = file.strip('"')
    if token not in curl_targets(code):
        failures.append(f"{DOCKERFILE.as_posix()}:{check_line}: the check of ARG {name} reads {token}, which no "
                        "`curl -o` of this RUN instruction writes")


def use_before_check_failures(name: str, code: list[tuple[int, str]], check: tuple[int, str],
                              failures: list[str]) -> None:
    """Reports each command before the check of ``name`` that uses its file, other than curl and rm -f."""
    check_line, file = check
    token = file.strip('"')
    for number, command in shell_commands([(n, line) for n, line in code if n < check_line]):
        if (names(command, token) or names_base_name(command, token)) and not COMMAND_START.match(command):
            failures.append(f"{DOCKERFILE.as_posix()}:{number}: {token} is used before the check of ARG {name} "
                            "(only curl may write it and rm -f remove it)")


def verified_archives(root: Path) -> int:
    """How many catalogued archives the release Dockerfile verifies fail-closed (shown by the success line)."""
    catalog = load_catalog(root, [])
    return check_archive_checks(root, catalog, []) if catalog is not None else 0


def check_provider_inventory(root: Path, failures: list[str]) -> None:
    """The provider inventory written into the image is provenance evidence: the version of a toolchain copied
    from a base image (``sdk``, ``toolchain``, ``runtime``) is read from the installed binary into a shell
    variable. A version typed in the Dockerfile stays behind at the next bump of the ``FROM`` line."""
    path = root / DOCKERFILE
    if not path.is_file():
        return  # check_dockerfile reports the missing file
    blocks = [instruction for instruction in dockerfile_instructions(path.read_text(encoding="utf-8").splitlines())
              if instruction[0][1].lstrip().upper().startswith("RUN ")
              and any(INVENTORY_FILE in line for _, line in instruction)]
    if not blocks:
        failures.append(f"{DOCKERFILE}: no RUN instruction writes {INVENTORY_FILE}")
    for instruction in blocks:
        for number, line in instruction:
            for match in INVENTORY_VERSION_FIELD.finditer(line):
                field, value = match.group("field"), match.group("value")
                if re.search(r"\d", SHELL_VARIABLE.sub("", value)):
                    failures.append(f"{DOCKERFILE}:{number}: the provider inventory field {field} carries the "
                                    f"literal version {value!r}; read it from the installed binary")
                elif not SHELL_VARIABLE.search(value):
                    failures.append(f"{DOCKERFILE}:{number}: the provider inventory field {field} ({value!r}) "
                                    f"does not come from a shell variable read from the installed binary")


def check_java_sources(root: Path, failures: list[str]) -> None:
    base = root / JAVA_SOURCES
    if not base.is_dir():
        return
    for path in sorted(base.rglob("*.java")):
        text = path.read_text(encoding="utf-8")
        for number, line in enumerate(text.splitlines(), start=1):
            if SHA256.search(line) or COMMIT.search(line):
                failures.append(
                    f"{path.relative_to(root).as_posix()}:{number}: a pinned SHA-256 or commit is written in Java; "
                    f"it belongs to {CATALOG.name} only")


def check_consumers(root: Path, failures: list[str]) -> None:
    build = root / BUILD_SCRIPT
    if build.is_file():
        text = build.read_text(encoding="utf-8")
        if "build-embedded-tools.py" not in text:
            failures.append(f"{BUILD_SCRIPT}: the Windows distribution build does not call build-embedded-tools.py")
        if SHA256.search(text):
            failures.append(f"{BUILD_SCRIPT}: carries a SHA-256 of its own")
    else:
        failures.append(f"{BUILD_SCRIPT}: the distribution build script is missing")
    for consumer in (PAYLOAD_BUILDER, SYNC_SCRIPT):
        path = root / consumer
        if not path.is_file():
            failures.append(f"{consumer}: is missing")
            continue
        text = path.read_text(encoding="utf-8")
        if "embedded-tools.json" not in text:
            failures.append(f"{consumer}: does not read embedded-tools.json")
        if SHA256.search(text) or COMMIT.search(text):
            failures.append(f"{consumer}: carries a hash or commit of its own")


def embedded_entries(catalog: dict, platform: str) -> dict[str, dict]:
    entries: dict[str, dict] = {}
    for artifact in catalog.get("artifacts", []):
        if artifact.get("embedded") and artifact.get("platform") in (platform, "any"):
            entries[artifact["id"]] = {"kind": "artifact", **artifact}
    for component in catalog.get("assembled", []):
        if component.get("embedded") and component.get("platform") == platform:
            entries[component["id"]] = {"kind": "assembled", **component}
    return entries


def check_distribution(distribution: Path, catalog: dict, failures: list[str], variant: str = "full") -> None:
    tools = distribution / "tools"
    if variant == "lite":
        if tools.exists():
            failures.append("tools/: the lite distribution must not ship a tools directory")
        sbom = distribution / "supply-chain" / "minos.cdx.json"
        if sbom.is_file():
            names = {component.get("name") for component in json.loads(sbom.read_text(encoding="utf-8")).get("components", [])}
            for source in embedded_entries(catalog, "windows-x64").values():
                if source["id"] in names and source["kind"] == "artifact":
                    failures.append(f"supply-chain/minos.cdx.json: the lite SBOM names the embedded tool {source['id']}")
        return
    manifest_path = tools / MANIFEST_NAME
    if not manifest_path.is_file():
        failures.append(f"tools/{MANIFEST_NAME}: missing from the distribution")
        return
    try:
        manifest = json.loads(manifest_path.read_text(encoding="utf-8"))
    except json.JSONDecodeError as error:
        failures.append(f"tools/{MANIFEST_NAME}: not valid JSON ({error})")
        return
    platform = manifest.get("platform")
    if manifest.get("formatVersion") != 1 or platform not in PLATFORMS - {"any"}:
        failures.append(f"tools/{MANIFEST_NAME}: unsupported formatVersion or platform")
        return
    expected = embedded_entries(catalog, platform)
    listed = {entry.get("id"): entry for entry in manifest.get("files", [])}
    for component_id, source in sorted(expected.items()):
        entry = listed.get(component_id)
        if entry is None:
            failures.append(f"tools/{MANIFEST_NAME}: the catalogue embeds {component_id} but the manifest does not list it")
            continue
        if entry.get("kind") != source["kind"]:
            failures.append(f"tools/{MANIFEST_NAME}: {component_id} has the kind {entry.get('kind')}, expected {source['kind']}")
        if entry.get("version") != source["version"]:
            failures.append(f"tools/{MANIFEST_NAME}: {component_id} is version {entry.get('version')}, "
                            f"the catalogue says {source['version']}")
        if entry.get("path") != source["payload"]:
            failures.append(f"tools/{MANIFEST_NAME}: {component_id} is shipped as {entry.get('path')}, "
                            f"the catalogue says {source['payload']}")
        if entry.get("license") != source["license"]:
            failures.append(f"tools/{MANIFEST_NAME}: {component_id} license differs from the catalogue")
        file = tools / source["payload"]
        if not file.is_file():
            failures.append(f"tools/{source['payload']}: listed by the catalogue but absent from the distribution")
            continue
        actual_hash = sha256_of(file)
        actual_size = file.stat().st_size
        if source["kind"] == "artifact":
            if actual_hash != source["sha256"]:
                failures.append(f"tools/{source['payload']}: SHA-256 {actual_hash} is not the pinned {source['sha256']}")
            if actual_size != source.get("sizeBytes"):
                failures.append(f"tools/{source['payload']}: size {actual_size} is not the pinned {source.get('sizeBytes')}")
        if entry.get("sha256") != actual_hash or entry.get("sizeBytes") != actual_size:
            failures.append(f"tools/{MANIFEST_NAME}: {component_id} does not match the file it lists")
    for component_id in sorted(set(listed) - set(expected)):
        failures.append(f"tools/{MANIFEST_NAME}: lists {component_id}, which the catalogue does not embed for {platform}")
    shipped = {path.relative_to(tools).as_posix() for path in tools.rglob("*") if path.is_file()}
    declared = {source["payload"] for source in expected.values()} | {MANIFEST_NAME}
    for extra in sorted(shipped - declared):
        failures.append(f"tools/{extra}: shipped but described by neither the catalogue nor the manifest")
    check_distribution_evidence(distribution, expected, failures)


def check_distribution_evidence(distribution: Path, expected: dict[str, dict], failures: list[str]) -> None:
    sbom_path = distribution / "supply-chain" / "minos.cdx.json"
    notices_path = distribution / "supply-chain" / "THIRD-PARTY-NOTICES.txt"
    if sbom_path.is_file():
        sbom = json.loads(sbom_path.read_text(encoding="utf-8"))
        names = {(component.get("name"), component.get("version")) for component in sbom.get("components", [])}
        for component_id, source in sorted(expected.items()):
            if (component_id, source["version"]) not in names:
                failures.append(f"supply-chain/minos.cdx.json: the embedded component {component_id} {source['version']} is not in the SBOM")
    else:
        failures.append("supply-chain/minos.cdx.json: missing from the distribution")
    if notices_path.is_file():
        notices = notices_path.read_text(encoding="utf-8")
        for component_id, source in sorted(expected.items()):
            if f"{component_id}:{source['version']}" not in notices:
                failures.append(f"supply-chain/THIRD-PARTY-NOTICES.txt: the embedded component {component_id} "
                                f"{source['version']} has no notice")
    else:
        failures.append("supply-chain/THIRD-PARTY-NOTICES.txt: missing from the distribution")


def check(root: Path, distribution: Path | None = None, variant: str = "full") -> tuple[list[str], int]:
    failures: list[str] = []
    catalog = load_catalog(root, failures)
    if catalog is None:
        return failures, 0
    check_catalog_shape(catalog, failures)
    check_node_runtime(catalog, failures)
    check_classpath_locks(root, catalog, failures)
    check_provider_versions(root, catalog, failures)
    check_dockerfile(root, catalog, failures)
    check_archive_checks(root, catalog, failures)
    check_provider_inventory(root, failures)
    check_java_sources(root, failures)
    check_consumers(root, failures)
    if distribution is not None:
        check_distribution(distribution, catalog, failures, variant)
    return failures, len(catalog.get("artifacts", [])) + len(catalog.get("assembled", []))


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--root", type=Path, default=DEFAULT_ROOT)
    parser.add_argument("--distribution", type=Path, default=None,
                        help="a built distribution directory whose tools/ payload must match the catalogue")
    parser.add_argument("--variant", choices=("full", "lite"), default="full",
                        help="full ships tools/ and must match the catalogue; lite must ship no tools/")
    args = parser.parse_args(argv)
    failures, components = check(args.root.resolve(), args.distribution.resolve() if args.distribution else None, args.variant)
    if failures:
        for failure in failures:
            print(f"TOOLS MANIFEST FAILURE: {failure}", file=sys.stderr)
        return 1
    scope = "distribution checked" if args.distribution else "sources only"
    print(f"TOOLS MANIFEST GATE SUCCESS (components={components}, verified archives={verified_archives(args.root.resolve())}, "
          f"{scope})")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
