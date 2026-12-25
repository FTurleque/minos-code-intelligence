# Proposal

## Why

La documentation et la spec disent que l'installation d'un runtime PostgreSQL à racine unique échoue avant toute
modification. C'est faux quand l'hôte ne peut pas lire la racine de données, ou quand un fichier écrit sa valeur sous une
autre forme de la syntaxe Properties : les fichiers du runtime sont alors déjà remplacés (**AUD-QUA-33**).

## What Changes

- La garde précoce de `mcp-lifecycle.ps1` et celle de `configure-docker-mcp.ps1` (installeur) lisent les formes sur une ligne que Java accepte pour les deux valeurs.
- La spec et les deux pages utilisateur disent le cas où l'hôte ne lit pas la racine de données : ce qui a changé et où est la sauvegarde.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `distribution-docker` : « La migration d'une racine unique stockée dans PostgreSQL est refusée » distingue les deux cas
- `distribution-docker` : « Une racine unique migre vers un montage par projet inscrit » dit ce qu'une inscription illisible laisse en place

## Hors périmètre

- Interroger le conteneur avant toute écriture : il faudrait lancer une image avant d'avoir vérifié l'installation.
- Migrer un runtime PostgreSQL à racine unique : la limite reste déclarée.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| La garde rend la main quand l'hôte ne lit pas le fichier | [Existant vérifié] | `docker/scripts/mcp-lifecycle.ps1:445` |
| Le refus tardif dit que les fichiers du runtime sont remplacés | [Existant vérifié] | `docker/scripts/mcp-lifecycle.ps1:462-463` |
| L'installeur a sa propre garde, de même forme, avant de réécrire le stockage en `local` | [Existant vérifié] | `docker/scripts/configure-docker-mcp.ps1#PreviousPostgresql` |
| Écrire l'exception plutôt que démarrer un conteneur | [Décision] | première option de l'action du constat AUD-QUA-33 |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : SEC-0075 respecté, aucun ADR touché
- **Gates à rejouer** : `scripts/install/test_mcp_lifecycle_query_image.py`, `scripts/install/test_docker_script_contexts.py`, `check-twin-script-functions.py`, `check-current-docs.py`
- **Plateformes** : Windows et Linux ; Windows PowerShell 5.1 et PowerShell 7
- **Documentation durable et diagrammes** : `docs/user/docker-runtime.md`, `docs/user/troubleshooting.md`, dossier `distribution-docker`

## Questions ouvertes

Aucune.
