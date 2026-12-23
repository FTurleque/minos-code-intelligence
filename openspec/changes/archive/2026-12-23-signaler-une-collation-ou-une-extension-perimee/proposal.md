## Why

L'image pgvector 1.0.0 change de glibc. Sur une base existante, les index sur du texte restent rangés selon l'ancien
ordre et l'extension `vector` reste en 0.8.7, sans diagnostic MINOS (**AUD-DEP-21**). La reprise ne tient que si
l'opérateur lit la section de `docs/user/docker-runtime.md`.

## What Changes

- Les actions `Status` et `Start` du runtime Docker lisent, sur le PostgreSQL géré, la version de collation et celle de l'extension `vector`.
- Un écart affiche un avertissement qui nomme les deux versions et la section à suivre.
- Une lecture impossible est dite telle quelle ; elle ne fait pas échouer l'action.
- `Status` n'échoue plus sur un runtime sans projet exposé et liste chaque montage sur sa ligne (design, D5).

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `distribution-docker` : nouvelle exigence, un écart de collation ou d'extension est signalé.

## Hors périmètre

- La reconstruction automatique des index et la mise à niveau automatique de l'extension : elles bloquent la base.
- Un serveur PostgreSQL externe : la documentation garde ses commandes.
- `minos doctor`, qui n'ouvre pas la base.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Aucun code ne lit `datcollversion` ni `extversion` | [Existant vérifié] | recherche dans `*.java`, `*.ps1`, `*.sh`, `*.py` |
| Le migrateur ne met pas à niveau une extension existante | [Existant vérifié] | `PostgresSchemaMigrator.migrate`, `CREATE EXTENSION IF NOT EXISTS vector` |
| La qualification Docker A → B utilise le stockage local, non PostgreSQL | [Existant vérifié] | design, D6 |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune ; sortie texte du script du runtime Docker, additive
- **ADR** : aucun ; ARCH-0069 inchangé
- **Gates à rejouer** : tests de `scripts/install/`, `check-image-pins.py`, `check-current-docs.py`
- **Plateformes** : Windows PowerShell 5.1 et PowerShell 7, Windows et Linux
- **Documentation durable et diagrammes** : `docs/user/docker-runtime.md`, dossier `distribution-docker`

## Questions ouvertes

Aucune question bloquante.
