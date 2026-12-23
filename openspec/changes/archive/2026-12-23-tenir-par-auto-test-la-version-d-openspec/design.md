## Contexte

Constat AUD-TST-23 de l'audit `docs/project/audits/2026-11-15/`. Aucune dépendance entre modules ne change (ARCH-0068).

## État vérifié au HEAD

[Existant vérifié] au commit `ae1ec65a1` (`origin/main`).

| Mutant | Cible | Auto-tests actuels |
|---|---|---|
| P2 : `fullmatch` devient `match` | `EXACT_VERSION` dans `openspec_versions` | survit |
| P7 : section absente, page entière lue | `openspec_versions` | survit |
| S2 : code de retour ignoré | `version_gap` de `session_start.py` | survit |
| S4 : version non ancrée à sa ligne | `version_gap` | survit |

## Décisions

### D1 — Un cas par mutant

[Décision] P7 : page dont la seule version est sous un autre titre, refus nommant `supply-chain.md`. P2 : règle qui écrit
`2.4.1-rc.1`, puis `2.4.1.0`. S2 : doublure qui imprime 2.5.0 et sort avec le code 1. S4 : doublure qui imprime
« openspec 2.5.0 (latest) ».

Sous P2, `2.4.1.0` reste refusée parce qu'elle diffère de celle de la page : le cas attend donc le message de la
version inexacte (version entre accents graves), pas seulement le nom du fichier.

## Qualification des capacités

Sans changement : deux exigences existantes gagnent des preuves.

## Vérification

Chaque mutant rejoué sur une copie obtenue par `git archive HEAD` : l'auto-test échoue ; il passe sur l'original.

Résultat du 2026-12-23, sous Windows, sur une copie de `9abd353db` (Linux : non mesuré ici, à prouver par le job
`invariants`) :

| Mutant | Mutation | Auto-tests avant | Auto-tests après | Cas en échec |
|---|---|---|---|---|
| aucun | original | OK | OK | aucun |
| P2 | `EXACT_VERSION.fullmatch` devient `match` | OK (survit) | échec | `2.4.1-rc.1` et `2.4.1.0` |
| P7 | `section_of(…) or text` | OK (survit) | échec | « no section but the version under another title » |
| S2 | `out.returncode or` retiré | OK (survit) | échec | « en echec apres une version » |
| S4 | motif sans `^\s*` ni `\s*$` | OK (survit) | échec | « version entouree de texte » |

Contrôles de clôture exécutés : les deux auto-tests touchés, `check-agent-plugins.py`, `check-ci-wiring.py`,
`check-single-execution.py`, `run_gates.py --fast`, `check-capability-dossiers.py` et `openspec validate --all --strict`.
La suite complète `python .claude/scripts/run_gates.py` dure plus de dix minutes : elle n'est pas exécutée dans ce lot,
le pilote la rejoue après intégration.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| garde-fous-d-agent › Les règles de version de la CLI OpenSpec sont tenues par leurs auto-tests | Version écrite hors de la section | D1 | 1.1 | `scripts/quality/test_check_agent_plugins.py`, `test_a_missing_section_rule_or_version_is_refused` ; tue P7 |
| idem | Version suivie d'un suffixe | D1 | 1.1 | `scripts/quality/test_check_agent_plugins.py`, `test_a_cli_version_followed_by_a_suffix_is_refused` ; tue P2 |
| idem | CLI en échec ou version entourée de texte | D1 | 2.1 | `scripts/quality/test_claude_hooks_worktree.py`, `test_a_missing_failing_or_unreadable_cli_leaves_the_rest_of_the_context` ; tue S2 et S4 |

## Documents à mettre à jour

Restes du pilote, non faits dans ce lot :

- `docs/project/audits/2026-11-15/SUIVI.md` : état d'AUD-TST-23 ;
- `docs/architecture/diagrams/capacites/garde-fous-d-agent.md` : ligne de la nouvelle exigence, dans le commit
  d'archivage.

## Questions ouvertes

Aucune.
