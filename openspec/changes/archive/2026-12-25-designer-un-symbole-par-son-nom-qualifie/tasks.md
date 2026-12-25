## 1. Résolution

- [x] 1.1 Rouge : tests de `minos-mcp` pour les neuf scénarios, avec un backend de test qui compte les requêtes reçues, et test qui dérive du schéma les outils publiant `symbolId` ; vérifier qu'ils échouent parce que `qualifiedName` est refusé comme argument inconnu
- [x] 1.2 Correction selon D1 à D4 : résolution dans `ProjectQueryService`, lecture « exactement un » dans `MinosMcpTools`, schémas dans `McpToolSchemas` ; relire `mcp.golden` et `mcp-all-tools.golden` et vérifier que les appels par identifiant n'y changent pas ; vérifier par `./mvnw -B -ntp -pl minos-application,minos-mcp,minos-app -am test`
- [x] 1.3 Compléter les descriptions des dix outils (« symbolId from minos_find_symbols, or qualifiedName ») et vérifier que le test de `decrire-les-outils-mcp-sans-jalon` passe toujours

## 2. Documentation

- [x] 2.1 Mettre à jour `docs/user/mcp.md` et les notes de version ; vérifier par `python scripts/docs/check-current-docs.py`

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 3.2 Reporter les vues dessinées du design dans `docs/architecture/diagrams/capacites/surfaces-publiques.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [x] 3.3 Rejouer `python .claude/scripts/run_gates.py` en entier ; vérifier qu'il passe
- [x] 3.4 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 3.5 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP, notes de version) ; vérifier que chacun est fait ou nommé comme reste. Faits : `docs/user/mcp.md`, `docs/developer/public-surfaces.md`, `docs/user/release-notes/unreleased.md`, dossier `surfaces-publiques.md` et son index. Sans objet : STATUS et ROADMAP, qui ne décrivent pas les arguments des outils MCP. Reste à l'archivage : les deux lignes de traçabilité du dossier

## Workflow follow-up

- À l'archivage, ajouter au dossier de chaque capacité touchée la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive designer-un-symbole-par-son-nom-qualifie -y`), puis vérifier que les specs de référence gardent leur section `## Documentation liée`.
