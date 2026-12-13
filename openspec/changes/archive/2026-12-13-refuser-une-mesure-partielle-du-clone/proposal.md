# Proposal

## Why

**AUD-SEC-11** (Faible, Sécurité), audit du 15 novembre 2026 : la revue de sécurité manuelle du changement `refuser-la-disparition-de-la-racine-du-clone` (tâche 1.4) est favorable avec réserves. Deux d'entre elles portent sur la mesure du budget d'un clone distant : elle peut être rendue incomplète quand la racine est supprimée pendant son parcours, et nulle quand l'existence de la racine ne peut pas être établie. L'exigence en vigueur interdit une mesure partielle ou nulle rendue comme valide.

Aucune des deux ne permet de publier une entrée fausse dans le cache : les contrôles qui suivent la mesure la refusent.

## What Changes

- La mesure vérifie de nouveau la racine à la fin de son listage, et échoue si elle a disparu.
- Seule l'absence signalée par le système vaut absence ; toute autre erreur de lecture de la racine fait échouer la mesure.
- L'exigence dit ces deux cas et garde la mesure nulle d'une racine qui n'est pas encore créée.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `analyse-git` : l'exigence sur la mesure du budget d'un clone distant gagne trois scénarios.

## Hors périmètre

- L'échec d'une matérialisation quand un autre processus évince le cache au même moment : c'est un refus, sans effet sur l'intégrité, et le relancer suffit. Le changement élargit un peu cette fenêtre (design, Transactions).
- Les seuils du budget, l'éviction et la publication du cache.
- Le message d'une erreur d'accès rencontrée par le parcours, relancée telle quelle (design, Écarts).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Une racine supprimée pendant son parcours donne une mesure rendue sans erreur | [Existant vérifié] | test rouge au commit `6142537a4`, sous Windows et sous Linux |
| Une racine d'existence indécidable donne une mesure nulle | [Existant vérifié] | idem |
| Les contrôles en aval empêchent la publication d'une entrée fausse | [Existant vérifié] par lecture | `JGitRemoteRepositoryMaterializer.java:235-250` ; non exécuté |

## Impact

- **Modules du reactor** : `minos-integration-git`, classe interne au module.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun créé ni amendé ; SEC-0083 ne règle pas la mesure du budget.
- **Gates à rejouer** : `check-remote-distributed-consistency.py`, `check-post-mne.py`, `check-bounded-helpers.py`, scope JaCoCo `m25-remote-distributed-indexing`.
- **Plateformes** : Windows et Linux.
- **Documentation durable et diagrammes** : ligne de traçabilité de `docs/architecture/diagrams/capacites/analyse-git.md`.

## Questions ouvertes

Aucune.
