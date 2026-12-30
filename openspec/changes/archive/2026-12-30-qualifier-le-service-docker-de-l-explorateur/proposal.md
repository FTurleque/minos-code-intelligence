# Proposal

## Why

Le fichier Compose connecté livre un service `minos-explorer` que rien ne qualifie. Il n'a été relevé qu'à la main, sur Docker Desktop, avec un `MINOS_HOME` vide ; ni index réel, ni PostgreSQL géré, ni hôte Linux. La documentation le dit « non qualifié ». L'étape 8 de la feuille de route demande cette qualification.

## What Changes

Type : outillage de qualification. Partie touchée : « Distribution ».

- La qualification de l'image de release démarre le service `minos-explorer` du vrai fichier Compose, avec le PostgreSQL géré et un index `local-hash`, puis lit la page et l'API.
- Elle prouve que l'index lu est bien dans PostgreSQL : sans configuration, MINOS emploierait le stockage local.
- Elle contrôle ce que Docker applique réellement au conteneur : port publié, montages, droits, journal.
- Ces contrôles sont des fonctions testées sans Docker, sur des descriptions de conteneur volontairement fautives.
- Le jeton de session n'est ni affiché ni conservé dans les preuves.
- La documentation dit que l'outil de qualification existe ; le service reste « non qualifié » jusqu'à une exécution verte et une décision du propriétaire.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `distribution-docker` : trois exigences ajoutées.

## Hors périmètre

- La sortie réseau du conteneur, acceptée par le propriétaire le 2026-11-13 (ARCH-0082).
- Ollama et un modèle d'embeddings appris ; pgAdmin ; le Compose hors ligne, qui n'a pas ce service.
- Rendre le workflow de qualification exigé pour fusionner.
- Des mesures de performance dans le conteneur (voir `mesurer-l-explorateur-sur-un-index-reel-et-sous-linux`).
- Un essai automatique sur Docker Desktop pour Windows : relevé manuel.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le service est déclaré, arrêté par défaut, publié sur `127.0.0.1` | [Existant vérifié] | `docker/compose-mcp.connected.yaml:111-173` |
| La qualification de release ne démarre ni ce service, ni PostgreSQL, ni Compose | [Existant vérifié] | `scripts/ci/qualify-docker-release.sh`, aucune occurrence |
| Le service n'est relevé qu'avec un `MINOS_HOME` vide sous Docker Desktop | [Existant vérifié] | `docs/user/docker-runtime.md`, section « Service optionnel `minos-explorer` » |
| L'effet réel des bornes du journal n'a pas été observé sur un conteneur | [Existant vérifié] | tâche 4.3 non cochée de `openspec/changes/archive/2026-11-19-fiabiliser-la-surface-de-l-explorateur/tasks.md` (AUD-SEC-02) |
| Le fichier Compose ne transmet pas le backend ; sans `config/minos.properties`, le stockage est `local` | [Existant vérifié] | `docker/compose-mcp.connected.yaml:179-194`, `minos-engine/src/main/java/com/minos/storage/StorageBackendConfiguration.java`, méthode `resolve` |
| Un index `local-hash` suffit à prouver le service | [Proposition] | le provider est déterministe et sans réseau ; il ne dit rien de la pertinence |

## Impact

- **Modules du reactor** : `minos-app`, tests de contrat `M29Docker*` seulement.
- **Surfaces publiques** : aucune.
- **ADR** : aucun nouveau, aucun modifié. ARCH-0082 et ARCH-0017 respectés ; le service reste « non qualifié », condition sous laquelle ARCH-0082 accepte sa sortie réseau.
- **Gates à rejouer** : `scripts/quality/check-compose-limits.py`, `check-image-pins.py`, `check-workflow-pins.py`, `check-ci-wiring.py`, `scripts/docs/check-capability-dossiers.py`.
- **Plateformes** : la qualification automatique est sous Linux ; ses contrôles purs sont testés sur les deux systèmes ; Docker Desktop reste manuel.
- **Documentation durable et diagrammes** : dossier `distribution-docker.md`, `docs/user/docker-runtime.md`, `STATUS.md`, `ROADMAP.md`.
- **Autres changements** : indépendant de `mesurer-l-explorateur-sur-un-index-reel-et-sous-linux` ; les deux écrivent dans `STATUS.md` et `ROADMAP.md`, le second intégré reprend le texte du premier.

## Questions ouvertes

Aucune.
