## 1. Admission par le nom

- [ ] 1.1 Rouge : `DocumentAdmissionTest` dans `minos-engine` : chaque extension admise, une extension refusée, casse, chaque motif de D4 comme nom de fichier puis comme nom de dossier, noms ordinaires proches (`keyboard.md`, `environment.yml`), langue turque (recherche-semantique › Un fichier au nom de secret est toujours refusé ; › La recherche dans les documents ne lit qu'une liste fermée de formats) ; vérifier que les tests échouent
- [ ] 1.2 Correction : `DocumentScope` et `DocumentAdmission` dans `com.minos.source`, scope JaCoCo étendu ; vérifier par `./mvnw -B -ntp -pl minos-engine -am test`

## 2. Règles d'exclusion de Git

- [ ] 2.1 Rouge : tests de `GitProjectFileListing` dans `minos-integration-git`, à côté de `GitIntelligenceTrustTest` : règle imbriquée, négation, `info/exclude`, fichier suivi mais écarté, sous-dossier d'un dépôt comme racine de projet, worktree lié, sous-module non parcouru, dépôt d'un autre propriétaire, configuration illisible, projet hors de Git, lien et jonction (recherche-semantique › Un fichier ignoré n'est jamais lu par la recherche dans les documents) ; vérifier qu'ils échouent
- [ ] 2.2 Correction selon D3 : port `ProjectFileListing` dans `com.minos.git`, adaptateur par `TrustedRepositoryOpening`, fourniture par `DefaultMinosApplicationComposer` ; un répertoire ignoré n'est pas parcouru ; vérifier par `./mvnw -B -ntp -pl minos-integration-git,minos-bootstrap -am test`, `python scripts/architecture/check-module-boundaries.py` et `python scripts/quality/check-remote-distributed-consistency.py`

## 3. Recherche

- [ ] 3.1 Rouge : `DocumentSearchServiceTest` dans `minos-application`, avec un lecteur qui enregistre les ouvertures, un fournisseur de vecteurs qui compte les appels et des budgets injectés, pour les scénarios des cinq exigences de recherche-semantique ; y ajouter une clôture de code non refermée, un fichier vide et une page sans titre ; vérifier que les tests échouent
- [ ] 3.2 Correction selon D1, D5 et D6 : `DocumentSections`, `DocumentSearchService`, cache commun avec le corpus hybride sous la part `HYBRID_CORPUS` ; scope JaCoCo `semantic-hybrid-retrieval` étendu ; vérifier par `./mvnw -B -ntp -pl minos-application -am test` que les tests passent et que `HybridCorpusWeightTest` et `HybridQueryCostTest` restent verts (`-pl minos-application,minos-bootstrap`)

## 4. Surfaces

- [ ] 4.1 Rouge : tests des quatre scénarios de surfaces-publiques › Une recherche dans la documentation et la configuration est offerte sur demande, et du scénario ajouté à › Le MCP ne lit que les fichiers connus du snapshot actif ; vérifier qu'ils échouent
- [ ] 4.2 Correction : outil `minos_search_documents` et son schéma, `TOOL_COUNT`, opération `document-search` et son aide, `DocumentSearchApi` et `LocalDocumentSearchApi` ; mettre à jour le nombre d'outils dans les cinq pages citées par le design, `docs/user/README.md` et `docs/user/cli.md` comprises, puis chercher l'ancien nombre dans `scripts/`, `docs/` et les tests ; relire puis régénérer les références des descripteurs MCP et de l'aide ; vérifier par `./mvnw -B -ntp -pl minos-mcp,minos-cli,minos-api,minos-app -am test` et `python scripts/quality/check-hosted-control-plane-consistency.py`
- [ ] 4.3 Documentation : `docs/user/mcp.md`, `docs/user/cli.md`, `docs/user/java-api.md`, `docs/developer/public-surfaces.md`, `docs/user/release-notes/unreleased.md`, dont ce qu'un agent peut désormais lire, la limite sur les valeurs sensibles et l'usage de `.minosignore` ; régénérer `docs/developer/generated/product-facts.md` ; vérifier par `python scripts/docs/check-current-docs.py` et `python scripts/docs/product-facts.py --check`
- [ ] 4.4 Faire relire le diff par l'agent `minos-security-reviewer` et exécuter les tests des groupes 2 et 3 sous Linux ou WSL ; consigner les remarques traitées et tout test sauté

## 5. Mesure

- [ ] 5.1 Étendre `RetrievalBenchmark` à la catégorie `documentation`, qui passe par la recherche dans les documents ; mesurer les deux partitions et la durée à froid et à chaud sur MINOS ; consigner dans le design et versionner le rapport sous `benchmarks/retrieval/reports/` ; vérifier que la comparaison avec la référence reste favorable pour les autres catégories

## 6. Clôture

- [ ] 6.1 Mettre à jour la matrice de traçabilité avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 6.2 Reporter les vues dessinées dans `docs/architecture/diagrams/capacites/recherche-semantique.md` et `surfaces-publiques.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 6.3 Rejouer `python .claude/scripts/run_gates.py` en entier, `./mvnw -B -ntp verify`, `archgate check` et `openspec validate --all --strict` ; vérifier qu'ils passent
- [ ] 6.4 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter une ligne par exigence nouvelle au dossier de chaque capacité, puis rejouer `check-capability-dossiers.py`.
- Archiver (`openspec archive chercher-dans-la-documentation-et-la-configuration -y`), puis vérifier que les specs gardent leur section `## Documentation liée`.
