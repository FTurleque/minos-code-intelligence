## 1. Lanceur portable

- [x] 1.1 Rouge : `scripts/dev/test_run_semantic_benchmark.py` (D2) vérifie, sur une arborescence factice, le refus d'une sortie dans le dépôt sans aucun fichier écrit, l'appel de `mvnw` du système, les arguments reçus par `java`, les clés de `environment.txt`, et l'absence de mot de passe dans les fichiers. Câbler le test dans `pr-ci.yml`, job des invariants et job Windows. Les fonctions du lanceur qui dépendent du système reçoivent la plateforme en paramètre : leurs cas Linux se jouent aussi sous Windows. Vérifier : au HEAD, ces cas échouent sous Windows et les cas existants passent ; `python scripts/quality/check-ci-wiring.py` passe (reste ouverte : test écrit et joué, câblage de `pr-ci.yml` à confirmer par le propriétaire)
- [x] 1.2 Correction (D1) : chemins assemblés segment par segment, `mvnw` ou `mvnw.cmd`, `java` ou `java.exe`, processeur et mémoire par système. Vérifier : 1.1 passe avec 5.1 et `pwsh` sous Windows. Mutations à tuer : garde de sortie retirée ; garde qui accepte un sous-dossier du dépôt ; `mvnw.cmd` appelé sous Linux

## 2. Index existant

- [x] 2.1 Rouge : dans `SemanticExplorerBenchmarkSmokeTest`, un test par scénario des deux exigences ajoutées. L'index est créé dans un `MINOS_HOME` temporaire par les ports du produit, avec un marqueur dans le nom du projet, sa racine, ses fichiers et ses contenus ; les fichiers du registre, des snapshots, de l'index et des projections sont comparés octet pour octet avant et après. Vérifier : `./mvnw -B -ntp -pl minos-explorer -am test "-Dtest=SemanticExplorerBenchmarkSmokeTest" "-Dsurefire.failIfNoSpecifiedTests=false"` échoue sur ces tests
- [x] 2.2 Correction (D3, D4, D5) : `ExistingIndex` et ses options dans `SemanticExplorerBenchmark`. Vérifier : 2.1 passe, la liste des 67 mesures d'un jeu synthétique est inchangée, la classe principale n'est pas dans le rapport Surefire. Mutations à tuer : préparation faite sans l'option ; référence du projet reprise dans un refus
- [x] 2.3 Options `-ExistingHome`, `-ExistingProject`, `-PrepareProjection` du lanceur, d'abord par des cas rouges de `test_run_semantic_benchmark.py` : aucun jeu synthétique transmis, aucun chemin ni référence dans `summary.json` et `environment.txt`. Vérifier : le test passe sous Windows, avec 5.1 et `pwsh`
- [x] 2.4 `benchmarks/scalability/README.md` : usage sous Linux, index existant, même version ou copie, `stderr.txt` à ne pas publier. Vérifier : chaque commande Windows écrite est exécutée une fois sur un petit jeu ; les commandes Linux, et l'usage sur un index PostgreSQL existant, sont dits « non éprouvés »

## 3. Relevé réduit

- [x] 3.1 Sous Windows, exécuter deux fois le lanceur sur le plus petit jeu local de `semantic.json` (`-Only`), avec `-Warmup` et `-Iterations` abaissés et une sortie hors du dépôt. Écrire dans `releves-windows.md` de ce changement : machine, commit, nombre de documents, dimension, nombre d'exécutions, durée totale, et la mention « provisoire, exécution réduite ». Vérifier : documents, passes et vecteurs lus sont identiques entre les deux exécutions (scénario « Deux exécutions comparables »)

## 4. Clôture

- [x] 4.1 Mettre à jour les documents listés au design ; dans le plan de novembre, remplacer l'état périmé par un renvoi à `STATUS.md` ; reporter les deux vues au dossier. Vérifier : `python scripts/docs/check-capability-dossiers.py`, aucun document ne dit « qualifié » pour une combinaison non relevée, et chaque relevé de « À vérifier après la fusion » est nommé comme écart dans le dossier et dans `STATUS.md`
- [x] 4.2 Remplir la colonne « Test ou preuve » de la matrice. Vérifier : chaque test cité a été exécuté, chaque relevé cité existe, et le scénario « Lancement sous Linux » est dit prouvé par la CI seulement
- [x] 4.3 Rejouer `python .claude/scripts/run_gates.py --fast` et `openspec validate --all --strict` ; le pilote lance la série complète sur le résultat intégré. Vérifier : tout passe
- [x] 4.4 Lister les documents à mettre à jour avant l'archivage. Vérifier : chacun est fait ou nommé comme reste. Faits : `benchmarks/scalability/README.md`, `docs/developer/semantic-explorer.md`, dossier `exploration-semantique.md` et son index, `STATUS.md`, `ROADMAP.md`, plan de novembre. Reste à l'archivage : déplacer dans la section « Traçabilité » les lignes de « Exigences à rattacher à l'archivage »

## À vérifier après la fusion

Hors des cases : ces preuves n'empêchent pas l'archivage, le pilote les rapporte.

- CI : `test_run_semantic_benchmark.py` passe dans le job des invariants (Linux, `pwsh`) et dans le job Windows.
- Propriétaire, Windows : jeux complets de `semantic.json`, local et PostgreSQL de test, deux exécutions ; durée totale notée (reprend 2.3, 3.1 et 3.2 de `2026-11-15-mesurer-la-projection-et-l-explorateur-au-banc`).
- Propriétaire, Linux : mêmes jeux locaux, puis PostgreSQL.
- Propriétaire : un index réel, en stockage local puis dans PostgreSQL ; pour PostgreSQL, `snapshot_id`, `built_at` et `document_count` de `semantic_index_meta` identiques avant et après (reprend 4.1 et 4.3 de `2026-11-24-mesurer-la-description-des-documents-de-l-explorateur`).
- Propriétaire, navigateur sous Windows : les six états restants (provider indisponible, index obsolète, snapshot changé en cours, index absent, aucun document, message d'arrêt), puis carte et survol sur une projection préparée (reprend 4.3 de `2026-11-19-decouper-le-script-de-l-explorateur`).
- Propriétaire, navigateur sous Linux : les 24 états et la carte.
- Chaque relevé dit système, machine, commit, stockage, nombre de documents, dimension, provider et nombre d'exécutions, sans nom de projet privé. Un relevé non fait reste un écart du dossier.

## Workflow follow-up

- Archiver par `openspec archive mesurer-l-explorateur-sur-un-index-reel-et-sous-linux -y`, puis vérifier la section `## Documentation liée` de la spec.
