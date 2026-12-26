## 1. Rendu partagé

- [x] 1.1 Caractérisation : relever la sortie de `minos git-activity` en texte et en JSON, avec et sans `--include-author-emails`, sur le dépôt de caractérisation (goldens existants de `minos-app` ou test dédié) ; vérifier que le relevé existe avant tout déplacement (analyse-git › Le rendu partagé de l'activité Git laisse la sortie de la CLI inchangée)
- [x] 1.2 Déplacer le rendu JSON vers `minos-application` selon D1, bornes en constantes partagées selon D4 ; appliquer `minos-literal-gates` avant et après ; vérifier par `./mvnw -B -ntp -pl minos-application,minos-cli,minos-app -am test` que le relevé 1.1 est identique octet pour octet, et par `python scripts/architecture/check-module-boundaries.py`

## 2. Outil MCP

- [x] 2.1 Rouge : tests de `minos-mcp` et de `minos-app` pour les scénarios des deux premières exigences, sur un dépôt Git de test créé comme dans `McpAuthorEmailGuardTest` ; vérifier qu'ils échouent parce que l'outil n'existe pas
- [x] 2.2 Correction selon D2 et D3 : `gitActivity` dans `MinosMcpBackend` et `MinosApplicationMcpBackend`, schéma dans `McpToolSchemas`, outil dans `MinosMcpTools` avec `TOOL_COUNT` incrémenté ; vérifier par `./mvnw -B -ntp -pl minos-mcp,minos-app -am test`
- [x] 2.3 Réécrire le commentaire de `McpAuthorEmailGuardTest` (le MCP a un outil Git, le garde tient son absence d'identité) et vérifier que le garde appelle bien le nouvel outil (nombre d'outils appelés égal à `TOOL_COUNT`)
- [x] 2.4 Passer `minos-security-checklist` (dépôts analysés, sorties) ; exécuter `archgate check` et consigner dans le design le résultat de la règle e-mail de DATA-0019
- [x] 2.5 Rouge : dans `MinosMcpWriteProtectedHomeTest`, `minos_git_activity` sur un répertoire de données protégé en écriture et un projet dans un vrai dépôt Git ; vérifier qu'il échoue par le refus du propriétaire illisible
- [x] 2.6 Correction selon D7 dans `minos-integration-git`, avec les tests du dépôt d'un autre compte, du compte indéterminable et du fichier témoin possible ; vérifier sous Windows par `./mvnw -B -ntp -pl minos-mcp,minos-integration-git -am test`
- [x] 2.7 Rejouer les tests du changement sous Linux (WSL) : 93 tests, 0 échec, 1 sauté (cas du jeton, propre à Windows)

## 3. Documentation

- [x] 3.1 Mettre à jour `docs/user/mcp.md`, `docs/developer/public-surfaces.md`, `docs/developer/multi-repo-git.md` et les notes de version ; régénérer `product-facts.md` ; vérifier par `python scripts/docs/check-current-docs.py`
- [x] 3.2 Vérifier qu'aucun nom d'auteur ne sort par le MCP (D2, confirmé par le propriétaire dans `decisions` de la campagne)

## 4. Clôture

- [x] 4.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 4.2 Reporter les vues dessinées du design dans `docs/architecture/diagrams/capacites/analyse-git.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 4.3 Rejouer `python .claude/scripts/run_gates.py` en entier ; vérifier qu'il passe
- [x] 4.4 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 4.5 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP, notes de version) ; vérifier que chacun est fait ou nommé comme reste. Faits : `docs/user/mcp.md`, `docs/user/cli.md`, `docs/user/README.md`, `docs/user/release-notes/unreleased.md`, `docs/developer/public-surfaces.md`, `docs/developer/multi-repo-git.md`, `docs/developer/generated/product-facts.md`, dossier `analyse-git.md` et son index, vue V6 de `surfaces-publiques.md`. Restes à l'archivage : les six lignes de traçabilité du dossier, STATUS et ROADMAP

## Workflow follow-up

- À l'archivage, ajouter au dossier de chaque capacité touchée la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive rendre-l-activite-git-par-le-mcp -y`), puis vérifier que les specs de référence gardent leur section `## Documentation liée`.
