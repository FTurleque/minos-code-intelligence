## Why

`remove-project-mount` devait nommer les projets encore inscrits dont il retire le montage. Cette ligne ne sort jamais :
la lecture du registre refuse une table de montages, et la commande ignore ce refus. Le défaut est noté dans les limites
du sprint 20 de l'audit `docs/project/audits/2026-11-15/`.

## What Changes

- Le retrait d'un montage nomme chaque projet encore inscrit sous ce montage.
- Si les projets ne peuvent pas être listés, le retrait reste acquis et une ligne sans chemin le dit.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `distribution-docker` : nouvelle exigence, le retrait d'un montage nomme les projets encore inscrits.

## Hors périmètre

- La liste des projets stockés dans PostgreSQL, que l'amorce Docker n'atteint pas : ce cas donne la ligne neutre.
- Une liste partielle quand une inscription est illisible.
- Le retrait de l'inscription ou de l'index d'un projet.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| La lecture du registre refuse une table de montages | [Existant vérifié] | table du design |
| Les projets restent inscrits après le retrait | [Exigence] | distribution-docker › Retirer un projet Docker retire son montage sans perdre son index |
| Un projet nommé l'est sans caractère de contrôle | [Exigence] | surfaces-publiques › Le nom d'un projet n'agit pas sur le terminal |

## Impact

- **Modules du reactor** : `minos-engine` (port `ProjectPathMappings`), `minos-storage`, `minos-application`, `minos-cli`
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : sortie texte de l'amorce Docker, additive
- **ADR** : aucun (ARCH-0042 et SEC-0075 sont respectés sans amendement)
- **Gates à rejouer** : `run_gates.py --fast`
- **Plateformes** : Windows et Linux — même comportement
- **Documentation durable et diagrammes** : `docs/user/docker-runtime.md`, dossier `distribution-docker` à l'archivage

## Questions ouvertes

Aucune.
