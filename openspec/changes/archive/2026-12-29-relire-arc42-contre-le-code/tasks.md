# Tasks

## 1. Retour arrière (AUD-DOC-01)

- [x] 1.1 Rouge : ajouter à `scripts/docs/check-current-docs.py` un validateur du retour arrière, appelé par `evaluate()` (`controles-de-fusion` › Le retour à une version antérieure est documenté avec ses conditions) : section 13 bis unique, trois données dans cette section, phrase interdite et renvoi dans la page 08 ; vérifier que le gate échoue sur le dépôt et nomme le fichier
- [x] 1.2 Correction : relire dans les tags `v1.2.0` et `v1.3.0` (`git show <tag>:<chemin>`) les formats du tableau du design (snapshot, schéma PostgreSQL, index sémantique, table des montages Docker), écrire la section « 13 bis. Revenir à une version antérieure » de `docs/user/production-installation.md`, faire renvoyer la ligne 288 et `08-concepts-transverses.md:136` à elle ; distinguer ce qui est vérifié de ce qui est déduit
- [x] 1.3 Preuve : déclarer dans `STRUCTURED_MUTATIONS` section retirée, section doublée, et une mutation par donnée retirée de cette seule section ; vérifier par `python scripts/docs/check-current-docs.py --self-test` qu'elles sont toutes refusées, puis que le gate réussit ; retirer l'appel du validateur dans `evaluate()` et constater que l'auto-test échoue (mutations déclarées pour une règle jamais contrôlée), puis le remettre
- [x] 1.4 Vérifier l'ancre du renvoi par `python scripts/docs/check-archived-change-links.py`, et `python scripts/quality/check-current-docs-vertical-extension.py --self-test`, qui rejoue la même évaluation

## 2. Relecture des sections 01, 02, 03, 04, 07, 08 et 12 (AUD-DOC-01)

- [x] 2.1 Rouge : ajouter la règle de la ligne de relecture pour les sept pages (`controles-de-fusion` › Les sections arc42 relues portent la date de leur relecture), dans une liste de chemins explicite ; vérifier que le gate échoue
- [x] 2.2 Correction : corriger chaque ligne du tableau « Écarts » du design dans les sections 01, 02, 03, 04 et 12, les 3,88 ms de `01:58` compris, chaque remplacement étant relu dans la source citée au commit de relecture (D3)
- [x] 2.3 Correction : même travail dans 07 et 08, les 3,88 ms de `08:116` compris ; dans 07 § 7.2 montrer scip-java par WSL2 sous Windows et renvoyer au catalogue pour les providers, dans 07 § 7.3 renvoyer à `docs/architecture/diagrams/application/deployment-docker-connecte.md`
- [x] 2.4 Relire chaque section en entier avant d'y écrire sa ligne de relecture, puis remplacer la date unique de `docs/architecture/README.md` par un renvoi aux dates des sections ; vérifier par le gate et son auto-test qu'une mutation par page et une date sans commit sont refusées
- [x] 2.5 Documentation : décrire les deux règles et leur limite dans `docs/developer/quality-gates.md`, et ajouter les deux règles à la vue « Comment les documents, leurs liens et leurs preuves sont-ils tenus au dépôt ? » de `docs/architecture/diagrams/capacites/controles-de-fusion.md`, sans nouveau diagramme

## 3. Clôture

- [x] 3.1 Rechercher dans arc42 les textes corrigés (`git grep -nE "codec v2|Advanced Installer|CALL_RELATIONSHIPS|Futurs providers" -- docs/architecture/arc42`) : aucune occurrence hors de la section 11, historique
- [x] 3.2 Mettre à jour la matrice de traçabilité du design en nommant les preuves manquantes
- [x] 3.3 Vérifier le dossier par `python scripts/docs/check-capability-dossiers.py` et les specs par `openspec validate --all --strict`
- [x] 3.4 Rejouer `python .claude/scripts/run_gates.py --fast`, les auto-tests des scripts touchés (`check-current-docs.py --self-test`, `check-current-docs-vertical-extension.py --self-test`) et `openspec validate --all --strict` ; la série complète est lancée en fin de sprint sur le résultat intégré
- [x] 3.5 Lister les documents restants avant archivage (STATUS, ROADMAP, notes de version) et dire pour chacun fait ou sans objet : STATUS sans objet (aucune livraison), ROADMAP sans objet (aucun jalon), notes de version sans objet (aucun comportement du produit ne change), dossier `controles-de-fusion` fait

## Workflow follow-up

- Archiver le changement sur la branche de campagne, avant le push (`openspec archive relire-arc42-contre-le-code -y`), puis vérifier que la spec garde sa section `## Documentation liée`.
- À l'archivage, ajouter au dossier `controles-de-fusion` une ligne de traçabilité par exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
