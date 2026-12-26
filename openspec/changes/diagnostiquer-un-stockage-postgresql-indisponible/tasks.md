## 1. Classement de la cause

- [x] 1.1 Rouge : tests de `minos-storage` pour le classement (scénarios « Classement de chaque état de la liste », « État hors liste », « Cause chaînée », « Message du serveur non recopié ») et adaptation de `PostgresStorageBackendProviderTest` au scénario « Serveur injoignable » (persistance-snapshots › Un échec d'ouverture PostgreSQL nomme la classe de sa cause) ; vérifier qu'ils échouent parce que le code n'existe pas, le test existant échouant sur le suffixe attendu
- [x] 1.2 Correction selon D1 et D2 : type et liste des codes dans `minos-domain` (`com.minos.diagnostics`), classement dans `minos-storage` en réutilisant le parcours de `PostgresConnectionFactory.isConnectionFailure` ; lister les autres constructeurs et lecteurs du message (`minos-api`, tests) ; vérifier par `./mvnw -B -ntp -pl minos-storage -am test`, `python scripts/architecture/check-module-boundaries.py` et `python scripts/architecture/check-private-io.py`
- [x] 1.3 Test du scénario « Mot de passe refusé par un serveur réel » sur le serveur fourni par `scripts/dev/start-test-postgres` ; compté comme sauté sans serveur, jamais comme réussi ; vérifier le décompte des tests sautés
- [x] 1.4 Exécuter le test de 1.3 sur le poste avec le serveur de `scripts/dev/start-test-postgres.ps1`, puis arrêter ce serveur ; vérifier dans le rapport Surefire que le test est passé et non sauté

## 2. doctor

- [x] 2.1 Rouge : tests de `minos-cli` pour les cinq scénarios de « doctor rend son diagnostic quand le stockage ne s'ouvre pas », avec un ouvreur d'application qui échoue (modèle : les tests existants de `MinosLauncher` qui injectent un `ApplicationOpener`) et l'assertion positive que le rapport nominal porte `storage: AVAILABLE` ; vérifier qu'ils échouent sur la ligne `MINOS bootstrap failed`
- [x] 2.2 Correction selon D3 et D4 dans `DoctorCommand` ; mettre à jour `minos-app/src/test/resources/characterization/cli-doctor.golden` après relecture de chaque ligne ; vérifier par `./mvnw -B -ntp -pl minos-cli,minos-app -am test`
- [x] 2.3 Documentation : section `doctor` de `docs/user/cli.md`, une entrée par code dans `docs/user/troubleshooting.md`, renvoi depuis `docs/user/docker-runtime.md` ; reporter la vue de séquence dans `docs/architecture/diagrams/capacites/surfaces-publiques.md` ; vérifier par `python scripts/docs/check-current-docs.py`

## 3. Autres commandes

- [x] 3.1 Rouge : tests du lanceur pour les trois scénarios de « Un échec d'amorçage du stockage renvoie à doctor » ; vérifier que les deux premiers échouent et que le troisième (aide, erreur d'usage) passe déjà
- [x] 3.2 Correction selon D5 dans `MinosLauncher` ; relire les goldens `cli-text.golden` et `cli-json.golden` pour toute ligne d'amorçage ; vérifier par `./mvnw -B -ntp -pl minos-cli,minos-app -am test`

## 4. Clôture

- [x] 4.1 Reporter les vues de composants, d'activité et de classes dans `docs/architecture/diagrams/capacites/persistance-snapshots.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [x] 4.2 Remplir la matrice de traçabilité du design ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 4.3 Rejouer `python .claude/scripts/run_gates.py` ; vérifier qu'il passe
- [x] 4.4 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 4.5 Lister les documents à mettre à jour avant archivage (notes de version, STATUS) ; vérifier que chacun est fait ou nommé comme reste — faits : `docs/user/release-notes/unreleased.md`, `cli.md`, `troubleshooting.md`, `docker-runtime.md`, deux dossiers de capacité ; restent au pilote : `STATUS.md`, `ROADMAP.md` et les lignes de traçabilité des dossiers (archivage)
- [x] 4.6 Exécuter le `doctor` du candidat avec un `MINOS_HOME` temporaire, contre le serveur de test arrêté puis démarré, et noter les deux codes rendus dans le design ; ne jamais viser l'installation réelle

## Workflow follow-up

- À l'archivage, ajouter aux dossiers `persistance-snapshots` et `surfaces-publiques` la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive diagnostiquer-un-stockage-postgresql-indisponible -y`), puis vérifier que les specs de référence gardent leur section `## Documentation liée`.
- Si la question de l'extension `vector` est mesurée, proposer un changement qui ajoute son code à la liste.
