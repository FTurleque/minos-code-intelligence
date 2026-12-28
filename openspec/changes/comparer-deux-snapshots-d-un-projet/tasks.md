# Tasks

Origine : feuille de route, « Comparer deux états du code » (aucun constat d'audit). Exigences citées par leur titre.

## 1. Lire un snapshot conservé

- [ ] 1.1 Rouge : tests de `minos-engine` (comportement par défaut du port), puis de `FileSymbolSnapshotStore` dans `minos-storage` : ordre actif puis historiques, lecture par identifiant, charge altérée, même contenu publié en V2 puis V3 sous un identifiant (listé une fois), réservation rendue après échec, vue active toujours servie par `cacheStats()` ; vérifier qu'ils échouent parce que les méthodes n'existent pas (persistance-snapshots › Les snapshots conservés d'un projet se listent et se lisent par identifiant ; › La lecture d'un snapshot historique n'entre pas dans le cache de vues)
- [ ] 1.2 Correction : `RetainedSnapshot`, méthodes par défaut `retainedSnapshots` et `readRetained`, implémentation fichier selon D1, D4 et D6, lecture de l'en-tête sans décoder les symboles ; vérifier par `./mvnw -B -ntp -pl minos-engine,minos-storage -am test`
- [ ] 1.3 Rouge puis correction : mêmes scénarios sur `PostgresCodeKnowledgeSnapshotStore`, dans une classe de test qui utilise le serveur fourni de l'extérieur comme les tests PostgreSQL existants ; vérifier que la classe s'exécute (nombre de tests supérieur à zéro, aucun saut) et que la taille est lue avant la charge utile
- [ ] 1.4 Preuve : refus de mémoire sur les deux stores, avec un budget réduit, et message existant inchangé ; rejouer `python scripts/architecture/check-module-boundaries.py` et `python scripts/quality/check-jacoco.py` sur les rapports des modules touchés
- [ ] 1.5 Documentation : `docs/developer/indexing-and-storage.md` (lecture d'un snapshot conservé, ordre, absence de bail) ; reporter les vues « Composants » et « Séquence » dans `docs/architecture/diagrams/capacites/persistance-snapshots.md`, preuves par `chemin#membre`, « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 2. Comparer

- [ ] 2.1 Rouge : tests de `SnapshotComparisonService` dans `minos-application`, avec des snapshots construits en mémoire : ajout, retrait, changement de fichier, signature changée, toutes les lignes décalées avec des identifiants différents, doublons en nombre égal puis différent, symbole sans nom qualifié, symbole externe, indexeur différent, empreinte absente, identifiant inconnu, actif demandé, historique effacé entre la liste et la lecture ; chaque assertion « aucune différence » vérifie aussi que `comparedSymbolCount` est positif
- [ ] 2.2 Correction : service, types de la vue « Domaine », rendu texte et JSON dans `com.minos.output`, exposition par `MinosApplication` ; vérifier par `./mvnw -B -ntp -pl minos-application -am test` et par un contrôle temporaire : remplacer la clé par `Symbol.id` doit faire échouer le test des lignes décalées

## 3. Commande

- [ ] 3.1 Rouge : `CompareCommandTest` dans `minos-cli` (usage, `--limit` à 0, 1, 1000 et 1001, code 0 avec différences, code 1 et sortie standard vide pour chaque refus, valeurs hostiles neutralisées en texte), et golden `cli-compare` de `minos-app` absent (surfaces-publiques › minos compare rend les différences entre un snapshot conservé et l'actif ; › Un snapshot qui n'est pas conservé est refusé explicitement)
- [ ] 3.2 Correction : `CompareCommand`, câblage dans `MinosCli` et `MinosCliRunner`, commande classée dans `LazyWiringGuardTest` et `StableCliHelpTest` ; golden généré puis relu, aucun golden existant modifié ; vérifier par `./mvnw -B -ntp -pl minos-cli,minos-app -am test`
- [ ] 3.3 Documentation : section « Comparer deux index » de `docs/user/cli.md` (ce que la commande dit, ce qu'elle ne dit pas, trois indexations effacent la plus ancienne référence, langages non qualifiés), notes `unreleased.md`, `product-facts.md` régénéré par `python scripts/docs/product-facts.py`, ligne « Comparer deux états du code » retirée des idées de `ROADMAP.md` ; reporter les vues « Activité », « Domaine » et « Cas d'utilisation » dans `surfaces-publiques.md` ; vérifier par `python scripts/docs/check-current-docs.py` et `python scripts/docs/check-capability-dossiers.py`
- [ ] 3.4 Mesure : comparer deux indexations réelles d'un projet Java et d'un projet TypeScript avec surcharges, et le corpus du banc de scalabilité ; écrire dans ce design durée, tas, clés ambiguës et langages essayés, sans en faire un seuil
- [ ] 3.5 **(manuelle)** Si un poste Linux dispose des indexeurs Python, C#, Go, Rust ou C/C++, rejouer 3.4 sur une fixture de chacun et compléter la qualification ; sinon laisser ces langages « non qualifiés » dans la page utilisateur

## 4. Clôture

- [ ] 4.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 Rejouer `python .claude/scripts/run_gates.py` en entier et `archgate check` ; vérifier qu'ils passent, et que les règles exécutées sont en nombre non nul
- [ ] 4.3 Valider les spécifications par `openspec validate --all --strict`
- [ ] 4.4 Lister les documents à mettre à jour avant archivage (`STATUS.md`, `ROADMAP.md`, notes de version, dossiers) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- À l'archivage, ajouter les six exigences à la traçabilité des dossiers `persistance-snapshots.md` et `surfaces-publiques.md`, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement, puis vérifier que les deux specs gardent leur section `## Documentation liée`.
