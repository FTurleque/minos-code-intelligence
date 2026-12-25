## 1. Mesure

- [ ] 1.1 Mesurer un parcours d'impact depuis 1, 100 et 1000 racines sur le corpus de `benchmarks/scalability` (prototype dans un test, non livré) ; consigner commande, machine, commit et temps dans le design ; ne cocher qu'avec les trois valeurs

## 2. Service

- [ ] 2.1 Rouge : tests de `minos-application` pour les scénarios de la première et de la troisième exigence, sur le modèle des tests de `ImpactAnalysisService`, dont l'assertion qu'une racine n'est jamais rendue comme impactée et les bornes à 500 et 501 fichiers, 1000 et 1001 racines ; vérifier qu'ils échouent parce que le service n'existe pas
- [ ] 2.2 Correction selon D1, D2, D4 et D5 : analyse à plusieurs racines dans `ImpactAnalysisService`, service d'impact de changement, rendu JSON dans `minos-application/output` ; vérifier que les tests existants de l'impact à une racine passent sans modification ; `./mvnw -B -ntp -pl minos-application -am test`
- [ ] 2.3 Rouge puis correction : tests des trois scénarios de « Sans liste, l'impact porte sur les fichiers changés depuis l'indexation » ; câblage des ports d'empreinte dans `minos-bootstrap` ; vérifier par `./mvnw -B -ntp -pl minos-application,minos-bootstrap -am test` et `python scripts/architecture/check-module-boundaries.py`

## 3. Surfaces

- [ ] 3.1 Rouge : tests de `minos-cli` (usage, codes 0, 1 et 2, `--files` à virgules) et de `minos-mcp` (schéma, tableau `files`, argument inconnu) ; test d'égalité des deux sorties JSON ; vérifier qu'ils échouent
- [ ] 3.2 Correction : commande `change-impact`, outil `minos_change_impact` avec `TOOL_COUNT` incrémenté ; goldens de `minos-app` étendus après relecture ; vérifier par `./mvnw -B -ntp -pl minos-cli,minos-mcp,minos-app -am test` et `python scripts/quality/check-partial-result-consumers.py`
- [ ] 3.3 Documentation : `docs/user/cli.md`, `docs/user/mcp.md`, `docs/developer/public-surfaces.md`, notes de version, `product-facts.md` régénéré ; vérifier par `python scripts/docs/check-current-docs.py`

## 4. Clôture

- [ ] 4.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 Reporter les vues dessinées du design dans `docs/architecture/diagrams/capacites/tests-lies-et-impact.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 4.3 Rejouer `python .claude/scripts/run_gates.py` en entier ; vérifier qu'il passe
- [ ] 4.4 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [ ] 4.5 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP, notes de version) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter au dossier de chaque capacité touchée la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive estimer-l-impact-de-fichiers-modifies -y`), puis vérifier que les specs de référence gardent leur section `## Documentation liée`.
- Quand `lire-l-etendue-d-une-declaration` est appliqué, proposer un changement qui rapproche les lignes modifiées des symboles et retire la limitation de granularité.
