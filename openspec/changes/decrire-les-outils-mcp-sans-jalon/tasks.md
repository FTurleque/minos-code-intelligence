## 1. Descriptions

- [ ] 1.1 Rouge : ajouter à `MinosMcpToolsTest` le contrôle du motif de jalon sur chaque description, ses deux cas de contrôle (« Jalon réintroduit », « Mot qui n'est pas un jalon ») et le test qui dérive du schéma les outils publiant la propriété `symbolId` (surfaces-publiques › La description d'un outil MCP ne cite aucun jalon interne ; › Un outil MCP qui exige un identifiant de symbole dit d'où il vient) ; vérifier que le premier échoue sur six outils et le second sur dix, et que l'ensemble examiné n'est pas vide
- [ ] 1.2 Correction selon D2 et D3 : réécrire les six descriptions et compléter les dix, en gardant mot pour mot les mises en garde existantes ; vérifier par `./mvnw -B -ntp -pl minos-mcp -am test`, `python scripts/quality/check-comment-language.py` et `python scripts/quality/check-milestone-identifiers.py`
- [ ] 1.3 Relire les descriptions de tous les outils contre le comportement du code (une affirmation, une preuve `chemin#membre`) et consigner dans le design le tableau avant/après des descriptions changées

## 2. Instructions du serveur

- [ ] 2.1 Rouge : étendre `MinosMcpServerIntegrationTest` aux deux scénarios de « Les instructions du serveur MCP nomment l'outil d'entrée » ; vérifier qu'il échoue sur l'absence de `minos_projects` dans les instructions
- [ ] 2.2 Correction selon D4 dans `MinosMcpServer` ; vérifier par `./mvnw -B -ntp -pl minos-mcp,minos-app -am test`

## 3. Documentation

- [ ] 3.1 Aligner la colonne « Usage » du catalogue de `docs/user/mcp.md` sur les descriptions ; reporter les deux vues du design dans `docs/architecture/diagrams/capacites/surfaces-publiques.md` avec leurs preuves par `chemin#membre` et l'en-tête « Relevé au commit » ; vérifier par `python scripts/docs/check-current-docs.py` et `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [ ] 4.1 Remplir la matrice de traçabilité du design ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 Rejouer `python .claude/scripts/run_gates.py` ; vérifier qu'il passe
- [ ] 4.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [ ] 4.4 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter au dossier `surfaces-publiques` la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive decrire-les-outils-mcp-sans-jalon -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
