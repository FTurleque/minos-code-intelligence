# Proposal

## Why

Réserve d'**AUD-ARC-20** (Faible, Architecture), audit du 15 novembre 2026, vérifications des 6 et 13 décembre (`docs/project/audits/2026-11-15/ETAT-2026-12-13.md`) : A11 compare `FACADE_SUPERTYPES` au **nom simple** du type implémenté. `implements com.minos.application.other.AutoCloseable`, ou une interface `AutoCloseable` du paquet de la façade, passe le garde alors que sa méthode `default` peut rendre un port de `minos-engine`, dont la façade hérite.

## What Changes

- `FACADE_SUPERTYPES` liste des noms qualifiés (`java.lang.AutoCloseable`).
- Le garde compare le nom que **désigne** chaque type écrit : import simple (statique ou non), sinon type de premier niveau du paquet de la façade (sources de production de tous les modules), sinon `java.lang`.
- Un homonyme du module, du paquet, du fichier de la façade ou importé est refusé sous son nom qualifié ; `java.lang.AutoCloseable` passe qu'il soit écrit simple, qualifié ou importé.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `frontieres-de-modules` : une exigence ajoutée (seul le type du JDK admis passe) ; l'exigence « Les clauses de supertypes de la façade sont lues sans refus à tort » passe de la comparaison par nom simple à la comparaison par nom désigné.

## Hors périmètre

- Les autres limites déclarées de la lecture de source : méthode héritée d'une interface du JDK listée, type membre hérité nommé sans import, identificateur à caractère ignoré, type nommé dans une annotation.
- Un type ajouté au paquet de la façade par une dépendance extérieure au reactor : les archives ne sont pas lues (limite déclarée).
- La ligne d'ARCH-0087 sur les supertypes : proposée au design (D3), non éditée.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Un homonyme qualifié, importé ou du même paquet passe le garde avant ce changement | [Existant vérifié] | 24 échecs des nouveaux cas contre le garde de `0b8296793` |
| `javac` compile les homonymes importé et du même paquet, et résout l'import `java.lang.AutoCloseable` devant un type du paquet | [Existant vérifié] | formes compilées avec `javac` 24.0.1, supertype lu par `javap` |
| Un import joker qui apporte un homonyme ne compile pas (`reference to AutoCloseable is ambiguous`) | [Existant vérifié] | trois formes jouées avec `javac` 24.0.1 : joker de paquet, joker et joker statique de type |

## Impact

- **Modules du reactor** : aucun ; garde et auto-test de `scripts/architecture/`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun créé ; une ligne d'ARCH-0087 proposée.
- **Gates à rejouer** : les six `test_check_module_boundaries*.py`, `check-module-boundaries.py`, `python .claude/scripts/run_gates.py --fast`.
- **Plateformes** : lecture de texte, sans comportement propre à Windows ou à Linux.
- **Documentation durable et diagrammes** : docstrings du garde ; traçabilité du dossier `docs/architecture/diagrams/capacites/frontieres-de-modules.md` à l'archivage.

## Questions ouvertes

Aucune.
