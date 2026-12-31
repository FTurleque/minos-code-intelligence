#!/usr/bin/env python3
"""Self-test of ``check-jacoco.py``: the gate's own decision logic on synthetic reports.

The gate is the only thing standing between a renamed class and a silently shrinking coverage surface, so its
behaviour is verified here rather than assumed. ``check-jacoco.py --self-test`` loads this module and passes itself
as ``gate``: each scenario swaps the gate's scope table, runs its ``main()`` on a temporary report and reads the
JSON result. Runs without pytest so it can be invoked from any CI step. This module is not a gate.
"""
from __future__ import annotations

import contextlib
import importlib
import io
import json
import sys
import tempfile
from pathlib import Path
from types import ModuleType

sys.path.insert(0, str(Path(__file__).resolve().parent))
gate_cli = importlib.import_module("gate_cli")


def run_self_test(gate: ModuleType) -> int:
    """Runs the scenarios against ``gate`` (the loaded ``check-jacoco.py``); 0 when all of them hold."""
    report_xml = """<?xml version="1.0" encoding="UTF-8"?>
<report name="self-test">
  <class name="com/minos/selftest/Alpha">
    <counter type="LINE" covered="90" missed="10"/>
    <counter type="BRANCH" covered="80" missed="20"/>
  </class>
  <class name="com/minos/selftest/Weak">
    <counter type="LINE" covered="10" missed="90"/>
    <counter type="BRANCH" covered="10" missed="90"/>
  </class>
  <class name="com/minos/selftest/pkg/Beta">
    <counter type="LINE" covered="90" missed="10"/>
    <counter type="BRANCH" covered="80" missed="20"/>
  </class>
</report>
"""
    failures: list[str] = []
    reported: list[str] = []  # the failure lines the last run wrote

    def run(scopes: dict, *, skip: list[str] | None = None, xml: str | None = None) -> tuple[int, list[str]]:
        original = dict(gate.SCOPES)
        gate.SCOPES.clear()
        gate.SCOPES.update(scopes)
        try:
            with tempfile.TemporaryDirectory() as directory:
                report = Path(directory) / "jacoco.xml"
                report.write_text(xml if xml is not None else report_xml, encoding="utf-8")
                output = Path(directory) / "gate.json"
                argv = [sys.argv[0], str(report), "--output", str(output)]
                for name in skip or []:
                    argv += ["--skip-scope", name]
                saved_argv = sys.argv
                sys.argv = argv
                errors = io.StringIO()
                try:
                    with contextlib.redirect_stderr(errors):
                        code = gate.main()
                    reported[:] = [line[3:] for line in errors.getvalue().splitlines() if line.startswith(" - ")]
                finally:
                    sys.argv = saved_argv
                payload = json.loads(output.read_text(encoding="utf-8"))
                return code, [n for n, r in payload["scopes"].items() if r.get("status") == "FAIL"]
        finally:
            gate.SCOPES.clear()
            gate.SCOPES.update(original)

    def expect(label: str, actual, wanted) -> None:
        if actual != wanted:
            failures.append(f"{label}: expected {wanted!r}, got {actual!r}")

    live_class = {"prefixes": ("com/minos/selftest/Alpha",), "line": 0.5, "branch": 0.5}
    live_package = {"prefixes": ("com/minos/selftest/pkg/",), "line": 0.5, "branch": 0.5}

    # 1. every declared prefix valid (class prefix and package prefix) -> PASS
    code, failed = run({"class-prefix": live_class, "package-prefix": live_package})
    expect("all prefixes valid: exit", code, 0)
    expect("all prefixes valid: failures", failed, [])

    # 2. one dead prefix beside a live one -> FAIL (the regression this gate previously missed)
    code, failed = run({"mixed": {
        "prefixes": ("com/minos/selftest/Alpha", "com/minos/selftest/Removed"),
        "line": 0.5, "branch": 0.5,
    }})
    expect("dead prefix beside live: exit", code, 1)
    expect("dead prefix beside live: failures", failed, ["mixed"])

    # 3. a dead package prefix is caught the same way
    code, failed = run({"dead-package": {
        "prefixes": ("com/minos/selftest/Alpha", "com/minos/selftest/gone/"),
        "line": 0.5, "branch": 0.5,
    }})
    expect("dead package prefix: exit", code, 1)
    expect("dead package prefix: failures", failed, ["dead-package"])

    # 4. no prefix matches anything -> FAIL
    code, failed = run({"empty": {"prefixes": ("com/minos/absent/",), "line": 0.5, "branch": 0.5}})
    expect("no prefix matches: exit", code, 1)
    expect("no prefix matches: failures", failed, ["empty"])

    # 5. an unmet threshold still fails, independently of prefix validity
    code, failed = run({"threshold": {"prefixes": ("com/minos/selftest/Alpha",), "line": 0.99, "branch": 0.5}})
    expect("threshold breach: exit", code, 1)
    expect("threshold breach: failures", failed, ["threshold"])

    # 6. platform exclusion keeps SKIPPED semantics: a dead prefix in an inapplicable scope is not
    #    evaluated at all, exactly as before.
    other_platform = "windows" if gate.current_platform() != "windows" else "linux"
    code, failed = run({"platform-excluded": {
        "prefixes": ("com/minos/selftest/Removed",), "platform": other_platform, "line": 0.5, "branch": 0.5,
    }})
    expect("platform exclusion: exit", code, 0)
    expect("platform exclusion: failures", failed, [])

    # 7. explicit --skip-scope keeps SKIPPED semantics for the same case
    code, failed = run(
        {"skippable": {"prefixes": ("com/minos/selftest/Removed",), "line": 0.5, "branch": 0.5}},
        skip=["skippable"],
    )
    expect("explicit skip: exit", code, 0)
    expect("explicit skip: failures", failed, [])

    # 8. a weak live prefix cannot hide behind a strongly-covered sibling when the aggregate passes.
    code, failed = run({"prefix-floor": {
        "prefixes": ("com/minos/selftest/Alpha", "com/minos/selftest/Weak"),
        "line": 0.50,
        "branch": 0.45,
        "prefixMinimums": {
            "com/minos/selftest/Weak": {"line": 0.50, "branch": 0.50},
        },
    }})
    expect("weak live prefix: exit", code, 1)
    expect("weak live prefix: failures", failed, ["prefix-floor"])

    # 9-11. a scope that names a module reads the report where that module's POM writes it (AUD-TST-08).
    pom_template = ('<project xmlns="http://maven.apache.org/POM/4.0.0"><modelVersion>4.0.0</modelVersion>'
                    '<artifactId>{name}</artifactId>{build}</project>')

    def resolve(build: str) -> Path | str:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            (root / "minos-x").mkdir()
            (root / "minos-x" / "pom.xml").write_text(pom_template.format(name="minos-x", build=build), encoding="utf-8")
            try:
                return gate.module_report("minos-x", root)
            except ValueError as error:
                return str(error)

    redirected = ("<build><directory>${maven.multiModuleProjectDirectory}/target</directory></build>")
    expect("module redirected to the root target", resolve(redirected), Path("target/site/jacoco/jacoco.xml"))
    expect("module with its own target", resolve("<build><plugins/></build>"),
           Path("minos-x/target/site/jacoco/jacoco.xml"))
    unknown = resolve("<build><directory>/somewhere/else</directory></build>")
    expect("unrecognised build directory is refused", isinstance(unknown, str) and "minos-x" in unknown
           and "/somewhere/else" in unknown, True)

    # 12-16. floors per platform and named exclusions (AUD-TST-01).
    here = gate.current_platform()
    elsewhere = "windows" if here != "windows" else "linux"
    package = ("com/minos/selftest/",)
    code, failed = run({"per-platform": {"prefixes": package, "line": {here: 0.60, elsewhere: 0.99},
                                         "branch": {here: 0.55, elsewhere: 0.99}}})
    expect("floor of the current platform met: exit", code, 0)
    expect("floor of the current platform met: failures", failed, [])
    code, failed = run({"per-platform": {"prefixes": package, "line": {here: 0.70, elsewhere: 0.10},
                                         "branch": {here: 0.10, elsewhere: 0.10}}})
    expect("measure under the floor of the current platform: exit", code, 1)
    expect("measure under the floor of the current platform: failures", failed, ["per-platform"])
    code, failed = run({"per-platform": {"prefixes": package, "line": {elsewhere: 0.10}, "branch": {elsewhere: 0.10}}})
    expect("no floor for the current platform fails, never SKIPPED: exit", code, 1)
    expect("no floor for the current platform fails, never SKIPPED: failures", failed, ["per-platform"])
    code, failed = run({"excluding": {"prefixes": package, "exclusions": ("com/minos/selftest/Weak",),
                                      "line": 0.85, "branch": 0.75}})
    expect("named exclusion applied: exit", code, 0)
    expect("named exclusion applied: failures", failed, [])
    code, failed = run({"excluding": {"prefixes": package, "exclusions": ("com/minos/selftest/Gone",),
                                      "line": 0.10, "branch": 0.10}})
    expect("exclusion that matches no class: exit", code, 1)
    expect("exclusion that matches no class: failures", failed, ["excluding"])

    # 17-18. the zones created after the reference measure keep a named scope and their class floors (AUD-TST-01):
    #     the real table declares them, and a copy deprived of one scope is refused by name.
    expect("real table declares the new zones and their class floors", gate.missing_zone_declarations(gate.SCOPES), [])
    deprived = {name: config for name, config in gate.SCOPES.items() if name != "semantic-projection"}
    expect("table deprived of a zone scope is refused", gate.missing_zone_declarations(deprived),
           ["semantic-projection: scope not declared"])

    # 19-20. a guard class of the local HTTP surface under its own floor fails although the scope passes, and a
    #     guard class gone from the report fails as a dead prefix; the floor is the one of the real table.
    guard = "com/minos/explorer/RequestGuard"
    guard_floor = gate.SCOPES.get("explorer-surface", {}).get("prefixMinimums", {}).get(guard, {"line": 0.0, "branch": 0.0})
    explorer_xml = """<?xml version="1.0" encoding="UTF-8"?>
<report name="self-test-explorer">
  <class name="com/minos/explorer/Strong">
    <counter type="LINE" covered="990" missed="10"/>
    <counter type="BRANCH" covered="990" missed="10"/>
  </class>
  <class name="com/minos/explorer/RequestGuard">
    <counter type="LINE" covered="80" missed="20"/>
    <counter type="BRANCH" covered="80" missed="20"/>
  </class>
</report>
"""
    code, failed = run({"guard-floor": {
        "prefixes": ("com/minos/explorer/", guard), "line": 0.90, "branch": 0.90,
        "prefixMinimums": {guard: guard_floor},
    }}, xml=explorer_xml)
    expect("guard class under its floor in a passing scope: exit", code, 1)
    expect("guard class under its floor in a passing scope: failures", failed, ["guard-floor"])
    code, failed = run({"guard-absent": {
        "prefixes": ("com/minos/explorer/", "com/minos/explorer/SessionToken"), "line": 0.10, "branch": 0.10,
    }}, xml=explorer_xml)
    expect("guard class absent from the report: exit", code, 1)
    expect("guard class absent from the report: failures", failed, ["guard-absent"])

    # 21-23. the classes of the provider trust boundary keep a class floor of at least their minimum (AUD-TST-03): the
    #     real table holds, a copy whose environment filter floor is lowered is refused with the class, its floor and the
    #     minimum, and a copy deprived of one class floor is refused by name.
    expect("real table floors the trust-boundary classes", gate.trust_boundary_floor_problems(gate.SCOPES), [])
    environment = "com/minos/runtime/local/process/ProviderProcessEnvironment"
    lowered = {name: dict(config) for name, config in gate.SCOPES.items()}
    lowered["provider-execution-trust-boundary"]["prefixMinimums"] = {
        **lowered["provider-execution-trust-boundary"]["prefixMinimums"], environment: {"line": 0.70, "branch": 0.20}}
    expect("lowered environment filter floor is refused", gate.trust_boundary_floor_problems(lowered),
           [f"provider-execution-trust-boundary: {environment} branch floor 0.20 is below the minimum 0.80"])
    manager = "com/minos/adapter/scip/runtime/install/ManagedPolyglotScipRuntimeManager"
    removed = {name: dict(config) for name, config in gate.SCOPES.items()}
    removed["m24-polyglot-provider-platform"]["prefixMinimums"] = {
        clazz: floor for clazz, floor in removed["m24-polyglot-provider-platform"]["prefixMinimums"].items()
        if clazz != manager}
    expect("removed class floor is refused", gate.trust_boundary_floor_problems(removed),
           [f"m24-polyglot-provider-platform: {manager} has no class floor"])

    # 24. an environment filter whose covered branches fall under its class floor fails the gate, naming the scope,
    #     the class, its measure and its floor.
    filter_floor = gate.SCOPES["provider-execution-trust-boundary"]["prefixMinimums"][environment]
    eroded_xml = """<?xml version="1.0" encoding="UTF-8"?>
<report name="self-test-trust-boundary">
  <class name="com/minos/runtime/local/process/Neighbour">
    <counter type="LINE" covered="990" missed="10"/>
    <counter type="BRANCH" covered="990" missed="10"/>
  </class>
  <class name="com/minos/runtime/local/process/ProviderProcessEnvironment">
    <counter type="LINE" covered="58" missed="0"/>
    <counter type="BRANCH" covered="20" missed="20"/>
  </class>
</report>
"""
    code, failed = run({"eroded-filter": {
        "prefixes": ("com/minos/runtime/local/process/", environment), "line": 0.50, "branch": 0.50,
        "prefixMinimums": {environment: filter_floor},
    }}, xml=eroded_xml)
    expect("eroded environment filter: exit", code, 1)
    expect("eroded environment filter: failures", failed, ["eroded-filter"])
    expect("eroded environment filter: the class is named", reported,
           [f"eroded-filter: prefix {environment} line=1.000 (min {filter_floor['line']:.3f}), "
            f"branch=0.500 (min {filter_floor['branch']:.3f})"])

    # 31. a class whose covered lines alone fall under its class floor fails the gate although its branches and the
    #     scope pass: each counter is compared with its own floor.
    lines = "com/minos/selftest/lines/Covered"
    lines_xml = """<?xml version="1.0" encoding="UTF-8"?>
<report name="self-test-class-lines">
  <class name="com/minos/selftest/lines/Neighbour">
    <counter type="LINE" covered="990" missed="10"/>
    <counter type="BRANCH" covered="990" missed="10"/>
  </class>
  <class name="com/minos/selftest/lines/Covered">
    <counter type="LINE" covered="6" missed="4"/>
    <counter type="BRANCH" covered="9" missed="1"/>
  </class>
</report>
"""
    code, failed = run({"class-lines": {
        "prefixes": ("com/minos/selftest/lines/", lines), "line": 0.50, "branch": 0.50,
        "prefixMinimums": {lines: {"line": 0.80, "branch": 0.50}},
    }}, xml=lines_xml)
    expect("class lines under their floor: exit", code, 1)
    expect("class lines under their floor: failures", failed, ["class-lines"])
    expect("class lines under their floor: the class is named", reported,
           [f"class-lines: prefix {lines} line=0.600 (min 0.800), branch=0.900 (min 0.500)"])

    # 25-27. the trusted opening of an analysed repository keeps its class floor (AUD-TST-19): a copy of the real table
    #     without the floor, without the class, or with either counter lowered is refused by name.
    opening = "com/minos/integration/git/TrustedRepositoryOpening"
    remote = gate.SCOPES["m25-remote-distributed-indexing"]

    def with_remote(**changes: object) -> dict:
        return {**gate.SCOPES, "m25-remote-distributed-indexing": {**remote, **changes}}

    other_floors = {clazz: floor for clazz, floor in remote["prefixMinimums"].items() if clazz != opening}
    expect("removed floor of the trusted opening is refused",
           gate.trust_boundary_floor_problems(with_remote(prefixMinimums=other_floors)),
           [f"m25-remote-distributed-indexing: {opening} has no class floor"])
    expect("trusted opening removed from its scope is refused",
           gate.trust_boundary_floor_problems(with_remote(
               prefixes=tuple(prefix for prefix in remote["prefixes"] if prefix != opening), prefixMinimums=other_floors)),
           [f"m25-remote-distributed-indexing: {opening} not declared in prefixes",
            f"m25-remote-distributed-indexing: {opening} has no class floor"])
    expect("lowered floors of the trusted opening are refused",
           gate.trust_boundary_floor_problems(with_remote(
               prefixMinimums={**other_floors, opening: {"line": 0.10, "branch": 0.10}})),
           [f"m25-remote-distributed-indexing: {opening} line floor 0.10 is below the minimum 0.80",
            f"m25-remote-distributed-indexing: {opening} branch floor 0.10 is below the minimum 0.65"])

    # 28-30. the fail-closed clone budget keeps its class floor (AUD-SEC-11): same three removals and lowerings.
    budget = "com/minos/integration/git/RemoteCloneBudget"
    other_floors = {clazz: floor for clazz, floor in remote["prefixMinimums"].items() if clazz != budget}
    expect("removed floor of the clone budget is refused",
           gate.trust_boundary_floor_problems(with_remote(prefixMinimums=other_floors)),
           [f"m25-remote-distributed-indexing: {budget} has no class floor"])
    expect("clone budget removed from its scope is refused",
           gate.trust_boundary_floor_problems(with_remote(
               prefixes=tuple(prefix for prefix in remote["prefixes"] if prefix != budget), prefixMinimums=other_floors)),
           [f"m25-remote-distributed-indexing: {budget} not declared in prefixes",
            f"m25-remote-distributed-indexing: {budget} has no class floor"])
    expect("lowered floors of the clone budget are refused",
           gate.trust_boundary_floor_problems(with_remote(
               prefixMinimums={**other_floors, budget: {"line": 0.10, "branch": 0.10}})),
           [f"m25-remote-distributed-indexing: {budget} line floor 0.10 is below the minimum 0.75",
            f"m25-remote-distributed-indexing: {budget} branch floor 0.10 is below the minimum 0.70"])

    # 32-35. the zones delivered since 25 December 2026 (AUD-TST-30): a copy of the real table deprived of one of their
    #     scopes, or of the class floor of the reader of architecture rules, is refused by name.
    for zone in ("snapshot-change-analysis", "architecture-rules", "git-activity-rendering"):
        expect(f"table deprived of {zone} is refused",
               gate.missing_zone_declarations({name: config for name, config in gate.SCOPES.items() if name != zone}),
               [f"{zone}: scope not declared"])

    def without_class(scope: str, clazz: str, *, keep_prefix: bool) -> dict:
        config = gate.SCOPES.get(scope, {})
        return {**gate.SCOPES, scope: {
            **config,
            "prefixes": tuple(prefix for prefix in config.get("prefixes", ()) if keep_prefix or prefix != clazz),
            "prefixMinimums": {name: floor for name, floor in config.get("prefixMinimums", {}).items() if name != clazz}}}

    reader = "com/minos/architecture/ArchitectureRulesReader"
    expect("removed floor of the architecture rules reader is refused",
           gate.missing_zone_declarations(without_class("architecture-rules", reader, keep_prefix=True)),
           [f"architecture-rules: {reader} has no class floor"])

    # 36-47. the classes that mask an identity or read the account of the process keep their class floor (AUD-TST-30):
    #     for each of them, a copy without the floor, without the class, or with both counters lowered is refused by name.
    m25 = "m25-remote-distributed-indexing"
    mask = "com/minos/output/IdentityMask"
    for scope, clazz, line_minimum, branch_minimum in (
            ("git-activity-rendering", mask, "0.90", "0.85"),
            (m25, "com/minos/integration/git/NetworkRemote", "0.90", "0.88"),
            (m25, "com/minos/integration/git/NewFileOwner", "0.85", "0.45"),
            (m25, "com/minos/integration/git/ProcessAccount", "0.58", "0.65")):
        unfloored = without_class(scope, clazz, keep_prefix=True)
        expect(f"removed floor of {clazz} is refused", gate.trust_boundary_floor_problems(unfloored),
               [f"{scope}: {clazz} has no class floor"])
        expect(f"{clazz} removed from its scope is refused",
               gate.trust_boundary_floor_problems(without_class(scope, clazz, keep_prefix=False)),
               [f"{scope}: {clazz} not declared in prefixes", f"{scope}: {clazz} has no class floor"])
        low = {"line": 0.10, "branch": 0.10}
        expect(f"lowered floors of {clazz} are refused",
               gate.trust_boundary_floor_problems({**unfloored, scope: {
                   **unfloored[scope], "prefixMinimums": {**unfloored[scope]["prefixMinimums"], clazz: low}}}),
               [f"{scope}: {clazz} line floor 0.10 is below the minimum {line_minimum}",
                f"{scope}: {clazz} branch floor 0.10 is below the minimum {branch_minimum}"])

    # 48. an identity mask under its class floor fails the gate although its scope, the one of the real table, passes.
    rendering = gate.SCOPES.get("git-activity-rendering", {"prefixes": (mask,), "line": 0.0, "branch": 0.0})
    mask_floor = rendering.get("prefixMinimums", {}).get(mask, {"line": 0.0, "branch": 0.0})
    mask_xml = """<?xml version="1.0" encoding="UTF-8"?>
<report name="self-test-identity-mask">
  <class name="com/minos/output/GitActivityRenderer">
    <counter type="LINE" covered="1980" missed="0"/>
    <counter type="BRANCH" covered="1980" missed="0"/>
  </class>
  <class name="com/minos/output/IdentityMask">
    <counter type="LINE" covered="15" missed="5"/>
    <counter type="BRANCH" covered="15" missed="5"/>
  </class>
</report>
"""
    code, failed = run({"git-activity-rendering": rendering}, xml=mask_xml)
    expect("eroded identity mask: exit", code, 1)
    expect("eroded identity mask: failures", failed, ["git-activity-rendering"])
    expect("eroded identity mask: only the class is named", reported,
           [f"git-activity-rendering: prefix {mask} line=0.750 (min {mask_floor['line']:.3f}), "
            f"branch=0.750 (min {mask_floor['branch']:.3f})"])

    if gate_cli.report_failure_list("MINOS JACOCO GATE SELF-TEST", failures):
        return 1
    print("MINOS JACOCO GATE SELF-TEST SUCCESS (48 scenarios)")
    return 0
