## 1. Lanceur portable

- [ ] 1.1 Rouge : `scripts/dev/test_run_semantic_benchmark.py` (D2) vérifie, sur une arborescence factice, le refus d'une sortie dans le dépôt sans aucun fichier écrit, l'appel de `mvnw` du système, les arguments reçus par `java`, les clés de `environment.txt`, et l'absence de mot de passe dans les fichiers. Câbler le test dans `pr-ci.yml`, job des invariants et job Windows. Vérifier : sous Linux il échoue au HEAD ; sous Windows les cas existants passent ; `python scripts/quality/check-ci-wiring.py` passe
- [ ] 1.2 Correction (D1) : chemins assemblés segment par segment, `mvnw` ou `mvnw.cmd`, `java` ou `java.exe`, processeur et mémoire par système. Vérifier : 1.1 passe avec `pwsh` sous Linux, avec 5.1 et `pwsh` sous Windows. Mutations à tuer : garde de sortie retirée ; garde qui accepte un sous-dossier du dépôt ; `mvnw.cmd` appelé sous Linux

## 2. Index existant

- [ ] 2.1 Rouge : dans `SemanticExplorerBenchmarkSmokeTest`, un test par scénario des deux exigences ajoutées, sauf « Index PostgreSQL existant » (3.3). L'index est créé dans un `MINOS_HOME` temporaire par les ports du produit, avec un marqueur dans le nom du projet, sa racine, ses fichiers et ses contenus ; les fichiers du registre, des snapshots, de l'index et des projections sont comparés octet pour octet avant et après. Vérifier : `./mvnw -B -ntp -pl minos-explorer -am test "-Dtest=SemanticExplorerBenchmarkSmokeTest" "-Dsurefire.failIfNoSpecifiedTests=false"` échoue sur ces tests
- [ ] 2.2 Correction (D3, D4, D5) : `ExistingIndex` et ses options dans `SemanticExplorerBenchmark`. Vérifier : 2.1 passe, la liste des 67 mesures d'un jeu synthétique est inchangée, la classe principale n'est pas dans le rapport Surefire. Mutations à tuer : préparation faite sans l'option ; référence du projet reprise dans un refus
- [ ] 2.3 Options `-ExistingHome`, `-ExistingProject`, `-PrepareProjection` du lanceur, d'abord par des cas rouges de `test_run_semantic_benchmark.py` : aucun jeu synthétique transmis, aucun chemin ni référence dans `summary.json` et `environment.txt`. Vérifier : le test passe sur les deux systèmes
- [ ] 2.4 `benchmarks/scalability/README.md` : usage sous Linux, index existant, même version ou copie, `stderr.txt` à ne pas publier. Vérifier : chaque commande écrite est exécutée une fois sur un petit jeu

## 3. Relevés

Chaque relevé dit système, machine, commit, stockage, nombre de documents, dimension, provider et nombre d'exécutions. Il s'écrit dans un fichier de ce changement (`releves-<système>.md`), sans nom de projet privé. Un relevé impossible s'écrit « non fait » avec sa raison et reste un écart du dossier.

- [ ] 3.1 **(manuelle)** Windows, jeux de `semantic.json`, local et PostgreSQL de test : deux exécutions, documents, passes et vecteurs lus identiques ; noter la durée totale et ajuster `warmup` et `iterations` si elle dépasse une heure (reprend 2.3, 3.1 et 3.2 de `2026-11-15-mesurer-la-projection-et-l-explorateur-au-banc`)
- [ ] 3.2 **(manuelle)** Linux, mêmes jeux locaux, puis PostgreSQL
- [ ] 3.3 **(manuelle)** Index réel, sur au moins un système, une fois en stockage local et une fois dans PostgreSQL : un projet indexé avec son index sémantique, mesuré en place ; la préparation l'est sur une copie. Pour PostgreSQL, relever avant et après `snapshot_id`, `built_at` et `document_count` de `semantic_index_meta` : valeurs identiques (reprend 4.1 et 4.3 de `2026-11-24-mesurer-la-description-des-documents-de-l-explorateur`)
- [ ] 3.4 **(manuelle)** Parcours dans un navigateur sous Windows des six états restants : provider indisponible, index obsolète, snapshot changé en cours, index absent, aucun document, message d'arrêt ; puis carte et survol sur une projection préparée (reprend 4.3 de `2026-11-19-decouper-le-script-de-l-explorateur`)
- [ ] 3.5 **(manuelle)** Parcours sous Linux, dans un navigateur, des 24 états et de la carte

## 4. Clôture

- [ ] 4.1 Mettre à jour les documents listés au design ; dans le plan de novembre, remplacer l'état périmé par un renvoi à `STATUS.md` ; reporter les deux vues au dossier. Vérifier : `python scripts/docs/check-capability-dossiers.py`, et aucun document ne dit « qualifié » pour une combinaison non relevée
- [ ] 4.2 Remplir la colonne « Test ou preuve » de la matrice. Vérifier : chaque test cité a été exécuté, chaque relevé cité existe
- [ ] 4.3 Rejouer `python .claude/scripts/run_gates.py` en entier et `openspec validate --all --strict`. Vérifier : tout passe
- [ ] 4.4 Lister les documents à mettre à jour avant l'archivage. Vérifier : chacun est fait ou nommé comme reste

## Workflow follow-up

- Les tâches 3.x attendent le propriétaire ; le code des groupes 1 et 2 peut être fusionné avant elles.
- Archiver par `openspec archive mesurer-l-explorateur-sur-un-index-reel-et-sous-linux -y`, puis vérifier la section `## Documentation liée` de la spec.
