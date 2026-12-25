## 1. Outil de liste

- [x] 1.1 Rouge : ajouter à `minos-mcp` les tests des scénarios « Deux projets enregistrés », « Registre vide », « Racine disparue » et « Dépôt non parcouru » (surfaces-publiques › Le MCP liste les projets enregistrés sans chemin absolu), sur le modèle de `MinosMcpToolsTest`, et à `minos-application` le test d'un inventaire d'état qui ne parcourt pas le dépôt (compteur de lectures de la découverte, plus une assertion positive que l'inventaire rend bien le projet) ; vérifier qu'ils échouent parce que l'outil et l'inventaire n'existent pas
- [x] 1.2 Correction selon D1 et D2 : inventaire d'état dans `ProjectInspectionService`, `projects()` dans `MinosMcpBackend` et `MinosApplicationMcpBackend`, outil déclaré dans `MinosMcpTools` avec `TOOL_COUNT = 32` ; mettre à jour `MinosMcpToolsTest` (nombre en dur) ; vérifier par `./mvnw -B -ntp -pl minos-mcp,minos-application -am test` et `python scripts/architecture/check-module-boundaries.py`
- [x] 1.3 Preuve en lecture seule : étendre le test qui tient « Tout outil MCP répond sur un répertoire de données qu'il ne peut pas écrire » au nouvel outil (scénario « Répertoire de données en lecture seule ») ; dire sur quel système il s'exécute ; vérifier qu'aucun fichier de `MINOS_HOME` ne change

## 2. Entrées illisibles et borne

- [x] 2.1 Rouge : tests des trois scénarios de « La liste des projets du MCP isole une entrée de registre illisible », avec un fichier de registre tronqué comme dans les tests de `project list` de `minos-cli` ; vérifier qu'ils échouent
- [x] 2.2 Correction : rendu de `degradedCount` et `degraded` par `ProjectJson.degraded` ; vérifier que les tests 2.1 passent et qu'aucune réponse ne contient le chemin du fichier
- [x] 2.3 Rouge puis correction : tests « À la borne », « Juste au-delà de la borne » et « Argument refusé » (surfaces-publiques › La liste des projets du MCP est bornée) sur un backend de test à 1000 puis 1001 projets ; vérifier que `truncated` et `total` sont exacts aux deux valeurs

## 3. Erreur de projet inconnu

- [x] 3.1 Rouge : test MCP du scénario « Le MCP nomme son outil de liste » pour un nom inconnu, un nom ambigu et une référence de la forme d'un chemin, plus l'assertion que la CLI et l'API Java rendent le message d'avant (`ProjectReferenceErrorTest`, `ProjectReferenceErrorApiTest`) ; vérifier que seul le test MCP échoue
- [x] 3.2 Correction selon D3 dans `MinosMcpTools` ; régénérer `minos-app/src/test/resources/characterization/mcp.golden` et `mcp-all-tools.golden` après relecture de chaque ligne changée ; vérifier par `./mvnw -B -ntp -pl minos-mcp,minos-application,minos-app -am test`

## 4. Documentation

- [x] 4.1 Mettre à jour `docs/user/mcp.md`, `docs/user/README.md`, `docs/user/cli.md`, `docs/developer/public-surfaces.md` et `docs/user/release-notes/unreleased.md` ; régénérer `docs/developer/generated/product-facts.md` par `python scripts/docs/product-facts.py` ; vérifier par `python scripts/docs/check-current-docs.py`
- [x] 4.2 Reporter les trois vues dessinées du design dans `docs/architecture/diagrams/capacites/surfaces-publiques.md`, corriger le libellé « 31 outils » de sa vue de composants, citer les preuves par `chemin#membre` et mettre à jour l'en-tête « Relevé au commit » ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 5. Clôture

- [x] 5.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 5.2 Rejouer `python .claude/scripts/run_gates.py`, dont `check-runtime-dynamic-consistency.py`, `check-hosted-control-plane-consistency.py` et `check-comment-language.py` ; vérifier qu'il passe
- [x] 5.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 5.4 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP, notes de version) ; vérifier que chacun est fait ou nommé comme reste
- [x] 5.5 Vérifier que le nom et la borne livrés sont ceux de D1 et D4, confirmés par le propriétaire (`decisions` de la campagne)

## Workflow follow-up

- Après la fusion, mettre à jour `docs/project/governance/STATUS.md` (changement livré) et `docs/project/governance/ROADMAP.md` (ligne 1 du tableau de l'étude du 25 décembre 2026). Les notes de version sont à jour.
- À l'archivage, ajouter au dossier `surfaces-publiques` la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive lister-les-projets-par-le-mcp -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
- Le changement `decrire-les-outils-mcp-sans-jalon` s'applique ensuite : ses instructions de serveur citent `minos_projects`.
