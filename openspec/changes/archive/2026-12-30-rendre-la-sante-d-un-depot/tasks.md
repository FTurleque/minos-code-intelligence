# Tasks

Origine : feuille de route, « Rapport de santé d'un dépôt » (aucun constat d'audit). Exigences citées par leur titre.

## 1. Assembler les faits

- [x] 1.1 Rouge : dans `minos-integration-git`, un test ouvre un répertoire hors de tout dépôt et attend `NotAGitRepositoryException` avec le message actuel ; vérifier qu'il échoue parce que le type n'existe pas (program-graph-et-architecture › Une section de santé indisponible est déclarée sans faire échouer le rapport)
- [x] 1.2 Correction selon D4 ; vérifier par `./mvnw -B -ntp -pl minos-domain,minos-integration-git -am test -Dtest=…` sur les tests de l'erreur et de la lecture Git, `python scripts/quality/check-remote-distributed-consistency.py` et l'absence de différence sur le golden `cli-git`
- [x] 1.3 Rouge : `ProjectHealthServiceTest` dans `minos-application`, avec une vue d'architecture et une activité de test : cycle sans règles, règle non tenue, aucune règle, aucun module, hors Git, dépôt refusé, dépôt au format SHA-256, plus de dix modules, activité tronquée, fraîcheur non demandée (l'arbre n'est pas lu, compteur à zéro), demandée (compteur à un), arbre illisible, snapshot changé ; une seule lecture d'architecture comptée
- [x] 1.4 Correction selon D1, D5 et D6 : service, types de la vue « Domaine », répartition d'activité séparée dans `ProjectHotspotService`, rendu dans `com.minos.output`, exposition par `MinosApplication` ; vérifier par `./mvnw -B -ntp -pl minos-application -am test -Dtest=…` sur les tests de santé, d'activité et de fraîcheur, les tests de `ProjectHotspotService` inchangés, et `python scripts/architecture/check-module-boundaries.py`

## 2. Commande

- [x] 2.1 Rouge : `HealthCommandTest` dans `minos-cli` (usage, `--days` à 0, 1, 3650 et 3651, code 0 avec cycle et avec violation, code 1 sur règles invalides avant ouverture du stockage, aucune clé de score, aucun chemin absolu ni auteur sur un dépôt Git de test), et golden `cli-health` de `minos-app` absent
- [x] 2.2 Correction : `HealthCommand`, câblage dans `MinosCli` et `MinosCliRunner`, commande classée dans `LazyWiringGuardTest` et `StableCliHelpTest` ; golden généré puis relu, aucun golden existant modifié ; vérifier par `./mvnw -B -ntp -pl minos-cli,minos-app -am test -Dtest=…` sur les tests de commande, de surface et de caractérisation
- [x] 2.3 Documentation : section « Santé d'un dépôt » de `docs/user/cli.md` (dont la différence avec `doctor` et `architecture-check`, et le coût de `--freshness`), `docs/user/architecture-graph.md`, notes `unreleased.md`, `product-facts.md` régénéré par `python scripts/docs/product-facts.py`, ligne retirée des idées de `ROADMAP.md` ; vérifier par `python scripts/docs/check-current-docs.py`
- [x] 2.4 Reporter les vues « Composants », « Séquence », « Domaine » et « Cas d'utilisation » dans `docs/architecture/diagrams/capacites/program-graph-et-architecture.md`, preuves par `chemin#membre`, « Relevé au commit » à jour ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [x] 2.5 Preuve : exécuter la commande sur une fixture à modules et sur ce dépôt s'il est indexable sur le poste, écrire dans le design la durée avec et sans `--freshness`, ou `NOT_RUN` et sa raison ; vérifier que la page texte tient en 50 lignes, sinon ramener la liste à cinq modules dans D5, le contrat et les tests

## 3. Clôture

- [x] 3.1 Remplir la matrice de traçabilité du design avec les tests obtenus ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 3.2 Rejouer `python .claude/scripts/run_gates.py --fast` et `archgate check` après le commit ; vérifier qu'ils passent, et que les règles exécutées sont en nombre non nul (la série complète et `./mvnw verify` reviennent au pilote de la campagne, avant le push)
- [x] 3.3 Valider les spécifications par `openspec validate --all --strict`
- [x] 3.4 Lister les documents à mettre à jour avant archivage (`STATUS.md`, `ROADMAP.md`, notes de version, dossier) ; vérifier que chacun est fait ou nommé comme reste. Faits : `ROADMAP.md`, notes de version, dossiers, pages `docs/`. Reste : la ligne de `STATUS.md`, écrite à la livraison

## À vérifier après la fusion

Hors des cases : ces preuves n'empêchent pas l'archivage, le pilote les rapporte.

- `Verify (ubuntu-24.04)` et `Verify (windows-2022)` passent avec le golden `cli-health`.

## Workflow follow-up

- À l'archivage, déplacer sous « Traçabilité » les trois lignes de « Exigences à rattacher à l'archivage » du dossier `program-graph-et-architecture.md`, retirer cette section, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement, puis vérifier que la spec garde sa section `## Documentation liée`.
