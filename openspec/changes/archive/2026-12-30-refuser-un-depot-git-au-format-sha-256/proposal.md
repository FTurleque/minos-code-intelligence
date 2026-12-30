# Proposal

## Why

Git accepte deux formats d'identifiants d'objets, SHA-1 et SHA-256. La bibliothèque Git de MINOS ne lit que le premier. Sur un dépôt SHA-256, `minos git-activity` échoue aujourd'hui avec un message interne et un identifiant tronqué, et un dépôt SHA-256 sans commit est même accepté comme un dépôt vide. L'utilisateur ne peut pas savoir que la cause est le format.

La lecture complète est bloquée en amont : JGit 8.0.0, dernière version publiée, reste limité à SHA-1. Ce changement livre donc un refus clair, et un test qui signalera le jour où la lecture deviendra possible (étape 10 de la feuille de route, GIT-OID-01).

## What Changes

Type : fonctionnel. Partie touchée : « Git et indexation distante », puis « Surfaces et contrats » pour le message du MCP.

- Le format d'objets du dépôt est lu juste après le contrôle du propriétaire, avant tout objet Git.
- Un format autre que SHA-1 est refusé par un message qui le nomme, sans chemin ni compte, sur la CLI, l'API Java, le MCP et la voie distante.
- `remote materialize` et `remote index` refusent un `--commit` de 64 caractères par un message dédié, avant tout accès réseau.
- Un test sentinelle échoue le jour où la version embarquée de JGit lit un dépôt SHA-256.
- Un test compare les révisions rendues pour un dépôt SHA-1 à celles de l'exécutable Git.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `analyse-git` : quatre exigences ajoutées ; le refus du MCP est modifié, avec un scénario de plus.

## Hors périmètre

- Lire un dépôt SHA-256. Ni l'exécutable `git` du poste, ni un lecteur propre à MINOS ne sont introduits.
- Le format de références `reftable`, autre extension de Git.
- Le format des artefacts distribués et du cache distant, qui portent un commit SHA-1 et restent inchangés.
- L'indexation : elle n'ouvre pas le dépôt Git, un projet dont le dépôt est en SHA-256 s'indexe comme avant.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| JGit 7.8.1 est la version embarquée | [Existant vérifié] | `pom.xml:63` |
| JGit 7.8.1 et 8.0.0 fixent l'identifiant à 20 octets | [Existant vérifié] | `org/eclipse/jgit/lib/Constants.java`, `OBJECT_ID_LENGTH`, lu dans les sources de 7.8.1 et au tag de 8.0.0 |
| Sur un dépôt SHA-256, JGit 7.8.1 ouvre le dépôt puis rend un identifiant tronqué à 40 caractères | [Existant vérifié] | essai du 2026-12-28 avec Git 2.51.0, relevé dans le design |
| L'indexation locale n'emploie pas le port Git | [Existant vérifié] | seuls lecteurs du port : `LocalProjectGitQuery`, `ProjectHotspotService`, `LocalMinosMultiRepositoryApi` |
| Refus clair maintenant, avec un test sentinelle | [Décision] | propriétaire, 2026-12-28 |
| Une date de sortie d'un JGit capable de lire SHA-256 | [Question] | aucune annonce trouvée ; le ticket amont `eclipse-jgit/jgit#73` est ouvert |

## Impact

- **Modules du reactor** : `minos-integration-git` (contrôle), `minos-domain` (type d'exception, à côté d'`ActivityReport`), `minos-engine` (message de `RemoteRepositoryRequest`), `minos-mcp` (texte du refus). Tests dans ces modules et dans `minos-app`.
- **Surfaces publiques** : CLI `git-activity`, `hotspots`, `remote materialize`, `remote index` ; API Java `LocalMinosMultiRepositoryApi` ; MCP `minos_git_activity`. Seuls des messages d'échec changent ; un dépôt SHA-256 sans commit passe d'un succès trompeur à un refus. Plugin IntelliJ : affiche le message de la CLI, sans changement. NEXUS : non concerné.
- **ADR** : aucun nouveau, aucun remplacé. SEC-0083 (ouverture de confiance) et SEC-0070 § 1 (commit SHA-1 complet) sont respectés.
- **Gates à rejouer** : `scripts/architecture/check-module-boundaries.py` (règle A11, liste des types du moteur nommés par une surface : inchangée), `scripts/quality/check-remote-distributed-consistency.py`, qui exige la chaîne `40-character Git SHA-1` et le motif `[0-9a-fA-F]{40}` (conservés), `scripts/quality/check-jacoco.py` (zone Git), `scripts/docs/check-capability-dossiers.py`.
- **Plateformes** : identique sous Windows et Linux.
- **Documentation durable et diagrammes** : dossier `docs/architecture/diagrams/capacites/analyse-git.md`, pages citées dans le design, feuille de route.
- **Autres changements** : `borner-la-memoire-des-lectures-d-un-depot-analyse` touche le même module (`GitIntelligenceService`) et `garder-les-frontieres-des-e-s-et-de-jgit` le gate de l'ouverture Git. Aucun ordre n'est imposé avec eux ; le second intégré reprend la branche de campagne et rejoue les tests de `minos-integration-git`. `rendre-la-sante-d-un-depot` vient après : son rapport traduit ce refus. L'exigence sur le sujet des commits n'est pas touchée ici.

## Questions ouvertes

Aucune pour le propriétaire. La réouverture de l'étape dépend de JGit et est signalée par le test sentinelle.
