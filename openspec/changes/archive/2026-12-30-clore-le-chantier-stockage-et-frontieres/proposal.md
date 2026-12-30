# Proposal

## Why

L'étape 7 de la feuille de route, « Stockage et frontières du code », affiche six tâches ouvertes sur douze. Relues au
commit `010973bbd`, elles sont pour l'essentiel faites, mais leurs états ne le disent pas :

- **SH-01** (carte de départ) : l'issue #335 est fermée depuis le 2026-11-03, sans livrable séparé, par décision écrite.
  `TASKS.md` et la feuille de route la disent encore à faire.
- **SH-09** (façades publiques) : le code satisfait ses critères. Manquent l'évaluation écrite de la scission de `minos-api`
  et des cas d'usage dans le diagramme de `docs/developer/public-surfaces.md`.
- **SH-12** (qualification) : les preuves existent, dispersées ; `VALIDATION.md` n'a jamais été écrit.

SH-08, SH-10 et SH-11 se terminent par les deux changements dont celui-ci dépend.

## What Changes

Changement documentaire, partie « Qualité et gouvernance ».

- `docs/project/roadmap/storage-hexagonal-2026-10/VALIDATION.md` relie chaque critère du chantier à sa preuve, avec le
  commit, l'environnement, les limites et le retour arrière.
- ARCH-0042 constate, dans « Écarts constatés », que la scission de `minos-api` est évaluée et qu'aucun besoin n'est relevé. Sa
  décision ne change pas : l'option reste ouverte.
- `docs/developer/public-surfaces.md` montre les cas d'usage et la surface manquants.
- `TASKS.md`, le README du chantier, `ROADMAP.md` et `STATUS.md` donnent le même état. SH-12 et l'étape 7 restent ouvertes jusqu'au
  relevé du run de la CI de la pull request.
- `START-WITH-CLAUDE.md` est marqué historique : il n'y a plus rien à reprendre.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

Aucune : aucun comportement ne change (`skip_specs: true`).

## Hors périmètre

- Tout code, test, gate ou workflow.
- Le nombre d'outils MCP écrit dans `docs/developer/architecture.md` et `docs/developer/public-surfaces.md` : changement
  `aligner-la-reference-publique-sur-le-catalogue`.
- La scission de `minos-api`, et toute décision sur elle (design, D2).
- La fermeture des issues par l'agent : tâche du propriétaire.
- Les archives d'audit et l'historique, figés.

## Dépendances

1. `eprouver-le-jar-distribue-dans-un-hote-java` (SH-10) : requis, ses preuves entrent dans `VALIDATION.md`.
2. `garder-les-frontieres-des-e-s-et-de-jgit` (SH-08, SH-11) : requis, pour la même raison.
3. `aligner-la-reference-publique-sur-le-catalogue` : non requis, mais il touche `public-surfaces.md`. Il passe avant.
4. Tout changement qui ajoute un accesseur public à `MinosApplication` : il passe avant, le diagramme se compare au code.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| SH-01 est close sans livrable séparé | [Décision] | issue #335 ; `openspec/changes/archive/2026-10-27-fusionner-les-adaptateurs-de-stockage/design.md:126-130` |
| MINOS ne publie pas ses modules dans un dépôt Maven | [Existant vérifié] | `docs/user/java-api.md:396` |
| `minos-api` n'a que `minos-app` pour consommateur | [Existant vérifié] | `git grep -n "minos-api" -- '*pom.xml'` |
| Constater sans changer la décision d'ARCH-0042 | [Décision] | design, D2 |
| `VALIDATION.md` n'existe pas | [Existant vérifié] | `docs/project/roadmap/storage-hexagonal-2026-10/` |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : `docs/architecture/adr/ARCH-0042-racine-de-composition.md`, « Écarts constatés », point 13 seulement ; décision inchangée
- **Gates à rejouer** : `check-current-docs.py`, `product-facts.py --check`, `check-capability-dossiers.py`,
  `check-module-boundaries.py`, puis `run_gates.py`
- **Plateformes** : Windows et Linux, preuves relevées sur les deux
- **Documentation durable et diagrammes** : les fichiers listés ci-dessus

## Questions ouvertes

Aucune.
