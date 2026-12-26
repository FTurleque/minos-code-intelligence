## 1. Vérificateur et règles

- [ ] 1.1 Rouge : tests de `minos-application` pour les scénarios de dépendance interdite, de cycle (deux modules, trois modules, graphe sans cycle, règle absente) et de verdict, sur des graphes construits comme dans les tests de `ArchitectureDependencyService` ; vérifier qu'ils échouent parce que le vérificateur n'existe pas
- [ ] 1.2 Correction selon D4 et D5 : vérificateur et détection de composantes fortement connexes dans le package `architecture` ; vérifier par `./mvnw -B -ntp -pl minos-application -am test` et le scope JaCoCo du package
- [ ] 1.3 Rouge puis correction : tests des cinq scénarios de « Un fichier de règles d'architecture invalide est refusé avant toute analyse », dont un fichier au-delà du plafond de lecture ; lecture par les primitives bornées ; vérifier par `python scripts/quality/check-private-io.py`

## 2. Commande

- [ ] 2.1 Rouge puis correction : tests de `minos-cli` (usage, codes 0, 1 et 2, sorties texte et JSON, aucune ouverture de `MINOS_HOME` sur erreur d'usage), commande enregistrée, golden de `minos-app` ajouté après relecture ; vérifier par `./mvnw -B -ntp -pl minos-cli,minos-app -am test` et `python scripts/quality/check-partial-result-consumers.py`
- [ ] 2.2 Documentation : `docs/user/architecture-graph.md`, `docs/user/cli.md`, `docs/developer/public-surfaces.md`, notes de version, `product-facts.md` régénéré ; vérifier par `python scripts/docs/check-current-docs.py`
- [ ] 2.3 Vérifier que le format livré est celui de D2, confirmé par le propriétaire (`decisions` de la campagne)

## 3. Clôture

- [ ] 3.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 3.2 Reporter les vues dessinées du design dans `docs/architecture/diagrams/capacites/program-graph-et-architecture.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 3.3 Rejouer `python .claude/scripts/run_gates.py` en entier ; vérifier qu'il passe
- [ ] 3.4 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [ ] 3.5 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP, notes de version) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter au dossier de chaque capacité touchée la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive verifier-des-regles-d-architecture -y`), puis vérifier que les specs de référence gardent leur section `## Documentation liée`.
