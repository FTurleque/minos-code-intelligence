# Tasks

Origine : feuille de route, « Profils d'outils MCP », et constat AUD-ARC-21 (information). Exigences de `surfaces-publiques`, citées par leur titre. À commencer après les changements nommés dans la proposition, « Dépendances et ordre ».

## 1. Découper le catalogue (AUD-ARC-21)

- [x] 1.1 Avant déplacement : lister avec le skill `minos-literal-gates` chaque texte de `MinosMcpTools.java` lu par un gate (D7) et confirmer la liste au HEAD : les cinq gates de D7, le script historique `scripts/m15/run-final.ps1`, hors périmètre, et les deux scopes JaCoCo `m19-m20-mcp-catalogue` et `mcp-mapping`
- [x] 1.2 Découpage selon D7, sans changer un texte publié ; vérifier par les tests ciblés de `minos-mcp` et `minos-app`, golden `mcp-all-tools` identique à l'octet, et golden `mcp-tools-list` généré sur le code d'avant le découpage (Sans choix, le catalogue MCP complet est inchangé)
- [x] 1.3 Adapter les cinq gates et le préfixe du scope JaCoCo à l'ensemble des fichiers du catalogue ; mutations qui doivent rougir : retirer un nom d'outil exigé, écrire un texte interdit dans une classe de famille, retirer un fichier de famille de la liste lue ; vérifier par les auto-tests de ces gates, `python scripts/docs/product-facts.py --check` et `python scripts/quality/check-jacoco.py --self-test`
- [x] 1.4 DATA-0034, `docs/architecture/adr/DATA-0034-partial-runtime-observations-with-explicit-static-correlation.md`, puce « il interdit `minos_runtime_import` dans `MinosMcpTools` » : écrire « dans tous les fichiers du catalogue MCP », sans changer la décision ; vérifier par `archgate check` et `python scripts/quality/check-runtime-dynamic-consistency.py`

## 2. Choisir au lancement

- [x] 2.1 Rouge : dans `minos-cli`, tests de `McpCommandLine` (aucune option, `all`, `core`, inconnue, sans valeur, répétée, argument de trop ; home absent et non créé, sortie standard vide) ; dans `minos-mcp`, tests de `McpToolProfile` (15 noms, tous au catalogue, fermés sur les noms cités par descriptions, schémas, instructions et messages, avec au moins un nom relevé) et de `main` sur une valeur inconnue dans une JVM fille ; dans `minos-app`, session réelle `core` et parité des deux énumérations
- [x] 2.2 Correction selon D1 à D4 : `McpCommandLine`, `McpToolSelection`, `McpLaunchRoute.run(Path, McpToolSelection)`, `McpToolProfile`, filtre dans `MinosMcpServer`, aide de `minos mcp` ; golden `mcp-core-tools` généré, relu, puis rejoué sans la propriété d'écriture ; vérifier par les tests ciblés de `minos-mcp`, `minos-cli` et `minos-app`
- [x] 2.3 Preuve : l'appel d'un outil non exposé est refusé sans que le backend soit appelé, et le même backend est appelé par un outil exposé ; retirer le filtre doit faire échouer le test

## 3. Backend Docker

- [x] 3.1 Rouge : tests de `DockerMcpTransport` avec un exécuteur simulé : arguments transmis pour `core`, aucun argument sans option, étiquette absente refusée avec `core` et acceptée sans option, aucune session ouverte après un refus (Un conteneur qui ignore le choix d'outils MCP est refusé)
- [x] 3.2 Correction selon D5 : étiquette dans `docker/Dockerfile.mcp` et `docker/Dockerfile.mcp.release`, lecture et refus dans `DockerMcpTransport` ; vérifier par `McpBackendRouterTest` et par les gates Docker de `run_gates.py`
- [x] 3.3 Rouge puis correction : aucun gate ne lit les étiquettes des Dockerfiles ; un test de contrat de `minos-app`, dans le paquet de tests `com.minos.packaging`, exige `io.minos.mcp.tools` sur les étapes `query` et `admin` de `docker/Dockerfile.mcp.release` et sur `docker/Dockerfile.mcp`, avec une valeur égale aux choix admis ; vérifier qu'il échoue quand l'étiquette est retirée d'une seule étape ou réduite à `all`

## 4. Documentation et mesure

- [x] 4.1 Documentation, avec la taille de `core` écrite en lettres (« quinze outils », D1) : `docs/user/mcp.md` (option, liste de `core`, ni protection ni recommandation, sort d'une entrée modifiée selon le client, à l'installation et à la désinstallation), `docs/user/cli.md`, `docs/user/docker-runtime.md`, `docs/developer/public-surfaces.md`, `docs/architecture/diagrams/seq-mcp-startup.md`, notes `unreleased.md` ; reporter les six vues dans `docs/architecture/diagrams/capacites/surfaces-publiques.md`, preuves par `chemin#membre` ; vérifier par `python scripts/docs/check-current-docs.py`, `python scripts/docs/product-facts.py --check` et `python scripts/docs/check-capability-dossiers.py`
- [x] 4.2 Remplacer dans `ROADMAP.md` l'idée « Profils d'outils MCP » par ce qui reste : la mesure U6-03, `NOT_RUN`. Vérifier qu'aucune page ne recommande `core`

## 5. Clôture

- [x] 5.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 5.2 Rejouer `python .claude/scripts/run_gates.py --fast`, les auto-tests des gates modifiés et `archgate check` ; vérifier qu'ils passent, et que les règles exécutées sont en nombre non nul
- [x] 5.3 Valider les spécifications par `openspec validate --all --strict`
- [x] 5.4 Lister les documents à mettre à jour avant archivage (`STATUS.md`, `ROADMAP.md`, notes de version, suivi de AUD-ARC-21) ; vérifier que chacun est fait ou nommé comme reste

## À vérifier après la fusion

Hors des cases : ces preuves n'empêchent pas l'archivage, le pilote les rapporte.

- Propriétaire, sur un poste avec Docker : reconstruire l'image de développement, lancer `minos mcp --tools core` et lire `tools/list` ; refaire avec un conteneur d'une image publiée antérieure et constater le refus. Ne pas lancer `docker/scripts/prod-mcp.ps1` ni `prod-mcp-release.ps1`.
- Propriétaire, sur un budget de modèle : mesure U6-03, mêmes tâches, même modèle et même client, catalogue complet contre `core` ; publier réussite, appels et tokens, résultat négatif compris. Sans budget, elle reste `NOT_RUN` et rien n'est recommandé.
- Pilote, sur le résultat intégré : suite Maven complète et `python .claude/scripts/run_gates.py` avec tous ses auto-tests.
- CI : `check-jacoco.py` sur les rapports des deux systèmes ; le scope `m19-m20-mcp-catalogue` couvre maintenant toutes les classes du catalogue.
- SonarCloud juge la couverture des classes de familles déplacées.

## Workflow follow-up

- À l'archivage, déplacer sous « Traçabilité » les cinq lignes de « Exigences à rattacher à l'archivage » du dossier `surfaces-publiques.md`, retirer cette section, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement, puis vérifier que la spec garde sa section `## Documentation liée`.
