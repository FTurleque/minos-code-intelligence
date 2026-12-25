## 1. Lecture d'une plage

- [ ] 1.1 Rouge : tests de `minos-application` pour la lecture de plage (scénarios « Plage demandée », « Sans plage », « Budget dépassé », « Plage invalide », « Fichier inchangé », « Fichier modifié ») et tests de `minos-mcp` pour le schéma et ses bornes (« Budget hors bornes », aux valeurs 255, 256, 32768 et 32769), sur le modèle des tests existants de `LocalSourceReader` et de `MinosMcpToolsTest` (surfaces-publiques › Le MCP rend une plage bornée d'une source du snapshot actif ; › Une source rendue par le MCP déclare qu'elle vient du disque) ; vérifier qu'ils échouent parce que l'opération n'existe pas
- [ ] 1.2 Correction selon D1, D3 et D5 : lecture de plage dans `ProjectQueryService`, opération dans `MinosMcpBackend` et `MinosApplicationMcpBackend`, schéma dans `McpToolSchemas`, outil dans `MinosMcpTools` avec `TOOL_COUNT` incrémenté ; vérifier par `./mvnw -B -ntp -pl minos-mcp,minos-application -am test`, `python scripts/architecture/check-module-boundaries.py` et `python scripts/quality/check-private-io.py`

## 2. Périmètre de lecture

- [ ] 2.1 Rouge : tests des scénarios « Fichier présent mais non indexé » (avec un lecteur de sources qui compte ses ouvertures : zéro attendu), « Fichier absent » (égalité stricte des deux messages), « Chemin qui sort de la racine » et « Fichier indexé accepté » (assertion positive : le contrôle ne refuse pas tout) (surfaces-publiques › Le MCP ne lit que les fichiers connus du snapshot actif) ; vérifier que les trois refus échouent avant la correction
- [ ] 2.2 Correction selon D2 et D4 : contrôle d'appartenance par `CodeKnowledgeReader.findFileSymbols` avant toute ouverture, refus par `UsageException` au texte fixe ; vérifier que les tests 2.1 passent et que le message ne contient jamais la valeur reçue
- [ ] 2.3 Test du scénario « Lien symbolique à la place d'un fichier indexé », exécuté sous Linux et compté comme sauté ailleurs (pas de retour anticipé silencieux) ; vérifier par `./mvnw -B -ntp -pl minos-application -am test` sous Linux
- [ ] 2.4 Exécuter le test de 2.3 sous Linux depuis le poste (WSL ou conteneur, copie de l'arbre) et consigner dans le design qu'il est passé sous Linux et sauté sous Windows

## 3. Goldens et documentation

- [ ] 3.1 Étendre `A2SurfaceCharacterizationTest` au nouvel outil et régénérer `minos-app/src/test/resources/characterization/mcp-all-tools.golden` après relecture ; vérifier par `./mvnw -B -ntp -pl minos-app -am test`
- [ ] 3.2 Mettre à jour `docs/user/mcp.md` (catalogue, périmètre, limite assumée d'un secret présent dans une source indexée), `docs/developer/public-surfaces.md`, `docs/user/release-notes/unreleased.md` ; régénérer `docs/developer/generated/product-facts.md` ; vérifier par `python scripts/docs/check-current-docs.py`
- [ ] 3.3 Reporter les trois vues du design dans `docs/architecture/diagrams/capacites/surfaces-publiques.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [ ] 4.1 Remplir la matrice de traçabilité du design ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 Passer `minos-security-checklist` sur le changement (sorties, E/S privées, dépôt hostile) et rejouer `python .claude/scripts/run_gates.py` ; vérifier qu'il passe
- [ ] 4.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [ ] 4.4 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste
- [ ] 4.5 Vérifier que le nom de l'outil et son périmètre livrés sont ceux de D1 et D2, confirmés par le propriétaire (`decisions` de la campagne)

## Workflow follow-up

- À l'archivage, ajouter au dossier `surfaces-publiques` la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive lire-une-source-indexee-par-le-mcp -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
