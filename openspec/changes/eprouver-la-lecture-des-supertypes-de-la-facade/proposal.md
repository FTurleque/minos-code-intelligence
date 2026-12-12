# Proposal

## Why

**AUD-TST-17** (Faible, Tests), audit du 15 novembre 2026, vérification du 6 décembre (`docs/project/audits/2026-11-15/ETAT-2026-12-06.md`), sprint 15, seconde moitié du constat : dans la lecture des supertypes de la façade (`scripts/architecture/module_boundary_facade.py`), sept mutants, notés (a) à (g), laissent verts les 434 auto-tests du garde de frontières. Le comportement est correct, mais rien ne le protège : une régression refuserait une déclaration Java valide, ou accepterait un texte qui ne compile pas.

## What Changes

- L'auto-test de la façade gagne un cas isolé par mutant, dont un huitième trouvé à la relecture, (h), la virgule lue entre deux arguments de type : joker borné dans un argument de type, interface générique à un ou deux arguments, blanc avant les paramètres de type, nom qui finit ou commence par un mot-clé de clause, clause `permits`, chevron fermant compensé par un ouvrant placé plus loin.
- Le comportement du garde, déjà correct, devient une exigence écrite.

Le garde, ses tables et ses messages ne changent pas.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `frontieres-de-modules` : une exigence ajoutée, sur la lecture des clauses de supertypes sans refus à tort.

## Hors périmètre

- La première moitié d'AUD-TST-17 (deux mutants de la lecture de `git config` par le garde de push), portée par un autre changement du sprint 15.
- La réserve « `FACADE_SUPERTYPES` est lue par nom simple » : un type du même package homonyme de `AutoCloseable` passe pour l'interface du JDK. C'est une limite déclarée dans la docstring de `check_minos_application_accessors` ; elle n'est ni fermée ni élargie ici.
- Les autres limites déclarées de la lecture de source (type membre hérité sans import, identificateur à caractère ignoré, type nommé dans une annotation).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Les sept mutants survivent aux 434 auto-tests | [Existant vérifié] | rejoués un par un sur une copie de `ab708c62` (design, « État vérifié au HEAD ») |
| Aucune déclaration Java valide éprouvée ici n'est refusée à tort au HEAD | [Existant vérifié] | les cas ajoutés passent sans modifier le garde ; formes compilées par `javac --release 21` |
| `implements Comparable<? extends Number>`, cas vert proposé par la fiche, n'est pas du Java valide | [Existant vérifié] | `javac` : `unexpected type` ; remplacé par un joker à une profondeur légale (design, Écarts) |
| Le mutant (f) peut être déclaré équivalent | Écarté | le nom écrit dans le message de refus change ; il est tué |

## Impact

- **Modules du reactor** : aucun ; un auto-test de `scripts/architecture/`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun créé ni amendé ; ARCH-0087 décrit déjà la règle.
- **Gates à rejouer** : `test_check_module_boundaries_facade.py`, `test_check_module_boundaries.py` et ses voisins, `check-module-boundaries.py`, `check-ci-wiring.py`, `check-single-execution.py`.
- **Plateformes** : lecture de texte, identique sous Windows et Linux.
- **Documentation durable et diagrammes** : ligne de traçabilité du dossier `docs/architecture/diagrams/capacites/frontieres-de-modules.md`, ajoutée à l'archivage.

## Questions ouvertes

Aucune.
