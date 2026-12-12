# Proposal

## Why

Deux constats documentaires de la vérification du 02/12 ([`ETAT-2026-12-02.md`](../../../../docs/project/audits/2026-11-15/ETAT-2026-12-02.md)), audit du 15 novembre 2026, sprint 14 :

- **AUD-QUA-16** : `STATUS.md` et `ROADMAP.md` écrivent « Temurin 25 » pour le Dockerfile MCP local, qui part de Temurin 21. Ils contredisent la baseline Java 21 (GEN-0077) et une autre ligne du même `STATUS.md`. Aucun gate ne lie ces phrases aux Dockerfiles.
- **AUD-QUA-17** : `docs/user/release-notes/` n'a aucune note pour 1.1.0, 1.2.0 et 1.3.0, alors que la 1.3.0 est publiée et présentée comme telle. Le `README.md` ne renvoie qu'à la note de 1.0.1.

## What Changes

- « Temurin 25 » devient « Temurin 21 » dans `STATUS.md` et `ROADMAP.md`.
- `check-toolchain-baseline.py` reçoit une règle 15 : dans sa liste fermée de documents courants, tout numéro de Temurin écrit est le majeur de la baseline (D1).
- `docs/user/release-notes/1.3.0.md` est écrit à partir des notes de la release GitHub `v1.3.0`, de `STATUS.md` et des tables de rupture de `docs/user/java-api.md`, relues contre `git diff v1.2.0 v1.3.0`.
- `1.1.0.md` et `1.2.0.md` sont écrits, courts, à partir des notes de leurs releases GitHub (D2).
- Le `README.md` renvoie à la note de la dernière release et au dossier des notes.
- Le skill `minos-release-promotion` nomme l'étape qui transforme `unreleased.md` en `<version>.md` au moment de la release.

Aucune sortie publique, signature Java ou dépendance ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `socle-d-execution` : une exigence ajoutée sur le numéro de Temurin écrit dans la documentation courante.
- `chaine-de-livraison` : une exigence ajoutée sur la note de version de chaque release publiée.

## Hors périmètre

- AUD-QUA-15 (suivi du sprint 13 périmé) : corrigé dans `SUIVI.md` par la PR de spécification du sprint 14.
- Les versions « wrapper 3.10.0 » et « Maven 3.10.0 » de `docs/developer/quality/code-audit-couverture.md:15` et `:362` : relevé daté, hors de la liste de la règle 14 (réserve d'AUD-DEP-12).
- Les titres « version 1.3.0 » de `docs/user/java-api.md` jugés exacts à la relecture : seuls ceux que `git diff v1.2.0 v1.3.0` contredit sont corrigés (tâche 2.1).
- AUD-SEC-17, AUD-SEC-18, AUD-ARC-20 et AUD-TST-16 (autres changements du sprint 14).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| « Temurin 25 » pour le Dockerfile MCP local | [Existant vérifié] | `docs/project/governance/STATUS.md:324`, `docs/project/governance/ROADMAP.md:136` |
| Le Dockerfile part de Temurin 21 | [Existant vérifié] | `docker/Dockerfile.mcp:12`, `:22` |
| La règle 14 tient les versions de Maven d'une liste fermée de documents, dont STATUS et ROADMAP | [Existant vérifié] | `scripts/quality/check-toolchain-baseline.py:85-89`, `:483-490` |
| `release-notes/` ne contient que `1.0.0.md`, `1.0.1.md` et `unreleased.md` | [Existant vérifié] | `git ls-tree origin/main docs/user/release-notes/` |
| `README.md` ne renvoie qu'à `1.0.1.md` | [Existant vérifié] | `README.md:39`, `:194` |
| Les releases GitHub `v1.1.0`, `v1.2.0` et `v1.3.0` portent des notes (13 667, 4 054 et 62 700 caractères) | [Existant vérifié] | `gh release view` |
| `unreleased.md` n'existait pas au tag `v1.3.0` | [Existant vérifié] | `git show v1.3.0:docs/user/release-notes/unreleased.md` : absent |

## Impact

- **Modules du reactor** : aucun.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune ; documentation utilisateur seulement.
- **ADR** : aucun ; une ligne de « Compliance and Enforcement » de GEN-0077 planifiée pour la règle 15 (tâche 1.3), sans réécrire la décision.
- **Gates à rejouer** : `check-toolchain-baseline.py` et `test_check_toolchain_baseline.py`, `check-current-docs.py`, `product-facts.py --check`, `check-ci-wiring.py`, `run_gates.py --fast`.
- **Plateformes** : aucune différence Windows et Linux.
- **Documentation durable et diagrammes** : `STATUS.md`, `ROADMAP.md`, `README.md`, `docs/developer/quality-gates.md`, `docs/user/release-notes/`, `docs/user/java-api.md` (titres faux seulement), skill `minos-release-promotion`, dossiers `socle-d-execution.md` et `chaine-de-livraison.md`.

## Questions ouvertes

Aucune : D1 (règle 15 du gate) et D2 (notes courtes pour 1.1.0 et 1.2.0) sont retenues par le propriétaire le 2026-12-05 (voir le design).
