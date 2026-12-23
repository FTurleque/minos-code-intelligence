## Why

Le registre d'ADR regroupe dix-sept décisions dans dix ADR voisins et reclasse la règle des scripts de jalon dans la documentation développeur. Trois spécifications de référence citent des numéros qui ne sont plus dans le registre (ADR 0043, 0057, 0058, ARCH-0087), et le scénario « Index des ADR complet pour ARCH-0087 » échoue : l'index ne porte plus le nom d'aucun changement.

## What Changes

- Les citations des exigences touchées visent l'ADR en vigueur ou la page développeur.
- L'exigence sur les règles d'architecture obligatoires admet toute décision acceptée du registre, citée sous son numéro ou sous celui d'un ADR qu'elle remplace. La liste fermée de numéros omettait ARCH-0068 et ARCH-0082, que les règles citent.
- L'exigence sur la documentation de la façade perd la phrase et le scénario sur le contenu de l'index des ADR.

Aucun comportement du produit ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `audit-qualite-code` : décisions que citent les règles d'architecture obligatoires.
- `controles-de-fusion` : source de la règle « une cible introuvable est un échec ».
- `frontieres-de-modules` : point d'ADR qui fonde les modèles de lecture publiés ; fin de l'exigence sur la ligne d'index d'un ADR archivé.

## Hors périmètre

- Le sens des décisions regroupées, inchangé.
- Les citations d'ADR archivés avant ce regroupement (ADR 0022, 0044…) dans les autres exigences : leur numéro reste valable et mène à l'archive.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Quatre exigences citent un ADR absorbé ou reclassé | [Existant vérifié] | `openspec/specs/audit-qualite-code/spec.md:392`, `controles-de-fusion/spec.md:20`, `frontieres-de-modules/spec.md:769` et `:1606` |
| Le scénario de l'index échoue sans ce changement | [Existant vérifié] | `git grep -n 'retirer-la-racine-de-composition-de-la-facade' -- docs/architecture/adr/README.md` ne rend aucune ligne sur `main` (`d323f9bcb`) |
| Des règles obligatoires citent ARCH-0068 et ARCH-0082 | [Existant vérifié] | `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java:187`, `:252` |

## Impact

- **Modules du reactor** : commentaires et messages d'assertion seulement.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun nouvel ADR ; regroupement décrit dans `docs/project/history/adr/README.md`.
- **Gates à rejouer** : `check-ci-wiring.py`, `check-module-boundaries.py`, `check-milestone-identifiers.py`, `check-capability-dossiers.py`.
- **Plateformes** : Windows et Linux, sans différence.
- **Documentation durable et diagrammes** : écart E6 du dossier `audit-qualite-code`.

## Questions ouvertes

Aucune.
