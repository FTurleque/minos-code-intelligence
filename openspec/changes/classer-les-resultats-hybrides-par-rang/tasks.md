## 1. Limitation reprise (écarts E2 et E4)

- [ ] 1.1 Rouge : dans `minos-application`, à côté de `SemanticQueryPathStatesTest`, écrire les quatre scénarios de recherche-semantique › Une limitation de la recherche sémantique est reprise par la recherche hybride, avec un magasin de test qui change ou perd l'index ; vérifier que le premier échoue sur `semanticAvailable` et que les deux pertes d'index lèvent une exception
- [ ] 1.2 Correction selon D6 dans `HybridSearchService` ; vérifier que les tests de 1.1 passent, que `HybridRankingEquivalenceTest` et `HybridQueryCostTest` restent verts sans modification, par `./mvnw -B -ntp -pl minos-application,minos-bootstrap -am test`
- [ ] 1.3 Retirer E2 et E4 du dossier `docs/architecture/diagrams/capacites/recherche-semantique.md` et y faire évoluer la vue V1 ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 2. Profil par rang

- [ ] 2.1 Rouge : tests de `RankFusion` et de `HybridSearchService` pour les scénarios de recherche-semantique › Le profil par rang fusionne deux classements au lieu de deux échelles et › Un terme rare pèse plus qu'un terme fréquent dans le profil par rang ; vérifier qu'ils échouent faute de profil
- [ ] 2.2 Correction selon D1, D2 et D3 : `HybridRankingProfile` avec `DEFAULT = LINEAR`, `RankFusion`, signal pondéré dans `LexicalCorpus.Query` ; `lexicalBaseline` garde le signal actuel ; ajouter les deux classes au scope `semantic-hybrid-retrieval` de `scripts/quality/check-jacoco.py` ; vérifier par `./mvnw -B -ntp -pl minos-application,minos-bootstrap -am test` que `HybridRankingEquivalenceTest` et `HybridSegmentationEquivalenceTest` passent sans changer leur référence, puis par `python scripts/quality/check-jacoco.py --self-test` et `python scripts/quality/check-semantic-retrieval-consistency.py`

## 3. Réglage et surfaces

- [ ] 3.1 Rouge : tests du réglage (absent, vide, deux valeurs, inconnue) sur le modèle de `M23SemanticProviderConfigurationTest`, de l'égalité des classements sur le MCP, la CLI, l'API Java et NEXUS, et de `rankingProfile` dans `minos hybrid status` (recherche-semantique › L'opérateur choisit le profil de classement et la réponse le nomme ; surfaces-publiques › Le profil de classement hybride est le même et visible sur chaque surface) ; vérifier qu'ils échouent
- [ ] 3.2 Correction : lecture et refus dans `MinosApplicationRuntimeConfiguration`, constante publique dans `MinosApplication`, champ de `RetrievalStatusCommand`, description de `minos_hybrid_search` dans `MinosMcpTools` (sens de `score` et de `minimumScore` selon le profil), variable ajoutée à `SETTINGS_ENVIRONMENT` de `A2SurfaceCharacterizationTest`, variable dans chaque service de `docker/compose-mcp.prod.yaml` et `docker/compose-mcp.connected.yaml` qui reçoit déjà `MINOS_SEMANTIC_PROVIDER` ; chercher dans `docker/scripts/` les listes qui énumèrent ces variables et les compléter ; vérifier par les tests de 3.1, les goldens `cli-semantic` et `mcp-all-tools` (résultats inchangés sous `linear`), la référence des descripteurs MCP relue puis régénérée, `./mvnw -B -ntp -pl minos-application,minos-cli,minos-mcp,minos-api,minos-nexus,minos-app -am test` et `python .claude/scripts/run_gates.py --fast`
- [ ] 3.3 Rouge : étendre `ExplorerContractValuesTest`, `SemanticExplorationApiContractTest` et le test du front à `HYBRID_RANK_FUSION_SCORE` et aux trois scénarios d'exploration-semantique › L'explorateur décrit le score hybride du profil servi ; vérifier qu'ils échouent
- [ ] 3.4 Correction selon D7 : `ScoreKind`, `SemanticCorpusQueryService`, `app.js`, `index.html` ; vérifier par `./mvnw -B -ntp -pl minos-application,minos-api,minos-explorer -am test` et `python scripts/quality/check-explorer-front.py`
- [ ] 3.5 Documentation : `docs/user/mcp.md`, `docs/user/cli.md`, `docs/user/semantic-explorer.md`, `docs/user/docker-runtime.md`, `docs/developer/semantic-hybrid-intelligence.md`, `docs/developer/semantic-explorer.md` (valeurs de `scoreKind`), dont le sens de `minimumScore` par profil, et `docs/user/release-notes/unreleased.md` ; ajouter `MINOS_HYBRID_RANKING_PROFILE` à `docs/user/configuration.md` si `documenter-les-reglages-de-configuration` l'a créée ; vérifier par `python scripts/docs/check-current-docs.py` et `python scripts/docs/product-facts.py --check`

## 4. Mesure et décision

- [ ] 4.1 Rouge : dans l'auto-test de `check-retrieval-corpus.py`, les quatre scénarios de recherche-semantique › Le profil par défaut ne change que sur une comparaison favorable, et une mutation où la constante `DEFAULT` n'est plus trouvée ; vérifier qu'ils échouent
- [ ] 4.2 Correction : règle de promotion dans le contrôle ; vérifier que l'auto-test passe et que retirer son appel dans `main()` le fait rougir
- [ ] 4.3 Sur la partition de développement seule, mesurer poids 1, 2, 4 et 8, avec et sans rareté, avec BM25 en comparaison, pour `local-hash` 384 et `embeddinggemma` 768 ; consigner le tableau complet dans le design, résultats défavorables compris ; choisir un seul jeu de valeurs, retirer la rareté du delta si elle dégrade une catégorie, et figer les valeurs par un commit
- [ ] 4.4 Lire la partition réservée une fois, sous `linear` puis `rank-fusion`, pour chaque fournisseur ; mesurer la durée de requête par `HybridSearchBenchmark` ; consigner les verdicts dans le design. Une mesure `NOT_RUN` ne vaut pas un verdict
- [ ] 4.5 Appliquer le verdict : **favorable partout**, passer `DEFAULT` à `RANK_FUSION`, versionner les rapports, amender BE-0089 (point 15), relire puis régénérer les goldens touchés ; **sinon**, garder `LINEAR` et écrire le refus et sa cause dans `docs/developer/semantic-hybrid-intelligence.md`. Vérifier dans les deux cas par `python scripts/quality/check-retrieval-corpus.py` et `./mvnw -B -ntp verify`

## 5. Clôture

- [ ] 5.1 Mettre à jour la matrice de traçabilité avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 5.2 Reporter les vues dessinées dans `recherche-semantique.md` et l'exigence nouvelle dans `exploration-semantique.md` et `surfaces-publiques.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 5.3 Rejouer `python .claude/scripts/run_gates.py` en entier, `archgate check` et `openspec validate --all --strict` ; vérifier qu'ils passent
- [ ] 5.4 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter une ligne par exigence nouvelle au dossier de chaque capacité, puis rejouer `check-capability-dossiers.py`.
- Archiver (`openspec archive classer-les-resultats-hybrides-par-rang -y`), puis vérifier que les specs gardent leur section `## Documentation liée`.
- Reprendre ensuite `lire-l-etendue-d-une-declaration`, promotion faite ou non.
