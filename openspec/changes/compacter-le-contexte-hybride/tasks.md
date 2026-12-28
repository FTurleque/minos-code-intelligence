## 1. Compteur de la réponse

- [ ] 1.1 Rouge : tests de `estimatedResponseTokens` au MCP et à la CLI pour les deux scénarios de surfaces-publiques › Le contexte hybride annonce la taille de sa réponse entière ; vérifier qu'ils échouent faute de champ
- [ ] 1.2 Correction dans `SemanticAnalysisResultRenderer` et `IdeIntelligenceCommand`, une seule méthode de calcul sur le JSON canonique ; relire puis régénérer `mcp-all-tools.golden` et `cli-semantic` ; vérifier que seul ce champ s'ajoute à la différence, par `./mvnw -B -ntp -pl minos-application,minos-cli,minos-mcp,minos-app -am test`

## 2. Vue compacte

- [ ] 2.1 Rouge : `HybridContextCompactorTest` dans `minos-application`, sur les scénarios de recherche-semantique › La vue compacte du contexte hybride ne rend que ce qui sert à lire le code (champs, limitations), › La vue compacte ne réunit que des extraits dont les lignes communes sont identiques et › Le budget de la vue compacte borne toute la réponse ; y ajouter trois extraits qui se recouvrent en chaîne et un contenu à caractères échappés en JSON ; vérifier que les tests échouent
- [ ] 2.2 Correction selon D1 à D3 : `CompactContext`, `HybridContextCompactor`, constante des lignes de contexte partagée avec `SemanticDocumentFactory` ; ajouter les classes au scope JaCoCo `semantic-hybrid-retrieval` ; vérifier par `./mvnw -B -ntp -pl minos-application -am test` et `python scripts/quality/check-jacoco.py --self-test`

## 3. Surfaces, sur la branche du changement

- [ ] 3.1 Rouge : tests des quatre scénarios de surfaces-publiques › La vue compacte du contexte hybride s'obtient sur demande, sur le modèle de `MinosMcpHybridContextBoundsTest`, et du passage d'un `symbolIds` à `minos_symbol_context` ; vérifier qu'ils échouent
- [ ] 3.2 Correction : argument `view` dans `McpToolSchemas#hybridContextSchema` et `MinosMcpTools`, option `--view` et son aide, `CompactContextApi` et `LocalCompactContextApi` avec le scope JaCoCo `advanced-public-api` ; relire puis régénérer les références des descripteurs MCP et de l'aide ; vérifier par `./mvnw -B -ntp -pl minos-cli,minos-mcp,minos-api,minos-app -am test`

## 4. Mesure et décision, avant toute PR qui publie la vue

- [ ] 4.1 Rouge : dans l'auto-test de `check-retrieval-corpus.py`, les quatre scénarios de recherche-semantique › La vue compacte n'est livrée que sur un gain mesuré, plus le cas « vue absente du schéma MCP, aucun rapport » qui doit passer ; vérifier qu'ils échouent
- [ ] 4.2 Correction : règle dans le contrôle, et option de `RetrievalBenchmark` qui mesure les deux vues à arguments égaux ; vérifier que l'auto-test passe et que retirer l'appel de la règle dans `main()` le fait rougir
- [ ] 4.3 Mesurer sur la partition de développement, puis une fois sur la partition réservée, avec `local-hash` 384 et `embeddinggemma` 768 ; consigner les chiffres dans le design, défavorables compris, et versionner les rapports sous `benchmarks/retrieval/reports/`
- [ ] 4.4 Appliquer le verdict : **seuils tenus**, garder la vue et documenter `docs/user/mcp.md`, `docs/user/cli.md`, `docs/user/java-api.md`, `docs/developer/public-surfaces.md` et `docs/user/release-notes/unreleased.md` ; **sinon**, retirer les groupes 2 et 3 du code et leurs exigences du delta, garder le compteur, et écrire le refus dans `docs/developer/semantic-hybrid-intelligence.md`. Vérifier par `python scripts/quality/check-retrieval-corpus.py` et `python scripts/docs/check-current-docs.py`

## 5. Clôture

- [ ] 5.1 Mettre à jour la matrice de traçabilité avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 5.2 Reporter les vues dessinées dans `docs/architecture/diagrams/capacites/recherche-semantique.md` et l'interface nouvelle dans `surfaces-publiques.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 5.3 Rejouer `python .claude/scripts/run_gates.py` en entier, `./mvnw -B -ntp verify` et `openspec validate --all --strict` ; vérifier qu'ils passent
- [ ] 5.4 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter une ligne par exigence nouvelle au dossier de chaque capacité, puis rejouer `check-capability-dossiers.py`.
- Archiver (`openspec archive compacter-le-contexte-hybride -y`), puis vérifier que les specs gardent leur section `## Documentation liée`.
