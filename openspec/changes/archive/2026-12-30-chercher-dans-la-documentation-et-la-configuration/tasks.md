## 1. Admission par le nom

- [x] 1.1 Rouge : `DocumentAdmissionTest` dans `minos-engine` : chaque extension admise, une extension refusée, casse, chaque motif de D4 comme nom de fichier puis comme nom de dossier, noms ordinaires proches (`keyboard.md`, `environment.yml`), langue turque (recherche-semantique › Un fichier au nom de secret est toujours refusé ; › La recherche dans les documents ne lit qu'une liste fermée de formats) ; vérifier que les tests échouent
- [x] 1.2 Correction : `DocumentScope` et `DocumentAdmission` dans `com.minos.source`, scope JaCoCo étendu ; vérifier par `DocumentAdmissionTest` et les tests de `ProjectIgnoreRules`, lancés par le wrapper Maven

## 2. Règles d'exclusion de Git

- [x] 2.1 Rouge : tests de `GitProjectFileListing` dans `minos-integration-git`, à côté de `GitIntelligenceTrustTest` : règle imbriquée, négation, `info/exclude`, fichier suivi mais écarté, sous-dossier d'un dépôt comme racine de projet, worktree lié, sous-module non parcouru, dépôt d'un autre propriétaire, configuration illisible, `.git` présent mais inutilisable (fichier vide, dossier sans dépôt) à la racine puis dans un dossier parent, projet hors de Git, lien et jonction (recherche-semantique › Un fichier ignoré n'est jamais lu par la recherche dans les documents) ; vérifier qu'ils échouent
- [x] 2.2 Correction selon D3 : port `ProjectFileListing` dans `com.minos.git`, au résultat typé (fichiers, ou « hors de Git » ; tout le reste est un échec), adaptateur par `TrustedRepositoryOpening`, fourniture par `DefaultMinosApplicationComposer` ; un répertoire ignoré n'est pas parcouru ; vérifier par `GitProjectFileListingTest`, `GitIntelligenceTrustTest`, `DocumentSearchCompositionTest`, `python scripts/architecture/check-module-boundaries.py` et `python scripts/quality/check-remote-distributed-consistency.py`

## 3. Recherche

- [x] 3.1 Rouge : `DocumentSearchServiceTest` dans `minos-application`, avec un lecteur qui enregistre les ouvertures, un fournisseur de vecteurs qui compte les appels et des budgets injectés, pour les scénarios des cinq exigences de recherche-semantique ; y ajouter une clôture de code non refermée, un fichier vide, une page sans titre et un fichier aux octets invalides en UTF-8, compté et jamais rendu avec des caractères de remplacement ; vérifier que les tests échouent
- [x] 3.2 Partage du cache, sans changement de comportement : extraire de `HybridSearchService` le cache de corpus, avec une clé qui porte le projet et le genre de corpus (hybride, ou portée de documents), sous la seule part `HYBRID_CORPUS` ; vérifier que `HybridCorpusWeightTest` et `HybridQueryCostTest` restent verts sans être modifiés, et que `check-mnd.py` et `check-mne.py` suivent le cache dans sa nouvelle classe
- [x] 3.3 Correction selon D1, D5 et D6 : `DocumentSections`, `DocumentSearchService`, décodage UTF-8 strict propre à cette recherche (`LocalSourceReader` et `minos_source` ne changent pas), corpus gardé dans le cache partagé ; scope JaCoCo `semantic-hybrid-retrieval` étendu ; vérifier par `DocumentSectionsTest`, `DocumentSearchServiceTest` et les tests `Hybrid*` et `Semantic*` des deux modules

## 4. Surfaces

- [x] 4.1 Rouge : tests des quatre scénarios de surfaces-publiques › Une recherche dans la documentation et la configuration est offerte sur demande, et du scénario ajouté à › Le MCP ne lit que les fichiers connus du snapshot actif ; vérifier qu'ils échouent
- [x] 4.2 Correction : outil `minos_search_documents` et son schéma, `TOOL_COUNT`, opération `document-search` et son aide, `DocumentSearchApi` et `LocalDocumentSearchApi` ; mettre à jour le nombre d'outils dans les cinq pages citées par le design, `docs/user/README.md` et `docs/user/cli.md` comprises, puis chercher l'ancien nombre dans `scripts/`, `docs/` et les tests ; relire puis régénérer les références des descripteurs MCP et de l'aide ; vérifier par les tests ciblés de ces surfaces et `python scripts/quality/check-hosted-control-plane-consistency.py`
- [x] 4.3 Documentation : `docs/user/mcp.md`, `docs/user/cli.md`, `docs/user/java-api.md`, `docs/developer/public-surfaces.md`, `docs/user/release-notes/unreleased.md`, dont ce qu'un agent peut désormais lire, la limite sur les valeurs sensibles et l'usage de `.minosignore` ; régénérer `docs/developer/generated/product-facts.md` ; vérifier par `python scripts/docs/check-current-docs.py` et `python scripts/docs/product-facts.py --check`
- [x] 4.4 Exécuter les tests des groupes 2 et 3 sous Windows, puis sous WSL si la chaîne de build y est disponible ; consigner dans le design tout test sauté et ce qui n'a pas été exécuté sous Linux

## 5. Mesure

- [x] 5.1 Mesurer la durée d'une recherche sur ce dépôt, à froid et à chaud, pour les deux portées ; vérifier que le design porte machine, système, commit, nombre de fichiers et nombre d'exécutions, et que `ROADMAP.md` nomme la mesure de pertinence comme reste

## 6. Clôture

- [x] 6.1 Mettre à jour la matrice de traçabilité avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 6.2 Reporter les vues dessinées dans `docs/architecture/diagrams/capacites/recherche-semantique.md` et `surfaces-publiques.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [x] 6.3 Rejouer `python .claude/scripts/run_gates.py` en entier, les tests ciblés des modules touchés, `archgate check` et `openspec validate --all --strict` ; vérifier qu'ils passent (la suite Maven complète est lancée par le pilote avant le push)
- [x] 6.4 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP) ; vérifier que chacun est fait ou nommé comme reste

## 7. Corrections après les relectures

- [x] 7.1 Rouge : cas des règles de Git inhabituelles, comparés au vrai Git, fichiers de règles hors UTF-8, réglages que JGit ne lit pas, coût, noms de secrets ajoutés, dossier désigné sans barre finale, découpage Markdown, arguments nuls ; vérifier que les tests échouent
- [x] 7.2 Correction selon D3, D4, D5 et D9 : `GitIgnorePattern`, `ProjectIgnoreRules#loadStrictly`, limitation `GIT_CONDITIONAL_CONFIGURATION_NOT_READ`, `DocumentAdmission`, `DocumentSections`, `DocumentQuery` ; vérifier par les tests ciblés des modules touchés
- [x] 7.3 Preuves manquantes : poids et partage du cache, identité du corpus, bornes, nombre de résultats et schéma, fichier de règles qui est un lien ; vérifier que chaque garde retirée fait échouer un test
- [x] 7.4 Budget cumulé des règles de MINOS pour la recherche, `includeIf` après un autre en-tête, noms `service-account` et `kubeconfig` partout dans un composant ; vérifier le rouge puis le vert par `ProjectIgnoreRulesHostileInputTest`, `GitProjectFileListingTest` et `DocumentAdmissionTest`

## À vérifier après la fusion

Hors des cases : ces preuves n'empêchent pas l'archivage, le pilote les rapporte.

- Les tests des groupes 2 et 3 passent sous Linux dans `Verify (ubuntu-24.04)`, liens symboliques compris.
- La pertinence n'est pas mesurée : elle demande un corpus annoté avec une catégorie `documentation`, hors de ce changement.

## Workflow follow-up

- Faire relire les corrections du groupe 7 par l'agent `minos-security-reviewer`.
- Lancer la suite Maven complète sur le résultat intégré, avant le push.
- À l'archivage, passer les lignes de « Exigences à rattacher à l'archivage » dans la table de traçabilité du dossier de chaque capacité, puis rejouer `check-capability-dossiers.py`.
- Archiver (`openspec archive chercher-dans-la-documentation-et-la-configuration -y`), puis vérifier que les specs gardent leur section `## Documentation liée`.
