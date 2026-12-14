# Proposal

## Why

Des constats de l'audit du 15 novembre 2026 sont « Fermé avec réserve » (`docs/project/audits/2026-11-15/findings.json`, champ `verification`). Relues au commit `0b8296793`, ces réserves restent ouvertes :

- **AUD-SEC-17** : l'auto-test du gate des plugins d'agent ne refuse ni un SHA de 39 ni de 41 caractères, et le motif `^…$` accepte un `ref` suivi d'un saut de ligne.
- **AUD-DEP-10** : `check-tools-manifest.py` reste vert si l'archive vérifiée est ensuite désignée par un motif de shell (`tar -xJf node-v*.tar.xz`).
- **AUD-DEP-19** : les sommes du greffon IntelliJ Platform 2.20.0 restent au fichier de vérification Gradle, sans verrou qui les emploie.
- **AUD-ARC-16** : la spécification des frontières exige encore quatre cycles connus, et l'en-tête du dossier date son relevé d'avant ses dernières modifications.

## What Changes

- Le gate des plugins d'agent lit le `ref` en entier ; son auto-test couvre les longueurs voisines et le saut de ligne.
- `check-tools-manifest.py` refuse un motif de shell hors guillemets dans l'instruction `RUN` qui vérifie une archive.
- Les sommes du greffon 2.20.0 sortent de `minos-intellij/gradle/verification-metadata.xml`.
- L'exigence des cycles de packages décrit la table en vigueur ; l'en-tête du dossier des frontières dit ce qui a été complété depuis son relevé.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `garde-fous-d-agent` : scénario du SHA complet étendu.
- `socle-d-execution` : une exigence ajoutée (motif de shell).
- `frontieres-de-modules` : exigence des cycles de packages mise à l'état en vigueur.

## Hors périmètre

- Prouver que le fichier vérifié est le seul utilisé, quel que soit le programme qui le choisit : la limite reste écrite dans le gate.
- Un contrôle des sommes Gradle sans verrou : la limite reste écrite dans `check-toolchain-baseline.py`.
- AUD-QUA-17 : la phrase fausse de `SUIVI.md` est déjà corrigée au HEAD.
- Les statuts de `findings.json`, qui appartiennent à l'auditeur.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Un `ref` suivi d'un saut de ligne est accepté | [Existant vérifié] | auto-test rouge au commit `0b8296793` |
| Un motif de shell après le contrôle passe | [Existant vérifié] | auto-test rouge au commit `0b8296793` |
| Aucun verrou ni script ne nomme le greffon 2.20.0 | [Existant vérifié] | `git grep "2\.20\.0" -- minos-intellij` |

## Impact

- **Modules du reactor** et **surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucun.
- **ADR** : aucun.
- **Gates à rejouer** : `check-agent-plugins.py`, `check-tools-manifest.py` et leurs auto-tests, `check-toolchain-baseline.py`, `check-module-boundaries.py`, `check-capability-dossiers.py`, `run_gates.py --fast`.
- **Plateformes** : même verdict sous Windows et Linux ; les jobs du plugin IntelliJ confirment sous les deux que le build n'attend pas les sommes retirées.
- **Documentation durable** : `docs/developer/quality-gates.md`, dossiers `garde-fous-d-agent.md`, `socle-d-execution.md`, `frontieres-de-modules.md`.

## Questions ouvertes

Aucune.
