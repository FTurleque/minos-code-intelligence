## 1. Fraîcheur et lecture d'une source

- [ ] 1.1 AUD-TST-26 (surfaces-publiques › Le MCP dit si les sources ont changé depuis l'indexation) : ajouter à `SnapshotFreshnessServiceTest`, sur des arbres synthétiques, les cas de 1 000 puis 1 001 ajouts avec `limit` à 1000, de 1 000 puis 1 001 fichiers supprimés (`complete()` vrai puis faux, D2) et d'une empreinte de build différente sur des fichiers identiques ; voir chaque cas rouge sur sa mutation locale (condition de `:196` remplacée par `false`, `removedCount()` retiré de `:130`, `projectChanged() &&` retiré de `:193`), restaurer, puis vérifier le vert par `./mvnw -B -ntp -pl minos-application -am test "-Dtest=SnapshotFreshnessServiceTest" "-Dsurefire.failIfNoSpecifiedTests=false"`
- [ ] 1.2 AUD-TST-28 (surfaces-publiques › Le MCP rend une plage bornée d'une source du snapshot actif) : ajouter à `ProjectQueryServiceIndexedSourceTest` le fichier d'une seule ligne, coupé puis sous le budget, et affirmer `"fullFile":false` dans `MinosMcpSourceTest#theDefaultBudgetAndTheAcceptedBoundsApply` ; voir les deux classes rouges sur la mutation locale `&& !lines.truncated()` retiré de `LocalSourceReader.java:153`, restaurer, vérifier le vert
- [ ] 1.3 Reporter la séquence dans `docs/architecture/diagrams/capacites/surfaces-publiques.md` en faisant évoluer la vue existante de la fraîcheur, et ajouter les preuves aux deux lignes de traçabilité ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 2. Masque d'identité

- [ ] 2.1 AUD-TST-27 (analyse-git › Le MCP retire du sujet d'un commit les adresses et les lignes d'identité) : ajouter à `IdentityMaskTest` une ligne par étiquette avec un nom sans adresse, `By:` seul compris (un mot finissant par `-by` passe par une autre règle), et le sujet sans deux-points ; voir le cas correspondant rouge en retirant tour à tour chacune des six étiquettes de `IdentityMask.java:21`, restaurer, vérifier le vert
- [ ] 2.2 Ajouter `Co-author:` à la liste de `docs/user/mcp.md` et la preuve à la traçabilité de `docs/architecture/diagrams/capacites/analyse-git.md` ; vérifier par `python scripts/docs/check-current-docs.py` et `python scripts/docs/check-capability-dossiers.py`

## 3. Cycles entre modules

- [ ] 3.1 AUD-TST-28 (program-graph-et-architecture › Un cycle entre modules est rapporté quand la règle le demande) : dans `ArchitectureRuleCheckerTest`, affirmer `dependencyCount` et `sampleDependencyIds` des deux cycles reliés, puis ajouter les cycles de cinq et de six modules ; voir les cas rouges sur les mutations locales (la cible de `:82` acceptée dans un cycle quelconque, `.limit(CYCLE_SAMPLE_LIMIT)` retiré de `:94`), restaurer, vérifier le vert
- [ ] 3.2 Écrire la borne de cinq preuves dans `docs/user/cli.md`, reporter la vue d'activité et les preuves dans `docs/architecture/diagrams/capacites/program-graph-et-architecture.md` ; vérifier par les deux mêmes scripts

## 4. Clôture

- [ ] 4.1 Consigner dans le design chaque mutation et sa sortie rouge ; vérifier que `git status -- '*/src/main/*'` est vide
- [ ] 4.2 Lancer `./mvnw -B -ntp -pl minos-application,minos-mcp -am test` et consigner les décomptes, sautés compris
- [ ] 4.3 Remplir la matrice de traçabilité avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.4 Rejouer `python .claude/scripts/run_gates.py` en entier, `archgate check` et `openspec validate --all --strict` ; vérifier que tout passe
- [ ] 4.5 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Archiver par `openspec archive prouver-les-bornes-et-le-masque-des-sorties -y`, puis vérifier que les trois specs de référence gardent leur section `## Documentation liée`.
