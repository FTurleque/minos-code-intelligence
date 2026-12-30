# Proposal

## Why

L'installeur Windows réécrivait entièrement `config/minos.properties` à chaque passage : les réglages ajoutés à la main étaient perdus, et le stockage pouvait revenir à `local`. Le propriétaire a décidé de préserver les clés que l'installeur ne gère pas, et de ne pas revenir à `local` sans choix explicite.

## What Changes

- Les trois écrivains du fichier (dossier natif, base Docker, services Docker gérés) conservent les lignes qu'ils ne gèrent pas.
- `-StorageBackend` n'a plus de valeur par défaut : sans choix, le stockage enregistré est conservé.
- L'installeur ne transmet le stockage que depuis une page affichée, et présélectionne ce que dit le fichier natif.
- Un fichier illisible par MINOS et une base Docker non gérée sans choix sont refusés.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities
- `installeur-windows` : deux exigences ajoutées sur la conservation des réglages et du stockage.

## Hors périmètre

- La recherche sémantique reste celle de l'assistant (mode Standard : désactivée).
- Un lancement manuel de `configure-m30-docker-services.ps1` sans `-StorageBackend` écrit toujours `local`.
- La saisie de l'URL et du mot de passe PostgreSQL dans l'assistant ne change pas.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Préserver les clés non gérées, pas de retour à `local` sans choix | [Décision] | propriétaire, suites de la campagne AUDIT-S33-S39 |
| Trois scripts écrivent le fichier | [Existant vérifié] | `scripts/install/configure-runtime-settings.ps1`, `docker/scripts/configure-docker-mcp.ps1`, `docker/scripts/configure-m30-docker-services.ps1` |

## Impact

- **Modules du reactor** : aucun.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune ; les scripts d'installation gagnent la valeur vide de `-StorageBackend`.
- **ADR** : aucun.
- **Gates à rejouer** : `check-twin-script-functions.py` et son auto-test, `check-post-mne.py`, `verify-installer-template.ps1`.
- **Plateformes** : Windows seulement (l'installeur).
- **Documentation durable et diagrammes** : dossier `installeur-windows`, pages `docs/user/`, notes de version.

## Questions ouvertes

Non bloquante : appliquer la même règle à la recherche sémantique ? Recommandation : oui, par un changement suivant.
