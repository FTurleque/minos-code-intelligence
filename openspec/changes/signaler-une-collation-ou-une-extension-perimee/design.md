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

## Qualification des capacités

Qualifiée pour le PostgreSQL géré par le runtime Docker ; non supportée pour un serveur externe, et dit ainsi dans la documentation.

## Vérification

Tests à doublure de `docker`, sur le modèle de `scripts/install/test_mcp_lifecycle_query_image.py`. La requête est
aussi jouée sur un conteneur de test (`scripts/dev/start-test-postgres.ps1`) dont `datcollversion` est altérée, jamais sur
l'installation du propriétaire.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| distribution-docker › Un écart de collation ou d'extension du PostgreSQL géré est signalé | Collation périmée | D1, D2 | 1.2, 1.3 | à compléter |
| idem | Extension périmée | D2 | 1.2, 1.3 | à compléter |
| idem | Versions égales | D2 | 1.2 | à compléter |
| idem | Lecture impossible | D3 | 1.2, 1.3 | à compléter |
| idem | Aucun PostgreSQL géré | D3 | 1.2 | à compléter |

## Questions ouvertes

Aucune.
