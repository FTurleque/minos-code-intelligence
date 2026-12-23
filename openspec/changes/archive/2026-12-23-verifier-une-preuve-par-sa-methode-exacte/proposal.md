## Why

`check-capability-dossiers.py` cherche la méthode d'une preuve `chemin#méthode` comme une sous-chaîne du fichier
(**AUD-QUA-27**). Un nom tronqué, un nom cité dans un commentaire ou un homonyme passent, alors que la traçabilité
exigence → preuve repose sur ce contrôle.

## What Changes

- Le membre d'une preuve doit être défini dans le fichier cité, sous son nom exact.
- Un nom défini plusieurs fois doit être qualifié par sa classe : `chemin#Classe.méthode`.
- Les preuves tronquées ou ambiguës des dossiers sont corrigées.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : nouvelle exigence, une preuve de dossier désigne une définition unique.

## Hors périmètre

- L'exécution des tests cités : le gate prouve qu'ils existent, non qu'ils passent.
- Un analyseur Java ou JavaScript complet.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le contrôle est une recherche de sous-chaîne | [Existant vérifié] | `scripts/docs/check-capability-dossiers.py`, `check_members` |
| 22 citations sur 1 394 ne désignent pas une définition unique : 4 noms non définis, 18 citations d'homonymes | [Existant vérifié] | mesure lexicale du 2026-12-23, à refaire par le gate |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `check-capability-dossiers.py`, `test_check_capability_dossiers.py`
- **Plateformes** : Windows et Linux — auto-tests Python exécutés par le job `invariants`
- **Documentation durable et diagrammes** : `docs/developer/openspec-detailed-uml.md`, dossiers `garde-fous-d-agent`, `frontieres-de-modules`, `socle-d-execution`, `stockage-prive-et-secrets`, `controle-tenant-heberge`

## Questions ouvertes

Aucune question bloquante.
