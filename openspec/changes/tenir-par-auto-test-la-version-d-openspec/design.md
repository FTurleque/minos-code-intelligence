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

[Proposition] P7 : page dont la seule version est sous un autre titre, refus nommant `supply-chain.md`. P2 : règle qui écrit
`2.4.1-rc.1`, puis `2.4.1.0`. S2 : doublure qui imprime 2.5.0 et sort avec le code 1. S4 : doublure qui imprime
« openspec 2.5.0 (latest) ».

## Qualification des capacités

Sans changement : deux exigences existantes gagnent des preuves.

## Vérification

Chaque mutant rejoué sur une copie obtenue par `git archive HEAD` : l'auto-test échoue ; il passe sur l'original.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| garde-fous-d-agent › Les règles de version de la CLI OpenSpec sont tenues par leurs auto-tests | Version écrite hors de la section | D1 | 1.1 | à compléter |
| idem | Version suivie d'un suffixe | D1 | 1.1 | à compléter |
| idem | CLI en échec ou version entourée de texte | D1 | 2.1 | à compléter |

## Questions ouvertes

Aucune.
