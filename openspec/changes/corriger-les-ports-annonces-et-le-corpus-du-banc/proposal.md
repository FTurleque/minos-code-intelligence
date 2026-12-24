# Proposal

## Why

La campagne `AUDIT-S21-S22` a laissé des textes inexacts et deux défauts d'un script de banc :

- le fichier Compose et le guide pgAdmin disent que pgAdmin publie le seul port du runtime. C'est faux quand
  l'explorateur sémantique est activé, et la spécification ne précise pas ce cas ;
- `openspec/config.yaml` présente la citation `chemin:ligne` comme un second choix, alors qu'un gate la refuse dans les
  dossiers de capacité ;
- `prepare-corpus.ps1` refuse un dossier voisin du dépôt qui partage son préfixe, et n'affiche pas son aide quand le
  dossier d'un outil manque.

## What Changes

- Le scénario pgAdmin dit que le seul port publié est le sien quand son profil est le seul activé ; un second scénario
  couvre pgAdmin et l'explorateur activés ensemble, avec son test.
- Le commentaire Compose, le guide pgAdmin, la consigne OpenSpec et l'en-tête du dossier `indexation-java-via-wsl`
  disent ce qui est.
- `prepare-corpus.ps1` compare des dossiers entiers et donne son message d'aide dans les deux cas d'outil manquant.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `distribution-docker` : ports publiés quand pgAdmin et l'explorateur sont activés

## Hors périmètre

- Les services, ports et réseaux eux-mêmes : seul un commentaire du fichier Compose change.
- Un test permanent de `prepare-corpus.ps1`, script lancé à la main : il demanderait une étape de workflow.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| `minos-explorer` et `minos-pgadmin` publient chacun un port sur la boucle locale | [Existant vérifié] | `docker/compose-mcp.connected.yaml`, clés `ports` des deux services |
| Le dossier `distribution-docker` décrit déjà les deux ports | [Existant vérifié] | `docs/architecture/diagrams/capacites/distribution-docker.md`, vue de déploiement |
| Un dossier voisin est refusé à tort, et l'aide manque quand un dossier d'outil est absent | [Existant vérifié] | copie du script exécutée dans un faux dépôt, 2026-12-24 |
| Traiter les suites constatées dans un sprint de la campagne | [Décision] | propriétaire, 2026-12-24 |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun ; SEC-0074 et ARCH-0069 ne parlent pas de ces ports
- **Gates à rejouer** : `check-compose-limits.py`, `check-image-pins.py`, `check-capability-dossiers.py`, `test_mcp_lifecycle_pgadmin.py`
- **Plateformes** : `docker compose config` sous Linux et Windows ; `prepare-corpus.ps1` sous Windows seulement
- **Documentation durable et diagrammes** : dossiers `distribution-docker` et `indexation-java-via-wsl`

## Questions ouvertes

Aucune.
