## 1. Lecture du compte (`minos-integration-git`)

- [ ] 1.1 AUD-TST-29 (analyse-git › Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible) : rendre `ProcessAccount.token()` visible du package (D1) et ajouter à `ProcessAccountTest` un cas Windows qui compare domaine, nom et groupes à `NTSystem`, avec `user.name` inchangé puis modifié ; le voir rouge sur la mutation locale qui intervertit domaine et nom, restaurer, vérifier le vert
- [ ] 1.2 Remplacer les deux `if` de `ProcessAccountTest` par des tests à hypothèse (D2) : compte affirmé quand le propriétaire est un utilisateur ; refus au message `the default owner of an elevated process token is unknown` quand c'est un groupe ; vérifier par `./mvnw -B -ntp -pl minos-integration-git -am test "-Dtest=ProcessAccountTest" "-Dsurefire.failIfNoSpecifiedTests=false"` et `python scripts/quality/check-test-platform-guards.py`
- [ ] 1.3 Relever dans les deux jobs « Verify » de la PR les décomptes de `ProcessAccountTest` ; vérifier que le refus élevé est joué sous Windows et que le cas du compte y est sauté ; consigner dans le design

## 2. Réponse MCP (`minos-mcp`)

- [ ] 2.1 Séparer `MinosMcpWriteProtectedHomeTest#theGitActivityIsReadOnAWriteProtectedHome` en deux tests à hypothèse, sur la même préparation (D4) ; passer en anglais les commentaires de ce fichier, sans y mêler deux langues ; vérifier par le test du module sous Linux ou en CI, et par `python scripts/quality/check-comment-language.py`
- [ ] 2.2 **(manuelle)** Lancer les deux classes sur un poste Windows dans un terminal non élevé ; consigner la version de Windows et les décomptes : le cas du compte doit être joué, le refus sauté

## 3. Documentation

- [ ] 3.1 Dans `docs/developer/testing.md`, ajouter ces sauts à la liste des sauts conservés et dire que la réponse complète d'un compte Windows non élevé n'est prouvée que sur un poste ; vérifier par `python scripts/docs/check-current-docs.py`
- [ ] 3.2 Dans `docs/architecture/diagrams/capacites/analyse-git.md`, compléter l'écart E7, la séquence d'ouverture et la ligne de traçabilité ; corriger toute preuve qui cite un test renommé ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [ ] 4.1 Lancer `./mvnw -B -ntp -pl minos-integration-git,minos-mcp -am test` et consigner les décomptes, sautés compris ; vérifier qu'aucune mutation ne reste dans `src/main`
- [ ] 4.2 Remplir la matrice de traçabilité avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.3 Rejouer `python .claude/scripts/run_gates.py` en entier, `archgate check` et `openspec validate --all --strict` ; vérifier que tout passe
- [ ] 4.4 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Archiver par `openspec archive prouver-la-lecture-du-compte-sous-windows -y`, puis vérifier que la spec `analyse-git` garde sa section `## Documentation liée`.
