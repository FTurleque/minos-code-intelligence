## 1. Vérificateur et règles

- [x] 1.1 Rouge : tests de `minos-application` pour les scénarios de dépendance interdite, de cycle (deux modules, trois modules, graphe sans cycle, règle absente) et de verdict, sur des graphes construits comme dans les tests de `ArchitectureDependencyService` ; vérifier qu'ils échouent parce que le vérificateur n'existe pas
  - Rouge constaté : `ArchitectureRuleCheckerTest` ne compile pas, `ArchitectureRules`, `ArchitectureRuleChecker` et `ArchitectureCheckReport` n'existent pas.
- [x] 1.2 Correction selon D4 et D5 : vérificateur et détection de composantes fortement connexes dans le package `architecture` ; vérifier par `./mvnw -B -ntp -pl minos-application -am test` et le scope JaCoCo du package
  - Preuve : `ArchitectureRuleCheckerTest` (13 tests) passe, dont un cycle de 20 000 modules sans récursion. Couverture : `ArchitectureRuleChecker` et `ModuleCycles` à 100 % des lignes et des branches. Aucun scope de `check-jacoco.py` ne nomme le package `architecture` : la mesure vient du rapport du module.
- [x] 1.3 Rouge puis correction : tests des cinq scénarios de « Un fichier de règles d'architecture invalide est refusé avant toute analyse », dont un fichier au-delà du plafond de lecture ; lecture par les primitives bornées ; vérifier par `python scripts/quality/check-private-io.py`
  - Rouge constaté : `ArchitectureRulesReaderTest` ne compile pas, `ArchitectureRulesReader` n'existe pas. Preuve : 45 cas passent, dont le plafond de 1 Mio et l'octet de plus. `check-private-io.py` est dans `scripts/architecture/` ; il passe sans entrée ajoutée à sa liste.

## 2. Commande

- [x] 2.1 Rouge puis correction : tests de `minos-cli` (usage, codes 0, 1 et 2, sorties texte et JSON, aucune ouverture de `MINOS_HOME` sur erreur d'usage), commande enregistrée, golden de `minos-app` ajouté après relecture ; vérifier par `./mvnw -B -ntp -pl minos-cli,minos-app -am test` et `python scripts/quality/check-partial-result-consumers.py`
  - Rouge constaté : les tests de `minos-cli` ne compilent pas, `ArchitectureCheckCommand` et `architectureCheckQuery` n'existent pas ; le golden absent fait échouer `cliArchitectureCheckOutputsAreUnchanged`. Preuve : tests des trois modules passés, golden `cli-architecture-check` généré puis relu, aucun golden existant modifié.
- [x] 2.2 Documentation : `docs/user/architecture-graph.md`, `docs/user/cli.md`, `docs/developer/public-surfaces.md`, notes de version, `product-facts.md` régénéré ; vérifier par `python scripts/docs/check-current-docs.py`
  - Aussi `docs/user/README.md`, qui oriente vers la commande.
- [x] 2.3 Vérifier que le format livré est celui de D2, confirmé par le propriétaire (`decisions` de la campagne)
  - Confirmé le 2026-12-25 : JSON version 1, clés `version`, `forbidden` et `acyclic` seulement, toute autre clé refusée, y compris dans un élément de `forbidden` (`ArchitectureRulesReaderTest#everythingElseIsRefusedByItsName`).

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
  - Chaque scénario nomme au moins un test exécuté.
- [x] 3.2 Reporter les vues dessinées du design dans `docs/architecture/diagrams/capacites/program-graph-et-architecture.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
  - Trois vues ajoutées (V8 à V10), nombre porté à 10 dans le `README.md` des dossiers.
- [x] 3.3 Rejouer `python .claude/scripts/run_gates.py` en entier ; vérifier qu'il passe
  - Preuve : 97 contrôles sur 97.
- [x] 3.4 Valider les spécifications ; vérifier par `openspec validate --all --strict`
  - Preuve : 29 éléments valides sur 29.
- [x] 3.5 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP, notes de version) ; vérifier que chacun est fait ou nommé comme reste
  - Faits : notes de version, pages utilisateur et développeur, dossier de capacité. Restes, au pilotage du sprint : `docs/project/governance/STATUS.md`, `docs/project/governance/ROADMAP.md`, lignes de traçabilité des quatre exigences dans le dossier de capacité à l'archivage, archivage, `docs/project/sprints/`.

## Workflow follow-up

- À l'archivage, ajouter au dossier de chaque capacité touchée la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive verifier-des-regles-d-architecture -y`), puis vérifier que les specs de référence gardent leur section `## Documentation liée`.
