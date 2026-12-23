## Why

Le gate des gardes de test laisse passer six formes de saut décidé par la réussite d'une création de lien
(**AUD-TST-22**), absentes des limites qu'il déclare. Un test de confinement pourrait de nouveau être sauté sous Linux
sans être signalé.

## What Changes

- Le gate refuse `assume*` dont l'argument lit `isSymbolicLink` ou `NOFOLLOW_LINKS` dans une méthode de test.
- Il refuse `abort`, `TestAbortedException` et `return` décidés par un drapeau de lien hors d'un `catch`.
- Il lit `== false` et la branche `else` comme une négation.
- Sa docstring et le dossier de capacité nomment les formes qu'il ne lit pas, dont `@EnabledIf`.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : nouvelle exigence, les formes de saut décidé par un lien hors d'un `catch`.

## Hors périmètre

- Toute modification des tests Java.
- Un analyseur Java complet : la lecture reste lexicale.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Les six formes passent le gate au HEAD | [Existant vérifié] | rejeu de la vérification du 2026-12-23, `findings.json` AUD-TST-22 |
| Aucune de ces formes n'existe au HEAD | [Existant vérifié] | même source ; à reconfirmer par le gate étendu |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `check-test-platform-guards.py`, `--self-test`
- **Plateformes** : Windows et Linux — auto-tests Python exécutés par le job `invariants`
- **Documentation durable et diagrammes** : `docs/developer/quality-gates.md` si le gate y est décrit, dossier `controles-de-fusion`

## Questions ouvertes

Aucune question bloquante.
