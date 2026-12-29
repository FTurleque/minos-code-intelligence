## 1. Aide partagée et corpus hybride (recherche-semantique › La mesure du tas retenu par le corpus hybride ne dépend d'aucun délai fixe)

- [x] 1.1 AUD-TST-06 : relever, dans `HybridCorpusWeightTest` modifié localement sans commit, le nombre de tours nécessaire à deux lectures égales pour les neuf corpus, sous Windows, et sous Linux par WSL si le build y passe (sinon écrire « Linux : CI ») ; consigner le relevé dans le design ; s'il dépasse 20 tours, appliquer D2 avant de continuer. Si le tas ne se stabilise toujours pas, s'arrêter, consigner le relevé et déclarer le change à écarter de la campagne
- [x] 1.2 Rouge puis correction : écrire `SettledHeapTest` dans `minos-engine` (source injectée jamais stable, stable au dernier tour permis, valeur commune des deux premières lectures égales), le voir échouer, puis créer `com.minos.testsupport.SettledHeap` depuis `QueryViewWeightTest` ; vérifier que le test rougit sur deux mutations locales (rendre la dernière lecture au lieu d'échouer, un tour de moins)
- [x] 1.3 Remplacer `settledHeap` de `HybridCorpusWeightTest` par l'aide, sans toucher aux poids de référence ; rejouer la classe 50 fois sous Windows, et sous Linux dans les conditions de 1.1, un seul échec renvoyant à D2 ; consigner décomptes et durée

## 2. Autres mesures

- [x] 2.1 Faire utiliser l'aide par `QueryViewWeightTest` et retirer sa copie et ses deux tests de l'aide, repris par 1.2 ; vérifier par `./mvnw -B -ntp -pl minos-storage -am test "-Dtest=QueryViewWeightTest" "-Dsurefire.failIfNoSpecifiedTests=false"`
- [x] 2.2 Faire utiliser l'aide par `LargeSnapshotMeasurement`, `LargePostgresSnapshotMeasurement`, `ApplicationCacheMeasurement`, `SnapshotScalabilityBenchmark` et `InMemoryBackendBenchmark` ; vérifier que `test-compile` passe et qu'aucun `Thread.sleep` ne suit plus un `System.gc()` dans ces fichiers
- [x] 2.3 Lancer `benchmarks/scalability/run-scalability-benchmark.ps1` avec un `-ConfigurationPath` temporaire, hors dépôt, dont `mainScip` est un index SCIP des fixtures TypeScript (`fixtures/typescript/typescript-simple/.minos-m0/scip-typescript/index.scip`), corpus et sortie hors dépôt, et `LargeSnapshotMeasurement` en mode `synthetic` ; vérifier que l'aide est trouvée sur le classpath et qu'une valeur est rendue ; nommer dans le design les outils non lancés

## 3. Documentation

- [x] 3.1 Remplacer dans `docs/developer/testing.md` la référence à `QueryViewWeightTest.settledHeap` par l'aide ; vérifier par `python scripts/docs/check-current-docs.py`
- [x] 3.2 Reporter la séquence dans `docs/architecture/diagrams/capacites/recherche-semantique.md` et le nombre de vues dans l'index des dossiers ; corriger dans `persistance-snapshots.md` les preuves des tests déplacés ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [x] 4.1 Compiler les tests des quatre modules (`test-compile`), puis lancer `SettledHeapTest`, `QueryViewWeightTest` et `HybridCorpusWeightTest` par `./mvnw -B -ntp -pl minos-engine,minos-storage,minos-bootstrap,minos-provider-scip -am test "-Dtest=…" "-Dsurefire.failIfNoSpecifiedTests=false"` : 4, 1 et 1 tests verts, aucun sauté. La suite entière des modules se lance sur le résultat intégré de la campagne
- [x] 4.2 Remplir la matrice de traçabilité avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 4.3 Rejouer `python .claude/scripts/run_gates.py --fast`, `archgate check` et `openspec validate --all --strict` ; vérifier que tout passe. Les gates avec leurs auto-tests se lancent sur le résultat intégré de la campagne
- [x] 4.4 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste : `testing.md`, `recherche-semantique.md`, `persistance-snapshots.md` et l'index des dossiers sont faits ; reste le déplacement de la ligne d'exigence, à l'archivage

## À vérifier après la fusion

Hors des tâches : aucune de ces preuves n'existe avant le push.

- Jobs « Verify » : `HybridCorpusWeightTest`, `QueryViewWeightTest` et `SettledHeapTest` verts sur les deux systèmes, durée relevée ; seule preuve Linux si WSL n'a pas servi.

## Workflow follow-up

- À l'archivage, déplacer sous « Traçabilité » la ligne de l'exigence nouvelle, préparée dans « Exigences à rattacher à l'archivage » du dossier `recherche-semantique`, retirer cette section, puis rejouer `check-capability-dossiers.py`.
- Archiver par `openspec archive stabiliser-les-mesures-de-tas -y`, puis vérifier que la spec de référence garde sa section `## Documentation liée`.
