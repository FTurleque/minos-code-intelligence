# Proposal

## Why

Les vues exigées par `openspec/config.yaml` sont désormais nommées une à une, mais les 23 dossiers de capacité ont été
dessinés avant : six n'avaient que des organigrammes, et `controles-de-fusion` une seule vue pour 51 exigences. La
relecture du code nécessaire aux diagrammes a aussi montré des exigences périmées, contredites par un ADR accepté,
par une autre exigence ou par les tests du dépôt.

## What Changes

- Chaque dossier de capacité ouvre `## Vues` par un tableau de couverture des dix vues, dessinées ou « Non applicable »
  avec leur raison, et reçoit les diagrammes manquants.
- Les preuves décalées et les vues inexactes sont corrigées dans les dossiers.
- Dix-sept exigences périmées sont corrigées, sans changer le comportement attendu du produit.
- Sept exigences sont précisées pour décrire un choix visible du code, sur décision du propriétaire (2026-12-23).
- Une exigence décrit la négociation des providers, implémentée et testée mais jamais spécifiée.

Aucun code de production, test, gate ni workflow ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `frontieres-de-modules` : décomptes du cliquet, exemple de type listé, scénarios des accesseurs retirés
- `audit-qualite-code` : périmètre initial de PIT, base figée du mode bloquant de SpotBugs
- `persistance-snapshots` : versions du schéma écrites en dur
- `stockage-prive-et-secrets` : module et classes de test cités, clause propre à un ancien changement
- `controle-tenant-heberge` : ADR 0035 remplacé par SEC-0071, règle qui borne les refus chaînés
- `surfaces-publiques` : classe d'erreur `EXECUTION_FAILURE` à l'ouverture de l'API Java
- `client-intellij` : forme du chemin du lanceur que le gate exige
- `installation-des-providers` : prérequis de scip-java sous Linux
- `confinement-code-non-fiable` : nombre de tests écrit en dur
- `distribution-docker` : migration, le cas PostgreSQL étant refusé par une autre exigence
- `journalisation` : débit de 60 entrées par minute, fixé par SEC-0084
- `decouverte-et-negociation` : exigence ajoutée sur la négociation
- `installeur-windows` : bloc Codex modifié conservé, Docker absent sans backend Docker
- `analyse-git` : configuration du dépôt chargée avant le contrôle du propriétaire
- `socle-d-execution` : providers Node non lancés par la qualification de l'image
- `chaine-de-livraison` : fichiers `.sha256` hors attestation

## Hors périmètre

- Les quatre exigences que le code ne tient pas : elles restent inchangées, et le changement
  `nommer-les-refus-et-versionner-les-documents-semantiques` corrige le code.
- Toute correction de code, y compris les défauts trouvés à la lecture.
- Un gate qui contrôlerait la présence des vues : la revue la juge.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Appeler un accesseur absent de `MinosApplication` ne fait pas échouer A11 ; l'exposer de nouveau le fait échouer | [Existant vérifié] | garde exécuté sur une copie temporaire du dépôt, 2026-12-23 |
| Le journal privé écrit au plus 60 entrées par minute | [Décision] | SEC-0084 |
| La migration d'un runtime PostgreSQL à racine unique est refusée | [Exigence] | `distribution-docker` › La migration d'une racine unique stockée dans PostgreSQL est refusée |
| La négociation refuse un langage non couvert avant tout run | [Existant vérifié] | `minos-application/src/test/java/com/minos/application/indexing/ProjectIndexingUseCaseTest.java:93` |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucun changement
- **ADR** : aucun
- **Gates à rejouer** : `check-capability-dossiers.py`, `check-current-docs.py`, `check-archived-change-links.py`, `openspec validate --all --strict`
- **Plateformes** : Windows et Linux, documentation seulement
- **Documentation durable et diagrammes** : 23 dossiers de `docs/architecture/diagrams/capacites/`, leur index, `docs/developer/openspec-detailed-uml.md`

## Questions ouvertes

Aucune.
