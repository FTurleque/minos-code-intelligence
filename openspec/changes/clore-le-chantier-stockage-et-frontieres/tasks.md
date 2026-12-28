# Tasks

Prérequis : `eprouver-le-jar-distribue-dans-un-hote-java` et `garder-les-frontieres-des-e-s-et-de-jgit` sont fusionnés. Si
l'un ne l'est pas, sa tâche SH reste ouverte dans tous les documents et l'étape 7 n'est pas déclarée terminée.

## 1. Façades publiques (SH-09)

- [ ] 1.1 ARCH-0042 : écrire au point 13 la décision D2 et sa condition de réexamen, et clore l'écart du point 13 dans « Écarts constatés ». Vérifier avant que `minos-api` n'a toujours que `minos-app` pour consommateur (`git grep -n "minos-api" -- '*pom.xml'`), puis par `archgate check`
- [ ] 1.2 `docs/developer/public-surfaces.md` : ajouter au premier diagramme `projectInspectionService`, `projectIndexingViaWsl`, `snapshotFreshnessService`, `semanticCorpusQueryService`, `semanticProjectionService`, la surface de l'explorateur et `SemanticExplorationApi`, après comparaison avec les accesseurs publics de `MinosApplication` au HEAD ; renvoyer à la classe. Ne pas toucher au nombre d'outils MCP. Vérifier par `check-current-docs.py`

## 2. Qualification (SH-12)

- [ ] 2.1 Écrire `docs/project/roadmap/storage-hexagonal-2026-10/VALIDATION.md` : une ligne par critère de SH-01 à SH-12, avec preuve, commit, environnement et limite, et les critères reformulés de D3. Relire chaque preuve au moment de l'écrire ; vérifier que chaque chemin, commit et run cité existe
- [ ] 2.2 Y relever un run `PR Validation` vert du commit qui contient les deux changements requis, sur les deux systèmes, et vérifier dans son journal que les tests PostgreSQL ont tourné sans être sautés. Lire dans les journaux de `Release Promotion Gate` la version de départ ; si elle n'y est pas, écrire « non établie »
- [ ] 2.3 Y écrire le retour arrière : version précédente, formats de stockage inchangés par les lots, et formats changés depuis par d'autres travaux

## 3. États du chantier (SH-01, SH-12)

- [ ] 3.1 `TASKS.md` et README du chantier : SH-01 close sans livrable (D1), case vide de SH-07 (`TASKS.md:160`) marquée « écarté par décision, ARCH-0087 § 1 » sans la cocher (D3), états de SH-08 à SH-12 avec leur preuve, sections « Reprendre le chantier » et « Suivi GitHub » ; `START-WITH-CLAUDE.md` marqué historique en tête. Un critère non rempli garde sa case vide et sa raison
- [ ] 3.2 `docs/project/governance/ROADMAP.md`, étape 7 : cases, statut et décompte ; `docs/project/governance/STATUS.md` : remplacer « Reste au plan du chantier hexagonal : SH-12 » par un renvoi à `VALIDATION.md`. Vérifier par `check-current-docs.py` et `python scripts/docs/product-facts.py --check`
- [ ] 3.3 Préparer dans la PR le texte de clôture de #334 et de #342 à #346, avec le lien vers `VALIDATION.md`
- [ ] 3.4 **(manuelle)** Le propriétaire relit D2 et ferme les issues #334 et #342 à #346

## 4. Clôture

- [ ] 4.1 Remplir la matrice de traçabilité du design ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 Rejouer `python .claude/scripts/run_gates.py` et `openspec validate --all --strict`
- [ ] 4.3 Rechercher les états périmés restants par `git grep -nE "SH-(01|08|09|10|11|12)" -- docs`, hors `history/` et `audits/archive/`, et corriger ou nommer chacun

## Workflow follow-up

- Archiver le changement après la fusion ; aucune spec de référence n'est modifiée.
