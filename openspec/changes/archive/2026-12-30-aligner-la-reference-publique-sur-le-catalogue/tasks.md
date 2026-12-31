# Tasks

## 1. Aide générale (AUD-DOC-08, module `minos-cli`)

- [x] 1.1 Rouge : dans `StableCliHelpTest`, remplacer la recherche de sous-chaîne de `theCommandTableMatchesTheTopLevelUsage` par une lecture des lignes de commande de l'aide, comparée dans les deux sens aux commandes acceptées (`statelessHelpCommands()` et commandes du lanceur) et exigeant la ligne `semantic projection` ; ajouter les cas « ligne `index` retirée, `index-status` gardée » et « ligne sans commande » sur une copie de l'aide ; constater l'échec sur `mcp` et `semantic projection` (`surfaces-publiques` › L'aide générale nomme chaque commande publique acceptée)
- [x] 1.2 Correction : ajouter les deux lignes à l'aide de `MinosCli`, nommer dans `MinosCliRunner` la liste des commandes du lanceur utilisée par `isKnownCommand`, corriger la Javadoc de `statelessHelpCommands()` ; vérifier par les tests ciblés de `minos-cli` (`./mvnw -B -ntp -pl minos-cli -am test -Dtest=…`) : `StableCliHelpTest`, `WslWorkerLaunchTest`, `MinosCliTest`, `MinosLauncherTest`, `ExplorerCommandLineTest`, `ExplorerCitedCommandsTest`, `LazyWiringGuardTest` et `CliParsingGuardTest`
- [x] 1.3 Régénérer le catalogue par `python scripts/docs/product-facts.py` ; vérifier que la seule différence est l'ajout des deux commandes ; dans le même changement, écrire dans `docs/user/release-notes/unreleased.md` que « `minos --help` liste désormais `minos mcp` et `minos semantic projection` », sans annoncer `mcp` comme nouvelle ; vérifier par `python scripts/docs/product-facts.py --check`. Le contrôle des annonces arrive après, avec `annoncer-les-commandes-livrees-depuis-la-derniere-release`

## 2. Guide de la CLI (AUD-DOC-08)

- [x] 2.1 Rouge : dans `scripts/docs/test_product_facts.py`, écrire les cas des scénarios de `controles-de-fusion` › Le guide de la CLI nomme chaque commande du catalogue et chaque opération ide, puis un cas sur le vrai guide ; constater que ce dernier nomme trois commandes et huit opérations
- [x] 2.2 Correction : ajouter le contrôle à `product-facts.py`, appelé depuis `main()` ; ajouter un cas qui passe par `main()` avec un guide incomplet, et vérifier qu'il rougit si l'appel est retiré
- [x] 2.3 Compléter `docs/user/cli.md` : `semantic status`, `hybrid status`, `ide handshake` et les huit opérations `ide`, chaque syntaxe relue dans l'aide de la commande ; vérifier par `python scripts/docs/product-facts.py --check`

## 3. Nombres d'outils et codes de sortie (AUD-DOC-09)

- [x] 3.1 Rouge : écrire dans `scripts/docs/test_product_facts.py` les cas des deux autres exigences de `controles-de-fusion`, dont « Five M27 tools » accepté face à « 27 tools » refusé, et les frontières du périmètre fermé de D4 (note numérotée, note à venir, plan daté, ADR, fichier généré) ; constater que le dépôt échoue sur trois pages et sur le code 3
- [x] 3.2 Correction : ajouter les deux contrôles, appelés depuis `main()` et éprouvés comme en 2.2
- [x] 3.3 Retirer les nombres de `docs/developer/architecture.md`, `semantic-hybrid-intelligence.md` et `runtime-dynamic-intelligence.md`, ajouter le code 3 à `docs/developer/public-surfaces.md`, retirer la date de `docs/developer/quality-gates.md` ; vérifier par `python scripts/docs/product-facts.py --check`
- [x] 3.4 Documentation : décrire les trois contrôles et leurs limites dans `docs/developer/quality-gates.md` (section du catalogue généré), reporter les vues dans les dossiers `controles-de-fusion` et `surfaces-publiques`, retirer du premier le trou déclaré sur les commandes absentes de l'aide, mettre à jour le nombre de diagrammes de l'index

## 4. Clôture

- [x] 4.1 Mettre à jour la matrice de traçabilité du design en nommant les preuves manquantes
- [x] 4.2 Vérifier les dossiers par `python scripts/docs/check-capability-dossiers.py` et les specs par `openspec validate --all --strict`
- [x] 4.3 Rejouer `python .claude/scripts/run_gates.py --fast`, `python scripts/docs/test_product_facts.py`, `archgate check`, puis les tests ciblés de 1.2 ; la série complète des gates et `./mvnw verify` reviennent au pilote de la campagne, avant le push
- [x] 4.4 Lister les documents restants avant archivage (STATUS, ROADMAP) et dire pour chacun fait ou sans objet

## Workflow follow-up

- Archiver le changement sur la branche de campagne, avant le push (`openspec archive aligner-la-reference-publique-sur-le-catalogue -y`), puis vérifier que les deux specs gardent leur section `## Documentation liée`.
- À l'archivage, déplacer sous « Traçabilité » les lignes de « Exigences à rattacher à l'archivage » des dossiers `surfaces-publiques` et `controles-de-fusion`, retirer ces deux sections, puis rejouer `check-capability-dossiers.py`.
