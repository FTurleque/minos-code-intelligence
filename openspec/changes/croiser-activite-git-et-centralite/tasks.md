## 1. Service

- [x] 1.1 Rouge : tests de `minos-application` pour le rattachement (modules imbriqués, préfixe de nom, racine, aucun module), l'absence de score et la somme conservée, avec un rapport d'activité et une vue d'architecture de test ; vérifier qu'ils échouent parce que le service n'existe pas
  - Rouge constaté : `ProjectHotspotServiceTest` et `HotspotResultRendererTest` ne compilent pas, `ProjectHotspotService`, `ProjectHotspotReport`, `ModuleHotspot`, `UnassignedActivity` et `HotspotResultRenderer` n'existent pas. Sans le retrait du préfixe du projet (D5), `aProjectBelowTheRootOfItsRepositoryKeepsItsModules` et `aWorkTreeThatDoesNotContainTheProjectGivesItsModulesNothing` échouent.
- [x] 1.2 Correction selon D1 à D4 ; câblage dans `minos-bootstrap` ; vérifier par `./mvnw -B -ntp -pl minos-application,minos-bootstrap -am test` et `python scripts/architecture/check-module-boundaries.py`
  - Preuve : 16 tests de service et 4 de rendu passent, `check-module-boundaries.py` aussi. Couverture des classes nouvelles : 100 % des lignes et des branches dans le rapport JaCoCo du module. Le câblage est dans `MinosApplication`, comme celui des autres requêtes ; `minos-bootstrap` ne change pas, ses tests passent dans le `verify` complet.

## 2. Commande

- [x] 2.1 Rouge puis correction : tests de `minos-cli` (usage, bornes à 0, 1, 3650 et 3651, sorties texte et JSON, aucune identité d'auteur sur un dépôt Git de test), commande enregistrée, golden de `minos-app` ajouté après relecture ; vérifier par `./mvnw -B -ntp -pl minos-cli,minos-app -am test`
  - Rouge constaté : les tests de `minos-cli` ne compilent pas, `HotspotsCommand` et `hotspotQuery` n'existent pas ; le golden absent fait échouer `cliHotspotsOutputsAreUnchanged`. Preuve : `HotspotsCommandTest` (7) et `HotspotsSurfaceTest` (8, vrai dépôt Git et vrai index SCIP) passent ; golden `cli-hotspots` généré puis relu, aucun golden existant modifié ; `./mvnw -B -ntp verify` complet passe sous Windows : 5627 tests, 0 échec, 391 sautés. Sous Ubuntu (WSL, Java 21), les 109 tests ciblés passent, aucun sauté.
- [x] 2.2 Documentation : `docs/user/cli.md`, `docs/user/architecture-graph.md`, `docs/developer/multi-repo-git.md`, notes de version, `product-facts.md` régénéré ; vérifier par `python scripts/docs/check-current-docs.py`
  - Aussi `docs/user/README.md` et `docs/developer/public-surfaces.md`. `hotspots` figure au catalogue de `product-facts.md`.

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
  - Chaque scénario nomme au moins un test exécuté.
- [x] 3.2 Reporter les vues dessinées du design dans `docs/architecture/diagrams/capacites/analyse-git.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
  - Trois vues ajoutées (V10 à V12), nombre porté à 12 dans le `README.md` des dossiers.
- [x] 3.3 Rejouer `python .claude/scripts/run_gates.py` en entier ; vérifier qu'il passe
  - Preuve : 97 contrôles sur 97.
- [x] 3.4 Valider les spécifications ; vérifier par `openspec validate --all --strict`
  - Preuve : 29 éléments valides sur 29.
- [x] 3.5 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP, notes de version) ; vérifier que chacun est fait ou nommé comme reste
  - Faits : notes de version, pages utilisateur et développeur, dossier de capacité. Restes, au pilotage du sprint : `docs/project/governance/STATUS.md`, `docs/project/governance/ROADMAP.md`, lignes de traçabilité des trois exigences dans le dossier de capacité à l'archivage, archivage, `docs/project/sprints/`.

## Workflow follow-up

- À l'archivage, ajouter au dossier de chaque capacité touchée la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive croiser-activite-git-et-centralite -y`), puis vérifier que les specs de référence gardent leur section `## Documentation liée`.
