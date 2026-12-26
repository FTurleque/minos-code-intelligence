## 1. Mesure

- [x] 1.1 Mesurer le temps de `ProjectFingerprintService.capture` sur le corpus de `benchmarks/scalability` (commande, machine, commit) et le consigner dans le design ; ne cocher qu'avec la valeur relevée

## 2. Service et outil

- [x] 2.1 Rouge : tests de `minos-application` pour les scénarios des deux premières exigences, avec un registre d'indexeurs qui compte ses appels et l'assertion positive que la référence a été lue ; tests de `minos-mcp` pour le schéma et la borne `limit` (0, 1, 1000, 1001) ; vérifier qu'ils échouent parce que le service n'existe pas
- [x] 2.2 Correction selon D1, D2 et D4 : service dans `minos-application`, construction par la façade `MinosApplication` (`minos-bootstrap` fournit déjà les ports et ne change pas), opération et outil dans `minos-mcp` avec `TOOL_COUNT` incrémenté ; vérifier par `./mvnw -B -ntp -pl minos-application,minos-bootstrap,minos-mcp -am test` et `python scripts/architecture/check-module-boundaries.py`
- [x] 2.3 Rouge puis correction : tests des trois scénarios de « Une fraîcheur réutilisée est déclarée » avec une horloge de test, sur le modèle des tests de `SourceStateKeyMemo` ; vérifier le nombre de lectures de l'arbre
- [x] 2.4 Étendre au nouvel outil le test qui tient « Tout outil MCP répond sur un répertoire de données qu'il ne peut pas écrire » ; il s'exécute sous Windows (refus par ACL) et sous Linux (WSL, fichiers en `0400`), voir le design

## 3. Goldens et documentation

- [x] 3.1 Étendre `A2SurfaceCharacterizationTest` et régénérer `mcp-all-tools.golden` après relecture ; mettre à jour `docs/user/mcp.md`, `docs/user/autonomous-indexing.md`, `docs/developer/public-surfaces.md` et les notes de version ; régénérer `product-facts.md` ; vérifier par `./mvnw -B -ntp -pl minos-app -am test` et `python scripts/docs/check-current-docs.py`

## 4. Clôture

- [x] 4.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 4.2 Reporter les vues dessinées du design dans `docs/architecture/diagrams/capacites/surfaces-publiques.md`, preuves par `chemin#membre`, en-tête « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [x] 4.3 Rejouer `python .claude/scripts/run_gates.py` en entier ; vérifier qu'il passe
- [x] 4.4 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 4.5 Lister les documents à mettre à jour avant archivage (STATUS, ROADMAP, notes de version) ; vérifier que chacun est fait ou nommé comme reste. Faits : `docs/user/mcp.md`, `docs/user/cli.md`, `docs/user/README.md`, `docs/user/autonomous-indexing.md`, `docs/user/release-notes/unreleased.md`, `docs/developer/public-surfaces.md`, `docs/developer/generated/product-facts.md`, dossier `surfaces-publiques.md` et son index. Restes à l'archivage : les trois lignes de traçabilité du dossier, STATUS et ROADMAP

## Workflow follow-up

- À l'archivage, ajouter au dossier de chaque capacité touchée la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive dire-la-fraicheur-du-snapshot-par-le-mcp -y`), puis vérifier que les specs de référence gardent leur section `## Documentation liée`.
