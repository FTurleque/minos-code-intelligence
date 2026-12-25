## 1. Rendu partagé

- [ ] 1.1 Caractérisation : relever la sortie de `minos git-activity` en texte et en JSON, avec et sans `--include-author-emails`, sur le dépôt de caractérisation (goldens existants de `minos-app` ou test dédié) ; vérifier que le relevé existe avant tout déplacement (analyse-git › Le rendu partagé de l'activité Git laisse la sortie de la CLI inchangée)
- [ ] 1.2 Déplacer le rendu JSON vers `minos-application` selon D1, bornes en constantes partagées selon D4 ; appliquer `minos-literal-gates` avant et après ; vérifier par `./mvnw -B -ntp -pl minos-application,minos-cli,minos-app -am test` que le relevé 1.1 est identique octet pour octet, et par `python scripts/architecture/check-module-boundaries.py`

## 2. Outil MCP

- [ ] 2.1 Rouge : tests de `minos-mcp` et de `minos-app` pour les scénarios des deux premières exigences, sur un dépôt Git de test créé comme dans `McpAuthorEmailGuardTest` ; vérifier qu'ils échouent parce que l'outil n'existe pas
- [ ] 2.2 Correction selon D2 et D3 : `gitActivity` dans `MinosMcpBackend` et `MinosApplicationMcpBackend`, schéma dans `McpToolSchemas`, outil dans `MinosMcpTools` avec `TOOL_COUNT` incrémenté ; vérifier par `./mvnw -B -ntp -pl minos-mcp,minos-app -am test`
- [ ] 2.3 Réécrire le commentaire de `McpAuthorEmailGuardTest` (le MCP a un outil Git, le garde tient son absence d'identité) et vérifier que le garde appelle bien le nouvel outil (nombre d'outils appelés égal à `TOOL_COUNT`)
- [ ] 2.4 Passer `minos-security-checklist` (dépôts analysés, sorties) ; exécuter `archgate check` et consigner dans le design le résultat de la règle e-mail de DATA-0019

## 3. Documentation

- [ ] 3.1 Mettre à jour `docs/user/mcp.md`, `docs/developer/public-surfaces.md`, `docs/developer/multi-repo-git.md` et les notes de version ; régénérer `product-facts.md` ; vérifier par `python scripts/docs/check-current-docs.py`
- [ ] 3.2 Vérifier qu'aucun nom d'auteur ne sort par le MCP (D2, confirmé par le propriétaire dans `decisions` de la campagne)

## 4. Clôture

- [ ] 4.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 Reporter les vues dessinées du design dans `docs/architecture/diagrams/capacites/analyse-git.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 4.3 Rejouer `python .claude/scripts/run_gates.py` en entier ; vérifier qu'il passe
- [ ] 4.4 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [ ] 4.5 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP, notes de version) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter au dossier de chaque capacité touchée la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive rendre-l-activite-git-par-le-mcp -y`), puis vérifier que les specs de référence gardent leur section `## Documentation liée`.
