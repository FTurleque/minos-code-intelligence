# Proposal

## Why

AUD-DOC-11 (relevé du 27/12/2026) : les scénarios qualité citent des preuves qui n'existent pas.
`RelationshipNormalizerTest` et `SnapshotIntegrityServiceTest` ne sont dans aucun module, le banc de QS-5 est rangé dans un
dossier non versionné, et quatre autres scénarios n'ont aucun test nommé. Un lecteur croit donc garanties des qualités que
rien ne vérifie, ce que le principe « capability-honest » interdit. Les vues d'exécution montrent aussi une option de
commande refusée par la CLI et une méthode de stockage dépréciée.

## What Changes

Type : documentaire et outillage. Parties touchées : qualité et gouvernance, documentation.

- Chaque scénario QS-1 à QS-7 cite une preuve réelle, ou dit « Non automatisé » avec sa raison.
- `check-capability-dossiers.py` contrôle ces citations dans les deux pages, et l'accord de leurs listes de scénarios.
- Les exemples `find-symbol … --name` et les mentions de `loadActiveQueryView` sont corrigés.

## Capabilities

### New Capabilities

Non applicable : le contrôle des preuves citées existe dans `controles-de-fusion`.

### Modified Capabilities

- `controles-de-fusion` : deux exigences ajoutées, « Un scénario qualité cite une preuve qui existe ou se dit non
  automatisé » et « Les deux relevés des scénarios qualité listent les mêmes scénarios ».

## Hors périmètre

- Écrire les tests manquants (capture réseau, démarrage de `minos mcp` sur un snapshot tronqué, latence) : le changement
  dit qu'ils manquent. Les scénarios « SM-1 » à « SM-5 » restent une liste de travail non contrôlée.
- Vérifier par gate les options des commandes citées dans la documentation, ou les méthodes dépréciées : prose corrigée.
- `docs/architecture/SYNTHESE.md`, document historique qui cite aussi un test absent.
- Les ADR cités dans ces pages : `citer-les-adr-en-vigueur-dans-l-architecture`, à appliquer après celui-ci.

Ordre : après `relire-arc42-contre-le-code`, pour éviter des conflits de texte dans la vue du dossier et
`docs/developer/quality-gates.md` ; aucune dépendance fonctionnelle.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Deux tests cités n'existent pas | [Existant vérifié] | `docs/architecture/arc42/10-exigences-qualite.md:34`, `:109` ; `docs/architecture/quality/scenarios.md:13`, `:18` ; aucun fichier de ce nom |
| `find-symbol` n'a pas d'option `--name` | [Existant vérifié] | usage de la commande : symbole en argument, `--qualified-name` |
| Le lecteur `chemin#membre` existe | [Existant vérifié] | `scripts/docs/check-capability-dossiers.py:500-512` |
| Aucun test ne prouve le code 1 de `minos mcp` sur un snapshot tronqué | [Existant vérifié] par recherche | design, « Écarts » |

## Impact

- **Modules du reactor** : aucun code ; les tests cités vivent dans `minos-provider-scip`, `minos-domain`, `minos-storage`
  et `minos-app`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `check-capability-dossiers.py`, `test_check_capability_dossiers.py`,
  `check-archived-change-links.py` ; aucun scope JaCoCo.
- **Plateformes** : gate identique sous Windows et Linux.
- **Documentation durable et diagrammes** : `10-exigences-qualite.md`, `06-vue-execution.md`, `quality/scenarios.md`,
  `01-introduction-objectifs.md` et `08-concepts-transverses.md` (origine des 3,88 ms),
  `seq-indexation-nominale.md`, `seq-mcp-startup.md`, `docs/developer/quality-gates.md`, dossier `controles-de-fusion`.
- **Effet coûteux à inverser** : aucun.

## Questions ouvertes

Aucune.
