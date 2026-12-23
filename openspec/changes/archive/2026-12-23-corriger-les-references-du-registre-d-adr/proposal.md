## Why

La refonte du registre d'ADR a laissé une ancre cassée, deux preuves `fichier:ligne` fausses, un chemin vers un dossier
supprimé et des ADR archivés cités par la configuration de l'agent (**AUD-QUA-29**). `/minos:adr` donne aussi ARCH-0020
comme modèle du gabarit Light, qu'il ne suit pas (**AUD-QUA-30**).

## What Changes

- Les références relevées sont corrigées.
- `/minos:adr` ne cite plus ARCH-0020 comme modèle Light et renvoie au gabarit.
- `check-archived-change-links.py` lit aussi les documents courants, ancres comprises.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : nouvelle exigence, les liens et ancres des documents courants mènent à leur cible.

## Hors périmètre

- Le sens d'une décision : seules des références changent dans les ADR.
- Les liens cassés de `docs/project/audits/archive/` et de `docs/project/history/`, qui sont de l'historique.
- Un modèle Light réel : réécrire un ADR accepté pour servir d'exemple n'est pas justifié.
- Un contrôle automatique des preuves `fichier:ligne`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| L'ancre de `milestone-artifacts.md` ne correspond à aucun titre | [Existant vérifié] | `docs/developer/quality-gates.md`, « Garde des numéros de jalon… » |
| ARCH-0058 et ARCH-0018 sont archivés | [Existant vérifié] | `docs/project/history/adr/` |
| Modifier un ADR existant demande la confirmation du propriétaire | [Existant vérifié] | `.claude/hooks/guard_paths.py` |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : BE-0031 et ARCH-0082 : une référence de preuve chacun, sans changer la décision
- **Gates à rejouer** : `check-archived-change-links.py`, son auto-test, `archgate check --adr GEN-0088`
- **Plateformes** : Windows et Linux — casse des chemins comprise
- **Documentation durable et diagrammes** : `docs/developer/quality-gates.md`, dossier `controles-de-fusion`

## Questions ouvertes

Aucune question bloquante.
