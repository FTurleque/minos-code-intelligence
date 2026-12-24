# MINOS Code Intelligence — consignes pour les agents IA

Moteur de code intelligence **local-first**, multi-langages, indépendant des fournisseurs d'IA et **capability-honest** : une capacité absente ou non qualifiée n'est jamais présentée comme acquise. Logiciel propriétaire source-available (`LICENSE`, `CONTRIBUTING.md`).

Source commune à tout agent (Claude Code, Codex…) ; `CLAUDE.md` l'importe. Avant de modifier un fichier, lire la règle de son type dans `.claude/rules/` : `java-production`, `tests-java`, `gates-python`, `scripts-windows`, `workflows-ci`, `plugin-intellij`, `documentation`, `adr`, `openspec`. `securite` vaut pour tout changement. Une règle précise l'emporte sur ce résumé.

## Langue

- **Français** : documentation, ADR, OpenSpec, commits, PR.
- **Anglais** : commentaires et Javadoc de tous les modules `minos-*`, plugin compris, sans numéro de jalon ; un fichier ne mêle pas deux langues (`CONTRIBUTING.md`, gate `check-comment-language.py`).
- Identifiants et messages du code : convention du module touché.

## Toolchain (`docs/developer/TOOLCHAIN_POLICY.md`)

| Partie | Baseline |
|---|---|
| Noyau, CLI, MCP, stockage, providers | Java **21**, Maven **3.9+** par le **wrapper** `mvnw` / `mvnw.cmd`, jamais un Maven local |
| Plugin `minos-intellij` | Java **21**, Gradle **9.9.4** (`minos-intellij/gradlew`), IntelliJ Platform 2026.1, **hors du reactor Maven** |
| Qualification CI | Ubuntu 24.04 **et** Windows Server 2022 : tout changement tient sur les deux |

Changer une baseline ou élargir une plage de versions est une décision du propriétaire, jamais un effet de bord.

## Commandes de référence

```bash
./mvnw -B -ntp -pl <module> -am test          # un module et ses amonts (-am est nécessaire)
./mvnw -B -ntp verify                         # tout le reactor (long)
python .claude/scripts/run_gates.py --fast    # gates du job `invariants`, sans leurs auto-tests : en cours de travail
python .claude/scripts/run_gates.py           # gates et auto-tests : obligatoire avant tout push
openspec validate --all --strict              # si openspec/ est touché
archgate check                                # règles des ADR touchés ; hors CI, à lancer soi-même
```

- `--fast` ne suffit pas avant un push, **même pour de la documentation** : des auto-tests lisent les vrais documents, et la CI les exécute.
- Jamais deux builds Maven simultanés sous Windows : ils se disputent les droits AppContainer du JDK partagé.
- `clean` à la racine supprime le `target/` racine, dont le JAR ombré lu par `minos.cmd` et des scripts : prévenir avant.
- Pièges du poste Windows (`PATH`, `PSModulePath`, arguments `-D`, JaCoCo) : skill `minos-verify-local`.

## Architecture (ne pas contourner)

- Direction `domain → engine → runtime/storage → adapters → application → surfaces`, reactor de 14 modules (ARCH-0068). Un package appartient à un seul module ; ne jamais créer un module pour reproduire un package ; aucun cycle de packages, plugin compris. Contrôle : `python scripts/architecture/check-module-boundaries.py`.
- `minos-bootstrap` est la racine de composition, par `ServiceLoader` (ARCH-0042) ; `minos-app` est l'assemblage distribué. Ni `application` ni une surface ne dépend d'un adaptateur.
- MCP en STDIO **lecture seule** : stdout réservé au protocole, journaux sur stderr (ARCH-0017). CLI, API Java et MCP **versionnés et additifs** (ARCH-0016).
- **Fail-closed** : le code non fiable s'exécute sous le bac à sable de l'OS ou est refusé, jamais en mode dégradé (SEC-0070).
- Le plugin IntelliJ est un client externe du protocole CLI : aucune dépendance `com.minos:*` (ARCH-0027).
- Un ADR se cite par son identifiant (`ARCH-0068`) ; registre et critères pour en écrire un : `docs/architecture/adr/README.md`. Une proposition contraire à un ADR accepté est refusée, sauf si elle propose l'ADR qui le remplace.

## Gouvernance Git et CI

- **Aucun commit, push, PR, fusion, tag ni publication sans demande de l'utilisateur.**
- Branche thématique (`docs/`, `ci/`, `fix/`, `feat/`, `refactor/`, `build/`, `sec/`, `chore/`) → PR vers `main`, seule branche d'intégration. Jamais de push direct sur `main`, jamais de push forcé. Tags `vX.Y.Z` immuables.
- Commits : Conventional Commits en français (`type(portée): sujet`), un sujet par commit, chemins ajoutés un par un (jamais `git add -A`).
- Checks exigés : `.github/required-checks.json` fait foi.
- Branche **à jour** exigée. Si `main` a avancé, `Verify (ubuntu-24.04)` échoue en quelques secondes, **sans lancer de test** (« main is not an ancestor of the candidate HEAD ») : relancer le job n'y change rien. Mettre la branche à jour (`gh pr update-branch <n>`, ou fusionner `origin/main`), ce qui relance toute la CI.
- SonarCloud juge la couverture du **nouveau code module par module** (80 %) : une classe déplacée compte comme neuve, ses tests vivent dans son module.

## Gates littéraux

Les scripts `scripts/**/check-*.py` affirment des **chaînes exactes** lues dans le code, les scripts et les documents. Avant de renommer, déplacer ou reformuler : chercher l'ancien texte dans `scripts/`, puis rejouer les gates trouvés (skill `minos-literal-gates`).

## OpenSpec

- Sources : `openspec/config.yaml` (contrat), schéma `detailed-uml`, règle `.claude/rules/openspec.md`, guide `docs/developer/openspec-detailed-uml.md`.
- Ordre : `proposal` → `specs` → `design` → `tasks`. Une tâche va du rouge à la correction, puis à la preuve, tests compris.
- **Vues UML** : les diagrammes Mermaid s'écrivent dans `design.md`, jamais dans une spec, et chacun répond à une question. Ils rejoignent ensuite le dossier durable `docs/architecture/diagrams/capacites/<capacité>.md`, contrôlé par `python scripts/docs/check-capability-dossiers.py`.
- Les exigences de `openspec/specs/` ne changent que par l'archivage d'un changement ; les archives ne se réécrivent pas.

## Sécurité (détail : `.claude/rules/securite.md`)

- Aucun secret versionné. Aucun chemin absolu ni secret dans une sortie publique ou un journal.
- Un dépôt analysé est une donnée hostile.
- Un processus externe reçoit un environnement issu d'une liste d'autorisation, jamais hérité.
- Fichiers privés : primitives d'E/S seulement (`check-private-io.py`). `Locale.ROOT` pour toute comparaison de casse.

## Documentation

- État livré : `docs/project/governance/STATUS.md` ; progression : `docs/project/governance/ROADMAP.md`. Un fait chiffré s'écrit une fois, puis se référence.
- Audit en cours : dossier daté le plus récent de `docs/project/audits/` (`SUIVI.md`).
- Figés : `docs/project/history/`, `docs/project/audits/archive/`, `openspec/changes/archive/`.
- Où ranger un nouveau fichier : `.claude/rules/documentation.md`.
