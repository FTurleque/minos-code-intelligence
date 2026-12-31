## 1. Lecture du compte (`minos-integration-git`)

- [x] 1.1 AUD-TST-29 (analyse-git › Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible) : rendre `ProcessAccount.token()` visible du package (D1) et ajouter à `ProcessAccountTest` un cas Windows qui compare domaine, nom et groupes à `NTSystem`, avec `user.name` inchangé puis modifié ; le voir rouge sur la mutation locale qui intervertit domaine et nom, restaurer, vérifier le vert
- [x] 1.2 Remplacer les deux `if` de `ProcessAccountTest` par des tests à hypothèse (D2) : compte affirmé quand le propriétaire est un utilisateur ; refus au message `the default owner of an elevated process token is unknown` quand c'est un groupe ; vérifier par `./mvnw -B -ntp -pl minos-integration-git -am test "-Dtest=ProcessAccountTest" "-Dsurefire.failIfNoSpecifiedTests=false"` et `python scripts/quality/check-test-platform-guards.py`

## 2. Réponse MCP (`minos-mcp`)

- [x] 2.1 Séparer `MinosMcpWriteProtectedHomeTest#theGitActivityIsReadOnAWriteProtectedHome` en deux tests à hypothèse, sur la même préparation (D4) ; passer en anglais les commentaires de ce fichier, sans y mêler deux langues ; vérifier par `./mvnw -B -ntp -pl minos-mcp -am test "-Dtest=com/minos/mcp/*Test" "-Dsurefire.failIfNoSpecifiedTests=false"` et par `python scripts/quality/check-comment-language.py`
- [x] 2.2 Lancer les deux classes sous Windows dans un processus non élevé (`whoami.exe /groups` montre le niveau d'intégrité moyen) ; consigner dans design.md ce niveau, la version de Windows et les décomptes : le cas du compte doit être joué, le refus sauté

## 3. Documentation

- [x] 3.1 Dans `docs/developer/testing.md`, ajouter ces sauts à la liste des sauts conservés et dire que la réponse complète d'un compte Windows non élevé n'est prouvée que sur un poste ; vérifier par `python scripts/docs/check-current-docs.py`
- [x] 3.2 Dans `docs/architecture/diagrams/capacites/analyse-git.md`, compléter l'écart E7, la séquence d'ouverture et la ligne de traçabilité ; corriger toute preuve qui cite un test renommé ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [x] 4.1 Lancer les tests des deux packages touchés, `./mvnw -B -ntp -pl minos-integration-git,minos-mcp -am test "-Dtest=com/minos/integration/git/*Test,com/minos/mcp/*Test" "-Dsurefire.failIfNoSpecifiedTests=false"`, et consigner les décomptes, sautés compris ; vérifier qu'aucune mutation ne reste dans `src/main`
- [x] 4.2 Remplir la matrice de traçabilité avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 4.3 Rejouer `python .claude/scripts/run_gates.py --fast`, `archgate check` et `openspec validate --all --strict` ; vérifier que tout passe (la suite entière, Maven et gates, est lancée sur le résultat intégré de la campagne)
- [x] 4.4 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## À vérifier après la fusion

Hors des tâches : aucune de ces preuves n'existe avant le push.

- Jobs « Verify » : décomptes de `ProcessAccountTest` ; le refus élevé est joué sous Windows et le cas du compte y est sauté.
- Job « Verify » Linux : `MinosMcpWriteProtectedHomeTest` est joué.

## Workflow follow-up

- Archiver par `openspec archive prouver-la-lecture-du-compte-sous-windows -y`, puis vérifier que la spec `analyse-git` garde sa section `## Documentation liée`.
