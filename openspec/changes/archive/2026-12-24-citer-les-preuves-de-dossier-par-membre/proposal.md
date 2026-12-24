# Proposal

## Why

Les dossiers de capacité citent des lignes de fichiers (`chemin:ligne`) qu'aucun gate ne lit. Chaque pull request qui
insère une ligne dans un fichier cité les décale : six l'étaient de 1 à 9 lignes le 2026-12-23 (**AUD-QUA-32**).

## What Changes

Changement d'outillage et de documentation, partie « Qualité et gouvernance ».

- `check-capability-dossiers.py` refuse une citation de ligne partout dans un dossier.
- Il contrôle un membre cité (`chemin#membre`) dans tout le dossier, plus seulement dans la table de traçabilité.
- Les 91 citations de ligne des dossiers deviennent des membres, ou un texte cité quand le fichier n'a pas de membre.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : une exigence ajoutée sur les citations des dossiers

## Hors périmètre

- Les `chemin:ligne` des designs, propositions, audits et de la mémoire d'agent, relevés datés.
- Le sens d'une preuve : la revue le juge.
- L'en-tête « Relevé au commit » des dossiers dont aucune preuve n'est relue.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| 91 citations de ligne dans les dossiers | [Existant vérifié] | comptage par expression régulière, 2026-12-24 |
| Les 177 membres cités hors traçabilité désignent tous une définition | [Existant vérifié] | fonction `member_problem` du gate appliquée à tout le dossier, 2026-12-24 |
| Seule la table de traçabilité est contrôlée | [Existant vérifié] | `scripts/docs/check-capability-dossiers.py:485` |
| Interdire les lignes plutôt que les contrôler | [Décision] | propriétaire, 2026-12-24 |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `check-capability-dossiers.py` et son auto-test, `check-archived-change-links.py`
- **Plateformes** : Windows et Linux, gate Python
- **Documentation durable et diagrammes** : dossiers de `docs/architecture/diagrams/capacites/`, `docs/developer/openspec-detailed-uml.md`, `.claude/rules/documentation.md`

## Questions ouvertes

Aucune.
