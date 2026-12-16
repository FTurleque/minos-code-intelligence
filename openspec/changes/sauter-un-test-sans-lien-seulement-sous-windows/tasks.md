## 1. Capacité de lien dans l'aide de test (AUD-TST-20)

- [x] 1.1 AUD-TST-20 — Rouge : ajouter à `TestSymbolicLinksTest` les cas de `requireSupport` (abandon Windows, échec Linux, aucun fichier laissé, erreur de fixture jamais sautée) ; vérifier l'échec de compilation ou d'assertion (controles-de-fusion › Un test sans lien symbolique est sauté ou en échec, jamais réussi)
- [x] 1.2 AUD-TST-20 — Correction : écrire `requireSupport` selon D1 ; vérifier par `mvnw -B -ntp -pl minos-engine -am test "-Dtest=TestSymbolicLinksTest" "-Dsurefire.failIfNoSpecifiedTests=false"`
- [x] 1.3 AUD-TST-20 — Ajouter la dépendance `test-jar` de `minos-engine` à `minos-app` et `minos-provider-scip` (D4), régénérer par `check-module-boundaries.py --write-doc` ; vérifier que `check-module-boundaries.py` passe

## 2. Gate des gardes de test (AUD-TST-20)

- [x] 2.1 AUD-TST-20 — Rouge : ajouter à l'auto-test de `check-test-platform-guards.py` un cas refusé par forme (scénarios « Sonde ou catch suivi d'un saut », « Drapeau posé par le try et le catch », « Aide niée, quelle que soit sa casse », « Présence du lien testée après coup ») et les « Formes acceptées », inverser le cas « skip before the return accepted » ; vérifier que les cas de refus rendent 0 aujourd'hui
- [x] 2.2 AUD-TST-20 — Correction : appliquer les règles (a) à (d) de D3, sans liste d'exceptions, et réécrire la partie « liens » et « What it does not prove » du docstring ; vérifier que l'auto-test passe et que le gate sur le dépôt échoue en nommant les sites de l'inventaire (noter le décompte)

## 3. Migration des sites (AUD-TST-20)

- [x] 3.1 AUD-TST-20 — `minos-engine` (15 fichiers) : `createOrSkip` ou `requireSupport` ; renommer `ageLink` ; vérifier par `mvnw -B -ntp -pl minos-engine -am test`
- [x] 3.2 AUD-TST-20 — `minos-application` (5 fichiers) ; vérifier par `mvnw -B -ntp -pl minos-application -am test`
- [ ] 3.3 AUD-TST-20 — `minos-storage` (5 fichiers, dont un test PostgreSQL) ; vérifier par `mvnw -B -ntp -pl minos-storage -am test` et, pour PostgreSQL, par la CI Linux
  - Migration faite et module vert sous Windows. Reste : `PostgresSnapshotScratchFileLinkTest` (2 tests sautés sur le poste), à vérifier par la CI Linux.
- [x] 3.4 AUD-TST-20 — `minos-runtime-local` (3 fichiers, dont `ProcessTableTest` selon D2) ; vérifier par `mvnw -B -ntp -pl minos-runtime-local -am test`
- [x] 3.5 AUD-TST-20 — `minos-provider-scip` (7 fichiers) et `minos-app` (2 fichiers) ; vérifier par `mvnw -B -ntp -pl minos-provider-scip,minos-app -am test`
- [x] 3.6 AUD-TST-20 — Créations sans garde (D6) : `SharedCacheLeaseRegistryTest`, `AbsoluteSecretFileTest`, `JGitRemoteRepositoryMaterializerLockTest`, `RuntimeStoragePrivacyTest`, `LocalStorageRetentionLockTest`, `FileHostedControlPlaneStoreLockTest` ; refaire le relevé des `createSymbolicLink` non restreints à un système ; vérifier par `mvnw -B -ntp -pl minos-engine,minos-integration-git,minos-runtime-local,minos-storage -am test`
- [x] 3.7 AUD-TST-20 — Preuve : `check-test-platform-guards.py` rend 0 ; réinjecter les six formes du design dans un test et vérifier un refus par forme ; `run_gates.py --fast` passe

## 4. Documentation (AUD-TST-20)

- [x] 4.1 AUD-TST-20 — Mettre à jour `docs/developer/testing.md`, les deux puces du gate dans `docs/developer/quality-gates.md`, la ligne et le paragraphe du dossier `controles-de-fusion` (statut « partielle », limites de D3) ; vérifier par `check-capability-dossiers.py` et `check-current-docs.py`

## 5. Clôture

- [x] 5.1 Mettre à jour la matrice de traçabilité du design en nommant les preuves manquantes ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 5.2 Relever en CI Ubuntu et Windows les sept modules verts et comparer le nombre de tests sautés à `main` ; noter l'écart et son explication
- [x] 5.3 Valider les spécifications et les dossiers : `openspec validate --all --strict` et `python scripts/docs/check-capability-dossiers.py`
- [x] 5.4 Lister les documents à mettre à jour avant archivage (`SUIVI.md`, dossier `controles-de-fusion`, `testing.md`, `quality-gates.md`, `module-dependencies.md`) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Archiver le changement après revue (`openspec archive sauter-un-test-sans-lien-seulement-sous-windows -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
