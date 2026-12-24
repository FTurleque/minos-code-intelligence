# Tasks

## 1. Pointeur actif

- [x] 1.1 Rouge : dans `ActivePointerCorruptionTest`, exiger `active.pointer` et l'absence de chemin dans chaque refus (vide, tronqué, version inconnue, octets en trop, fichier non régulier) (`persistance-snapshots` › Un pointeur actif illisible fait échouer l'ouverture de façon explicite)
- [x] 1.2 Correction dans `ActiveSnapshotRepository` ; aligner `ActiveSnapshotPointerBytesTest`, `SnapshotPersistenceComponentsTest` et `FileSymbolSnapshotStoreSymlinkTest` ; chercher les anciens messages dans `scripts/`
- [x] 1.3 Preuve : `./mvnw -B -ntp -pl minos-storage -am test` ; clore E2 du dossier `persistance-snapshots`

## 2. Migration PostgreSQL

- [x] 2.1 Rouge : test d'une étape en échec qui exige la version dans le message, `schema_version` inchangé et aucun texte SQL (`persistance-snapshots` › Une base PostgreSQL peuplée migre jusqu'à la version courante sans perte)
- [x] 2.2 Correction : boucle d'étapes dans `PostgresSchemaMigrator` ; vérifier l'annulation de la transaction quand l'étape lève une `IOException` ; garder le message générique d'un serveur injoignable
- [x] 2.3 Preuve : tests PostgreSQL du module `minos-storage` ; clore E3 du dossier

## 3. Chaîne d'audit

- [x] 3.1 Rouge : dans les tests de refus de `FileHostedControlPlaneStore`, un événement retiré et deux événements permutés exigent `altered hosted audit chain` ; un rôle invalide garde `invalid hosted tenant payload` (`controle-tenant-heberge` › Une chaîne d'audit stockée altérée est refusée à la lecture)
- [x] 3.2 Correction : exception de chaîne dans `HostedTenantState`, reconnue par `FileHostedControlPlaneStore`
- [x] 3.3 Preuve : `./mvnw -B -ntp -pl minos-storage -am test` ; clore E2 du dossier `controle-tenant-heberge` ; revue par l'agent `minos-security-reviewer` (2026-12-24 : verdict favorable, aucun défaut critique, élevé ni moyen)

## 4. Version des documents sémantiques

- [x] 4.1 Rouge : dans `SemanticSynchronizeCostTest`, une version différente reconstruit les documents et ne demande d'embedding que pour les contenus changés ; l'état lu avant est `STALE` avec `SEMANTIC_INDEX_DOCUMENTS_STALE` (`recherche-semantique` › Une synchronisation sans changement n'écrit rien)
- [x] 4.2 Rouge : un index local de format 1 ou 2 et une ligne PostgreSQL de schéma 6 se lisent en version 1
- [x] 4.3 Correction : `documentVersion` dans `IndexSnapshot` et `IndexMetadata`, constante de `SemanticDocumentFactory`, comparaison dans `SemanticIndexService`
- [x] 4.4 Correction : format local 3, schéma PostgreSQL 7 ; mettre à jour `check-semantic-retrieval-consistency.py` et son auto-test, et les tests qui écrivent les versions 1 à 6
- [x] 4.5 Garde : test des sommes attendues d'une fixture, en échec si le contenu change sans la version
- [x] 4.6 Preuve : `./mvnw -B -ntp -pl minos-storage,minos-application -am test` ; reporter les vues du design dans le dossier `recherche-semantique` et l'entité-relation dans `persistance-snapshots` ; clore E1

## 5. Clôture

- [x] 5.1 Mettre à jour la matrice de traçabilité du design avec les tests écrits
- [x] 5.2 Dossiers durables ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [x] 5.3 `openspec validate --all --strict`, `python .claude/scripts/run_gates.py --fast`, `archgate check`
- [x] 5.4 Lister les documents à mettre à jour avant archivage : notes de version (schéma 7), STATUS si nécessaire. Faits : `docs/user/release-notes/unreleased.md`, `docs/user/production-installation.md`, `docs/user/README.md`, `docs/user/docker-runtime.md` et les guides sémantiques de `docs/developer/`. À la fusion : une entrée de STATUS

## Workflow follow-up

- Archiver après revue, puis vérifier que les specs gardent leur section `## Documentation liée`.
