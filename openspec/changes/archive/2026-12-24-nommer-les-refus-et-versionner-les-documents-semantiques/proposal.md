# Proposal

## Why

La mise à jour des dossiers de capacité (`completer-les-vues-des-capacites`) a montré quatre exigences en vigueur que le
code ne tient pas. Le propriétaire a décidé le 2026-12-23 de corriger le code et de garder les exigences.

## What Changes

- Un pointeur actif illisible est refusé par un message qui nomme `active.pointer`.
- Un échec de migration PostgreSQL nomme la version de schéma dont l'étape a échoué.
- Une chaîne d'audit stockée altérée est refusée par un message qui la nomme.
- L'index sémantique enregistre la version de ses documents ; une version différente le rend périmé et le fait
  reconstruire, en réutilisant les vecteurs des documents inchangés.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `recherche-semantique` : deux scénarios ajoutés à « Une synchronisation sans changement n'écrit rien »

Les exigences de `persistance-snapshots` et de `controle-tenant-heberge` ne changent pas : seul le code les rejoint.

## Hors périmètre

- Le pointeur actif des empreintes (`FileProjectFingerprintSnapshotStore`), que l'exigence ne vise pas.
- Le contenu et le découpage des documents sémantiques.
- Toute réparation automatique d'un pointeur, d'une base ou d'une chaîne d'audit.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Les refus du pointeur ne nomment pas le fichier | [Existant vérifié] | `minos-storage/src/main/java/com/minos/storage/local/store/ActiveSnapshotRepository.java:95` |
| Un échec de migration donne un message unique | [Existant vérifié] | `minos-storage/src/main/java/com/minos/storage/postgresql/support/PostgresSchemaMigrator.java:63` |
| Une chaîne altérée donne `invalid hosted tenant payload` | [Existant vérifié] | `minos-storage/src/main/java/com/minos/storage/local/store/FileHostedControlPlaneStore.java:190` |
| La version des documents n'est ni stockée ni comparée | [Existant vérifié] | `minos-domain/src/main/java/com/minos/semantic/SemanticVectorStore.java:241` |
| Corriger le code plutôt que les exigences | [Décision] | propriétaire, 2026-12-23 |

## Impact

- **Modules du reactor** : `minos-domain`, `minos-engine`, `minos-storage`, `minos-application`
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : additif, une limitation `SEMANTIC_INDEX_DOCUMENTS_STALE` dans l'état de l'index
- **ADR** : BE-0089, accepté le 2026-12-24, remplace BE-0031 pour le format de l'index en fichiers (point 6)
- **Gates à rejouer** : `check-semantic-retrieval-consistency.py` (chaînes `FORMAT_VERSION = 2` et `index-v2.bin` à mettre à jour), `check-private-io.py`, `check-module-boundaries.py`, scopes JaCoCo de `minos-storage` et `minos-application`
- **Plateformes** : Windows et Linux, sans comportement propre à l'une
- **Documentation durable et diagrammes** : dossiers `persistance-snapshots`, `controle-tenant-heberge`, `recherche-semantique`

## Questions ouvertes

Aucune bloquante.
