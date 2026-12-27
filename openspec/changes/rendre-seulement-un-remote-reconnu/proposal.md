## Why

L'exigence « Le remote rendu ne contient ni identifiant ni chemin local » demande de taire toute adresse de dépôt distant qui n'est pas une forme réseau reconnue. La règle qui
reconnaît la forme SCP (`minos-integration-git/src/main/java/com/minos/integration/git/GitIntelligenceService.java:65-66`,
`:462-463`) est plus large que l'exigence : elle accepte des valeurs qui ne sont pas des adresses SCP.

## What Changes

Type : correction, durcissement d'une sortie.

- Une adresse n'est rendue que si elle suit une grammaire fermée : URL à schéma réseau et hôte, ou forme SCP.
- Dans le doute, elle est tue, avec la limitation existante `ORIGIN_REMOTE_NOT_DISCLOSED`.
- L'identité du dépôt ne change pas.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `analyse-git` : une exigence précisée, avec un scénario par famille de formes tues.

## Hors périmètre

- L'identité du dépôt (`repositoryId`), qui garde son calcul.
- Le chemin de travail rendu par la CLI et l'API (`workTree`), décision de DATA-0019.
- La configuration Git d'un dépôt distant matérialisé (SEC-0083).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Une seule fonction décide de l'adresse rendue par la CLI, l'API et le MCP | [Existant vérifié] | `GitIntelligenceService.java`, `disclosedRemote`, appelée par `repositoryView` |
| Le MCP masque en plus les mots qui contiennent une adresse e-mail | [Existant vérifié] | `openspec/specs/analyse-git/spec.md`, exigence sur `minos_git_activity` |
| La reconnaissance de la forme SCP est plus large que l'exigence | [Existant vérifié] | règle exécutée sur des formes inhabituelles, 26 décembre 2026 |
| Durcir cette sortie | [Décision] | propriétaire, 2026-12-26 |

## Impact

- **Modules du reactor** : `minos-integration-git`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : `originRemote` devient `null` pour des adresses hors grammaire ; champ et limitation existants.
- **ADR** : aucun nouveau ; DATA-0019 et SEC-0084 respectés.
- **Gates à rejouer** : `scripts/quality/check-remote-distributed-consistency.py`.
- **Plateformes** : identique sous Windows et Linux.
- **Documentation durable et diagrammes** : dossier `analyse-git.md`, `docs/user/release-notes/unreleased.md`.

## Questions ouvertes

Aucune.
