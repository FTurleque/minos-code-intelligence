# Tasks

Prérequis : `eprouver-le-jar-distribue-dans-un-hote-java` et `garder-les-frontieres-des-e-s-et-de-jgit` sont intégrés à la
branche de campagne. Si l'un ne l'est pas, sa tâche SH reste ouverte dans tous les documents. Dans tous les cas, SH-12 et l'étape 7
restent ouvertes : le run de la CI qui contient les deux changements n'existe qu'après le push.

## 1. Façades publiques (SH-09)

- [x] 1.1 ARCH-0042, « Écarts constatés » seulement, point 13 : remplacer le constat par celui de D2 et refaire la date du relevé, tâches citées sans numéro de ligne. Ne pas toucher à `## Decision` : la scission reste une option non ratifiée. Vérifier avant que `minos-api` n'a toujours que `minos-app` pour consommateur (`git grep -n "minos-api" -- '*pom.xml'`), puis par `archgate check`
- [x] 1.2 `docs/developer/public-surfaces.md` : ajouter au premier diagramme `projectInspectionService`, `projectIndexingViaWsl`, `snapshotFreshnessService`, `semanticCorpusQueryService`, `semanticProjectionService`, la surface de l'explorateur et `SemanticExplorationApi`, après comparaison avec les accesseurs publics de `MinosApplication` au HEAD ; renvoyer à la classe. Reprendre aussi les accesseurs ajoutés par la campagne. Ne pas toucher au nombre d'outils MCP. Vérifier par `check-current-docs.py`

## 2. Qualification (SH-12)

- [x] 2.1 Écrire `docs/project/roadmap/storage-hexagonal-2026-10/VALIDATION.md` : une ligne par critère de SH-01 à SH-12, avec preuve, commit, environnement et limite, et les critères reformulés de D3. Relire chaque preuve au moment de l'écrire ; vérifier que chaque chemin, commit et run cité existe
- [x] 2.2 Y relever le run `PR Validation` 52175955093 (commit `7380c26c`, vert, deux systèmes), vérifier dans son journal que les tests PostgreSQL ont tourné sans être sautés, et écrire qu'il ne couvre pas les deux changements requis, prouvés en local sous Windows. Un journal illisible s'écrit « non établi ». Lire dans les journaux de `Release Promotion Gate` la version de départ ; si elle n'y est pas, écrire « non établie »
- [x] 2.3 Y écrire le retour arrière : version précédente, formats de stockage inchangés par les lots, et formats changés depuis par d'autres travaux

## 3. États du chantier (SH-01, SH-12)

- [x] 3.1 `TASKS.md` et README du chantier : SH-01 close sans livrable (D1), case vide de SH-07 (`TASKS.md:160`) marquée « écarté par décision, ARCH-0087 § 1 » sans la cocher (D3), états de SH-08 à SH-12 avec leur preuve, sections « Reprendre le chantier » et « Suivi GitHub » ; `START-WITH-CLAUDE.md` marqué historique en tête. Un critère non rempli garde sa case vide et sa raison ; SH-12 est « en partie, run de la CI à relever »
- [x] 3.2 `docs/project/governance/ROADMAP.md`, étape 7 : cases, statut et décompte, SH-12 non cochée et étape non terminée ; `docs/project/governance/STATUS.md` : remplacer « Reste au plan du chantier hexagonal : SH-12 » par un renvoi à `VALIDATION.md`. Vérifier par `check-current-docs.py` et `python scripts/docs/product-facts.py --check`
- [x] 3.3 Écrire dans `VALIDATION.md`, section « Clôture des issues », le texte de clôture de #334 et de #342 à #346 ; vérifier que chaque preuve qu'il cite existe dans le même document

## 4. Clôture

- [x] 4.1 Remplir la matrice de traçabilité du design ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 4.2 Rejouer `python .claude/scripts/run_gates.py --fast` et `openspec validate --all --strict` ; le pilote de la campagne lance la série complète sur le résultat intégré
- [x] 4.3 Rechercher les états périmés restants par `git grep -nE "SH-(01|08|09|10|11|12)" -- docs`, hors `history/` et `audits/archive/`, et corriger ou nommer chacun

## Workflow follow-up

- Archiver sur la branche de campagne, avant le push ; aucune spec de référence n'est modifiée.

## À vérifier après la fusion

- Relever le run `PR Validation` vert de la pull request, sur les deux systèmes, tests PostgreSQL non sautés ; l'ajouter à
  `VALIDATION.md`.
- Y ajouter un run du plugin IntelliJ. Il ne compte que si les jobs « IntelliJ 2026.1 / Java 21 » et « Windows process
  ownership / Java 21 » sont exécutés et verts : le gate du plugin est vert même quand ils sont sautés.
- Cocher ensuite SH-09, SH-10 et SH-12 et terminer l'étape 7, dans un changement de documentation ultérieur.
- Le propriétaire ferme les issues #334 et #342 à #346 avec le texte préparé ; l'agent n'en ferme aucune.
