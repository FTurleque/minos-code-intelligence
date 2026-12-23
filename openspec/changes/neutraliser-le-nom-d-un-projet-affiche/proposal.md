## Why

La sortie texte de `minos doctor`, `project` et `index-status` écrit le nom d'un projet sans neutraliser ses
caractères de contrôle (**AUD-SEC-22**). Un nom qui contient une séquence d'échappement est exécuté par le terminal, et
un saut de ligne fabrique une fausse ligne `verdict: READY`.

## What Changes

- Toute sortie texte de la CLI qui affiche le nom d'un projet remplace les caractères de contrôle par `_`.
- La sortie JSON ne change pas : elle échappe déjà ces caractères.
- Un nom ordinaire, accents et espaces compris, s'affiche à l'identique.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `surfaces-publiques` : nouvelle exigence, le nom d'un projet n'agit pas sur le terminal.

## Hors périmètre

- Le refus de ces caractères à l'inscription : un registre existant peut déjà les contenir.
- Les autres valeurs affichées par la CLI.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le nom n'est contrôlé que pour NUL et la taille | [Existant vérifié] | `ProjectRegistryLimits.requireName` |
| `DegradedEntry.printable` applique déjà ce remplacement | [Existant vérifié] | `minos-domain/src/main/java/com/minos/domain/registry/DegradedEntry.java` |
| D'autres sorties texte écrivent ce nom brut | [Existant vérifié] | table du design |

## Impact

- **Modules du reactor** : `minos-cli`, `minos-application` (rendu d'architecture)
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : CLI texte seulement ; JSON, API Java et MCP inchangés
- **ADR** : aucun (ARCH-0016 : le contrat JSON ne change pas)
- **Gates à rejouer** : `check-module-boundaries.py`, `check-comment-language.py`, scopes JaCoCo des modules touchés
- **Plateformes** : Windows et Linux — même remplacement
- **Documentation durable et diagrammes** : dossier `surfaces-publiques`

## Questions ouvertes

Aucune question bloquante.
