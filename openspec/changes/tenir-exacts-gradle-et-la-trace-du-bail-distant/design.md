## Contexte

Changement de documentation et de gate, sans code de production ni frontière de module (ARCH-0068 non concerné).
Deux constats Faibles réunis : ils corrigent des écritures fausses de la documentation courante et se vérifient
par des lectures de fichiers. AUD-QUA-26 ne change aucune exigence ; un changement séparé n'aurait porté aucun
delta.

## État vérifié au HEAD

[Existant vérifié] au commit `48c3a4484` (`origin/main`).

| Fait | Preuve |
|---|---|
| Le relevé daté de l'état du produit écrit « Docker 29.9.4 » | `docs/project/governance/STATUS.md:291` |
| La méthode d'audit écrit « 9.6.1 à l'origine, 9.9.3 aujourd'hui », le wrapper est à 9.9.4 | `docs/developer/quality/code-audit.md:184` ; `minos-intellij/gradle/wrapper/gradle-wrapper.properties:4` |
| La version de Gradle n'est lue que dans deux fichiers | `scripts/quality/check-toolchain-baseline.py:204` |
| La liste fermée des documents courants compte six pages | `scripts/quality/check-toolchain-baseline.py:662` |
| La page de montée de dépendance recopie « Gradle 9.9.4 », hors de cette liste | `.claude/skills/minos-dependency-update/SKILL.md:8` |
| La ligne du dossier ne cite que les deux tests PostgreSQL de l'attente | `docs/architecture/diagrams/capacites/persistance-snapshots.md:324` |
| La tâche 2.3 « ajouter la ligne de traçabilité » est cochée | `openspec/changes/archive/2026-12-14-synchroniser-les-tests-de-bail-par-un-signal/tasks.md:13` |

Mutation rejouée sur une copie du HEAD (une version de Gradle remplacée à la fois, code de sortie du gate) :
`STATUS.md:287` et `:320`, `ROADMAP.md:132`, `code-audit.md:184` et la page de montée de dépendance rendent 0 ;
`TOOLCHAIN_POLICY.md:21` et `AGENTS.md:16` rendent 1. Sur le dépôt intact, le gate rend 0.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Le motif « Gradle X.Y.Z » de l'action ne lit pas la forme « Gradle (… 9.9.3 aujourd'hui) » | `findings.json`, AUD-QUA-25 | `code-audit.md:184` | D2 : ne plus recopier la version à cet endroit ; limite écrite (D1) |
| Une version du wrapper est recopiée hors de la liste fermée | critère « partout où il est cité » | `SKILL.md:8` | D3 : retirer la copie |
| La case 2.3 du changement archivé était fausse | archive du 2026-12-14 | dossier au HEAD | D5 ; le noter dans `SUIVI.md`, sans réécrire l'archive |

## Décisions

### D1 — Étendre la règle 2 aux mentions de la liste fermée

[Proposition] Le gate lit, dans `MAVEN_DOCUMENTS`, une version `X.Y` ou `X.Y.Z` placée après « Gradle » (casse
ignorée), séparée seulement par des espaces, du gras, des backticks et au plus un retour à la ligne, et exige
l'égalité avec la distribution du wrapper. La liste fermée n'est pas élargie. Limite écrite dans le docstring et
`quality-gates.md` : une version séparée de « Gradle » par un mot, une parenthèse ou une ponctuation n'est pas
lue. Écarté : autoriser « ( » dans le motif, qui refuserait la mention historique « 9.6.1 à l'origine ».

### D2 — La méthode d'audit renvoie au fichier du wrapper

[Proposition] La phrase nomme `minos-intellij/gradle/wrapper/gradle-wrapper.properties` sans recopier de version,
comme le fait la documentation pour Maven.

### D3 — La page de montée de dépendance renvoie aussi au wrapper

[Proposition] Même renvoi dans `SKILL.md`. Écarté : ajouter `.claude/` à la liste fermée, réservée aux documents
de la toolchain.

### D4 — Rétablir le relevé daté

[Décision] « Docker 29.9.3 » : c'est la valeur que portent le dossier `distribution-docker` et le design archivé
qui l'a mesurée.

### D5 — Compléter la ligne existante du dossier

[Proposition] La ligne ajoute `SnapshotProjectLeaseTest#sameProjectSerializesPublicationAndRetentionMutations`,
`ProjectMutationSemanticVectorStoreInvariantTest#structuralPromotionCannotInterleaveBetweenSemanticRecheckAndCommit`,
`ProjectMutationIndexStateStoreTest#secondLifecycleLeaseWaitsUntilFirstIsReleased` (PostgreSQL, Linux),
`RemoteIndexLeaseTest#sameSourceSerializesCompetingOperations` et, pour « Signal d'attente jamais observé »,
`ParkedThreadsTest#failsAtTheDeadlineWhenTheCallerWaitsElsewhere` et `#failsWhenTheCallerCompletedWithoutWaiting`.
Statut « partielle » conservé : « Verrou retiré » reste une mutation manuelle. Écarté : une ligne par test, la
table est par exigence.

## Vérification

- `python scripts/quality/test_check_toolchain_baseline.py` puis `check-toolchain-baseline.py` (Windows et Linux,
  job `invariants`).
- `check-capability-dossiers.py`, `check-current-docs.py`, `product-facts.py --check`.
- Présence de chaque test cité : `git grep -n "void <méthode>" -- '*/src/test/java/*'`. Les tests eux-mêmes ne
  sont pas rejoués par ce changement ; la CI les exécute.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| socle-d-execution › Les versions de Gradle écrites… | Version périmée dans l'état du produit | D1 | 1.1, 1.2 | `scripts/quality/test_check_toolchain_baseline.py#GradleMentionTest` : `test_a_stale_version_is_refused_with_its_line` |
| socle-d-execution › Les versions de Gradle écrites… | Autres écritures de la version | D1 | 1.1, 1.2 | `scripts/quality/test_check_toolchain_baseline.py#GradleMentionTest` : `test_a_stale_version_is_refused_with_its_line`, `test_the_version_of_the_wrapper_is_accepted_in_the_same_writings`, `test_a_missing_document_is_refused` |
| socle-d-execution › Les versions de Gradle écrites… | Version d'un autre outil | D1 | 1.1, 1.2 | `scripts/quality/test_check_toolchain_baseline.py#GradleMentionTest` : `test_the_version_of_another_tool_is_not_read` |
| socle-d-execution › Les versions de Gradle écrites… | Dépôt après correction | D2, D3, D4 | 1.3 | `python scripts/quality/check-toolchain-baseline.py` rend 0 sur le dépôt ; `git grep -nE "9\.9\.[0-9]" -- docs/developer .claude/skills` ne rend que `TOOLCHAIN_POLICY.md` |
| persistance-snapshots › L'attente d'un verrou de mutation est prouvée par un signal observé | (dossier seul) | D5 | 2.1 | ligne du dossier `persistance-snapshots` ; chaque méthode citée trouvée par `git grep` ; les tests Java cités sont exécutés par la CI |

## Questions ouvertes

Aucune.
