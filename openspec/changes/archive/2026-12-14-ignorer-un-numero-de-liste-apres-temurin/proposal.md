# Proposal

## Why

**AUD-QUA-24** (vérification du 13/12 (`docs/project/audits/2026-11-15/ETAT-2026-12-13.md`), audit du 15 novembre 2026, sprint 16) : la règle 15 de `scripts/quality/check-toolchain-baseline.py` lit comme un majeur de Temurin le numéro à deux chiffres d'un élément de liste qui suit une ligne finissant par « Temurin ». La spécification `socle-d-execution` promet le contraire. Une liste de dix éléments ou plus peut donc bloquer le CI sans défaut réel.

## What Changes

- La règle 15 ne lit plus le numéro de l'élément suivant d'une liste (`N.` ou `N)`, un ou deux chiffres), citation comprise, ni après « Temurin » ni après « Temurin 21, ».
- La docstring et `docs/developer/quality-gates.md` déclarent la contrepartie : un majeur renvoyé en début de ligne, suivi d'un point puis d'un texte, n'est pas lu.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `socle-d-execution` : l'exigence sur le numéro de Temurin de la documentation courante précise le cas de la liste numérotée.

## Hors périmètre

- Étendre la liste fermée `MAVEN_DOCUMENTS` ou lire d'autres écritures du majeur (`Temurin LTS N`, `JDK N (Temurin)`, intervalle) : limites déclarées.
- Analyser le Markdown : la règle reste une lecture par expressions régulières.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Seul un numéro d'un chiffre était exclu | [Existant vérifié] | `scripts/quality/check-toolchain-baseline.py:707` au commit `062da0d9` |
| Dans une citation, un numéro d'un chiffre était lu aussi | [Existant vérifié] | auto-test rouge du 2026-12-13, sous-cas « 9. Construire » |
| La spécification exclut le numéro de l'élément suivant, sans borne | [Existant vérifié] | `openspec/specs/socle-d-execution/spec.md:263-266` |

## Impact

- **Modules du reactor** et **surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucun.
- **ADR** : aucun ; la décision et la ligne de contrôle de GEN-0077 restent vraies.
- **Gates à rejouer** : `check-toolchain-baseline.py`, `test_check_toolchain_baseline.py`, `run_gates.py --fast`.
- **Plateformes** : même verdict sous Windows et Linux (lecture en UTF-8, fins de ligne normalisées).
- **Documentation durable** : `docs/developer/quality-gates.md`, dossier `socle-d-execution.md`.

## Questions ouvertes

Aucune.
