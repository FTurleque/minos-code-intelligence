# Tasks

Origine : feuille de route, « Mise à jour quand les fichiers changent » (U5-02 et U5-03 de l'étude d'octobre 2026 ; aucun constat d'audit). Exigences de `decouverte-et-negociation`, citées par leur titre. **Le groupe 1 peut arrêter le changement.**

## 1. Mesurer, puis décider

- [ ] 1.1 Écrire le banc de mesure hors du produit : un `main` dans les sources de test de `minos-bootstrap`, non joué par Surefire comme `SnapshotScalabilityBenchmark`, et son mode d'emploi dans `benchmarks/` ; il mesure les points 1 à 4 du design pour les deux mécanismes de D2 et écrit ses résultats hors du dépôt ; vérifier sur une fixture qu'une modification omise exprès est bien comptée comme manquée
- [ ] 1.2 Mesurer sous Windows, langages indexables nativement, avec au moins cinq répétitions par point ; noter version, matériel, nombre de fichiers et dispersion ; Java y est `NOT_RUN` (SEC-0074)
- [ ] 1.3 Mesurer sous Linux, Java compris, avec le bac à sable réel ; un langage dont l'indexeur manque est `NOT_RUN`, jamais estimé
- [ ] 1.4 Publier la mesure et son verdict dans `docs/project/research/minos-evolution-2026-10/`, selon les critères du design ; si le verdict est favorable et complet, écrire dans le design le mécanisme retenu, la durée de calme et ses bornes
- [ ] 1.5 **(manuelle)** Si le verdict est défavorable ou incomplet, s'arrêter ici : le propriétaire décide de poursuivre, de réduire le périmètre ou d'abandonner ; écrire sa décision et sa date dans le design avant toute tâche du groupe 2

## 2. Surveiller

- [ ] 2.1 Rouge : `ProjectWatchServiceTest` dans `minos-application`, avec une source d'événements, une horloge et une indexation simulées : démarrage périmé, rafale de cent, calme prolongé, changement pendant l'indexation, empreinte non promue, échec puis correction, perte d'événements avec et sans différence, couverture perdue, arrêt dans chaque état ; chaque assertion « aucun run » suit un run compté dans le même test
- [ ] 2.2 Correction : `ProjectWatchService`, `SourceChangeFeed`, `WatchListener` selon D3 à D5, sans coordonner d'étape d'indexation ; vérifier par `./mvnw -B -ntp -pl minos-application -am test`, `python scripts/architecture/check-module-boundaries.py`, et par deux contrôles temporaires qui doivent rougir : relancer sur empreinte non promue sans changement, ignorer le signal de perte
- [ ] 2.3 Rouge puis correction : implémentation réelle de `SourceChangeFeed` selon le mécanisme retenu, testée sur de vrais fichiers sous Windows et sous Linux : création, modification, suppression, renommage, répertoire créé avec son contenu, fichier ignoré, règle d'exclusion modifiée pendant la surveillance et appliquée au passage suivant, passages répétés dont le total dépasse un budget de test sans refus alors qu'un seul passage trop grand est refusé, lien symbolique non suivi ; attentes sur un signal observé, jamais sur un délai fixe ; garder la politique ou le budget entre deux passages doit faire échouer ces tests

## 3. Commande

- [ ] 3.1 Rouge : `WatchCommandTest` dans `minos-cli` (usage, bornes de `--quiet-period`, refus au démarrage avec le code 1, textes d'échec sans chemin absolu) et test de `minos-app` qui prouve qu'un serveur MCP ouvert ne crée aucun run après une modification, alors que `minos index` en crée un
- [ ] 3.2 Correction : `WatchCommand`, câblage dans `MinosCli` et `MinosCliRunner`, commande classée dans `LazyWiringGuardTest` et `StableCliHelpTest` ; vérifier par `./mvnw -B -ntp -pl minos-cli,minos-app -am test`
- [ ] 3.3 Preuve sous Linux : un processus fils réel surveille une fixture, reçoit un signal d'arrêt pendant une indexation, sort avec le code 0, puis `minos index` réussit
- [ ] 3.4 **(manuelle)** Preuve sous Windows : même essai avec Ctrl+C dans un terminal, sur un projet TypeScript ; noter le code de sortie et l'absence de processus d'indexeur restant
- [ ] 3.5 Documentation : `docs/user/autonomous-indexing.md` et `docs/user/cli.md` (coût mesuré, langages et systèmes qualifiés, réindexation complète à chaque fois, historiques remplacés en trois mises à jour), `docs/developer/indexing-and-storage.md`, notes `unreleased.md`, `product-facts.md` régénéré, idée retirée de `ROADMAP.md` ; reporter les vues « Composants », « Séquence », « États », « Domaine » et « Cas d'utilisation » dans `docs/architecture/diagrams/capacites/decouverte-et-negociation.md`, preuves par `chemin#membre` ; vérifier par `python scripts/docs/check-current-docs.py` et `python scripts/docs/check-capability-dossiers.py`

## 4. Clôture

- [ ] 4.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 Rejouer `python .claude/scripts/run_gates.py` en entier et `archgate check` ; vérifier qu'ils passent, et que les règles exécutées sont en nombre non nul
- [ ] 4.3 Valider les spécifications par `openspec validate --all --strict`
- [ ] 4.4 Lister les documents à mettre à jour avant archivage (`STATUS.md`, `ROADMAP.md`, notes de version, dossier) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Si le propriétaire abandonne après la mesure : `openspec archive actualiser-l-index-quand-les-fichiers-changent --skip-specs`, pour ne fusionner aucune exigence, et mettre à jour l'idée dans `ROADMAP.md` avec le résultat.
- Sinon, à l'archivage, ajouter les cinq exigences à la traçabilité du dossier `decouverte-et-negociation.md`, puis rejouer `check-capability-dossiers.py`, et vérifier que la spec garde sa section `## Documentation liée`.
