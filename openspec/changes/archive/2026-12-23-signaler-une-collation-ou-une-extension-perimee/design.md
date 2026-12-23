## Contexte

Constat AUD-DEP-21 de l'audit `docs/project/audits/2026-11-15/`. Aucune dépendance entre modules ne change (ARCH-0068).

## État vérifié au HEAD

[Existant vérifié] au commit `ae1ec65a1` (`origin/main`).

| Élément | Emplacement |
|---|---|
| Action `Status`, sans lecture de la base | `docker/scripts/mcp-lifecycle.ps1` |
| Recherche du conteneur géré | `Test-ManagedPostgresql`, `Get-RunningServiceContainer` |
| Exécution de SQL dans le conteneur | `Invoke-ManagedPostgresSql`, qui ne rend que les erreurs |
| Reprise manuelle | `docs/user/docker-runtime.md`, « Mise à jour d'une installation existante : image PostgreSQL » |

## Décisions

### D1 — Signaler, ne pas réparer

[Décision] Propriétaire, 2026-12-23 : avertir seulement. `REINDEX` bloque les tables et peut durer : l'opérateur choisit le moment. MINOS affiche l'écart et la
section, rien de plus.

### D2 — Une lecture dans le conteneur géré

[Proposition] Une requête en lecture seule compare `datcollversion` à `pg_database_collation_actual_version(oid)` et
`extversion` à `default_version` de `pg_available_extensions`. Elle passe par `psql` dans le conteneur, sans mot de passe en
argument ni dans la sortie.

### D3 — L'avertissement ne bloque pas

[Proposition] Base externe, stockage local ou conteneur arrêté : aucune lecture. Lecture en échec : une ligne dit que la
vérification n'a pas eu lieu, sans message interne.

### D4 — Choix faits à la réalisation

- **Base lue** : celle de MINOS (`MINOS_POSTGRES_DATABASE`, `MINOS_POSTGRES_USER` du `.env` du runtime, défaut `minos`), pas `postgres`.
- **Session** : socket local du conteneur, SQL sur l'entrée standard, `default_transaction_read_only=on` et `statement_timeout=5000`
  par `PGOPTIONS`, `psql -w` (jamais de demande de mot de passe). La sortie d'erreur est écartée : PostgreSQL y écrit son propre
  avis à chaque connexion à une base périmée, ce que Windows PowerShell 5.1 changerait en exception.
- **Version de collation non enregistrée** (`datcollversion` NULL) : si l'image en donne une, une ligne neutre dit que la version n'a
  pas été comparée ; si aucune des deux n'existe (locale `C`), rien à comparer, rien d'affiché. Aucun écart n'est affirmé sans deux versions.
- **Extension `vector` non installée** : aucun message ; MINOS la crée à la version de l'image.
- **Réponse inattendue** : toute ligne hors du format `nom|version|version` vaut lecture impossible ; rien d'elle n'est affiché.
- **Conteneur géré arrêté** : aucune requête, une ligne neutre le dit. Silencieux seulement sans PostgreSQL géré.
- **`Start`** : l'action ne démarre pas PostgreSQL. La requête est rejouée seulement quand `psql` rend 2 (connexion refusée, serveur qui
  démarre), cinq essais espacés d'une seconde, soit quatre secondes d'attente au plus ; `Status` ne fait qu'un essai.
- **Code de sortie** : `$LASTEXITCODE` est rendu tel qu'il était, des scripts appelants le lisent.

### D5 — Correction nécessaire de la liste des montages de `Status`

[Existant vérifié] Le premier test rouge a montré que `Status` échouait, avant tout diagnostic, sur un runtime sans projet exposé :
`@(Get-ProjectMountStates)` enveloppait un tableau déjà rendu entier (« Project mounts (1 of 64) », puis propriété `Available`
introuvable). Avec plusieurs montages, ils étaient comptés pour un seul. L'enveloppe est retirée : sans cela, l'exigence ne tient pas pour
un runtime sans projet.

### D6 — Ce que la qualification Docker couvre

[Existant vérifié] `scripts/ci/qualify-docker-upgrade.ps1` ne cite ni PostgreSQL ni `configure-m30-docker-services.ps1` : il passe
par `Install` puis `Start` de `mcp-lifecycle.ps1` (`:350`, `:365`, `:440`, `:444`), qui posent `compose-mcp.prod.yaml`, sans service
PostgreSQL. La qualification A → B porte donc sur le stockage local ; elle ne prouve rien sur une base existante ni sur ce diagnostic.

[Existant vérifié] L'installateur ne passe pas par `Start` quand le stockage est PostgreSQL (`docker/scripts/configure-docker-mcp.ps1:236`) :
l'avertissement paraît au `Status` ou au `Start` suivant. La page utilisateur le dit.

## Qualification des capacités

Qualifiée pour le PostgreSQL géré par le runtime Docker ; non supportée pour un serveur externe, et dit ainsi dans la documentation.

## Vérification

Tests à doublure de `docker`, sur le modèle de `scripts/install/test_mcp_lifecycle_query_image.py`. La requête est
aussi jouée sur un conteneur de test (`scripts/dev/start-test-postgres.ps1`) dont `datcollversion` est altérée, jamais sur
l'installation du propriétaire.

Relevé du 2026-12-23, conteneur `minos-test-postgres` (image épinglée `1.0.0-pg17`), fonctions et requête extraites du script,
sous Windows PowerShell 5.1.19041 et PowerShell 7.6.11, mêmes résultats :

| État de la base `minos` | Réponse de la requête | Affichage |
|---|---|---|
| neuve, sans extension | `collation\|2.41\|2.41` | rien |
| neuve, extension créée | `collation\|2.41\|2.41`, `vector\|1.0.0\|1.0.0` | rien |
| `datcollversion` mise à 2.36 | `collation\|2.36\|2.41`, `vector\|1.0.0\|1.0.0` | avertissement 2.36 / 2.41 |
| et `extversion` mise à 0.8.7 | `collation\|2.36\|2.41`, `vector\|0.8.7\|1.0.0` | deux avertissements |
| `datcollversion` NULL | `collation\|\|2.41`, `vector\|0.8.7\|1.0.0` | « collation version not compared » et l'avertissement `vector` |

`CREATE TABLE` dans la même session est refusé : « cannot execute CREATE TABLE in a read-only transaction ». Lecture : 116 à 195 ms.
Le conteneur a été retiré par `start-test-postgres.ps1 -Stop`. Les versions ont été altérées dans le catalogue : aucune base créée par
une image 0.8.7 réelle n'a été ouverte.

La suite complète `run_gates.py` (plus de dix minutes) n'est pas jouée dans cette branche : la tâche 2.2 cite ce qui l'est, le pilote
rejoue la suite après intégration.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| distribution-docker › Un écart de collation ou d'extension du PostgreSQL géré est signalé | Collation périmée | D1, D2 | 1.2, 1.3, 1.4 | `scripts/install/test_mcp_lifecycle_pgadmin.py#VersionCheckTests.test_a_stale_collation_is_reported_with_both_versions_and_the_section`, rouge avant la correction |
| idem | Extension périmée | D2 | 1.2, 1.3, 1.4 | `scripts/install/test_mcp_lifecycle_pgadmin.py#VersionCheckTests.test_a_stale_vector_extension_is_reported_with_both_versions`, rouge avant la correction |
| idem | Versions égales | D2, D5 | 1.2, 1.3 | `scripts/install/test_mcp_lifecycle_pgadmin.py#VersionCheckTests.test_equal_versions_print_no_version_warning`, rouge avant la correction |
| idem | Lecture impossible | D3, D4 | 1.2, 1.3 | `scripts/install/test_mcp_lifecycle_pgadmin.py#VersionCheckTests.test_a_failed_read_is_said_without_its_message_and_does_not_fail_the_action`, rouge avant la correction |
| idem | Aucun PostgreSQL géré | D3, D5 | 1.2, 1.3 | `scripts/install/test_mcp_lifecycle_pgadmin.py#VersionCheckTests.test_without_a_managed_postgresql_no_query_is_sent`, rouge avant la correction par D5 seulement |

## Questions ouvertes

Aucune.
