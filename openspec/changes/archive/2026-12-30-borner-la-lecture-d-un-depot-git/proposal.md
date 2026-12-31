## Why

Un dépôt Git analysé est une donnée non fiable. La spécification `analyse-git` dit déjà que son propriétaire est contrôlé, que ses filtres ne s'exécutent pas et que la lecture de ses commits a un coût borné. Elle ne dit pas encore dans quelles limites MINOS lit le reste du dépôt, quels chemins désignés par le dépôt sont acceptés, ni ce que vaut `clean` quand l'état du dossier de travail n'est pas établi.

## What Changes

Type : sécurité (disponibilité et isolation). Partie touchée : « Git et indexation distante ».

- La configuration, les listes, les arbres et la recherche des renommages d'un dépôt analysé sont lus dans des limites fixées par MINOS.
- Un chemin désigné par le dépôt doit mener à un endroit local, ou situé sous la même racine que le projet.
- Les fichiers internes du dépôt sont ordinaires, et le format de références `reftable` est refusé.
- Quand l'état du dossier de travail n'est pas établi, `clean` vaut `false` et la limitation nouvelle `WORK_TREE_STATUS_NOT_ESTABLISHED` le déclare.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `analyse-git` : quatre exigences ajoutées (limites de lecture, chemins désignés par le dépôt, fichiers internes, état non établi) ; l'exigence « Aucun filtre déclaré par le dépôt analysé ne s'exécute » précise la valeur de `clean`.

## Hors périmètre

- Le texte du refus de propriétaire, que l'exigence actuelle fixe.
- Une durée maximale d'analyse : les limites comptent un travail, pas un temps.
- Une option pour régler ces limites.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Un dépôt analysé n'est pas de confiance | [Exigence] | `docs/architecture/adr/SEC-0083-filtres-git-a-la-materialisation-d-un-depot-distant.md` |
| Toute ouverture passe par un seul endroit | [Existant vérifié] | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java:167` |
| Valeurs des limites | [Décision] de conception, modifiables | design, D1 |

## Impact

- **Modules du reactor** : `minos-integration-git`.
- **Surfaces publiques** : `git-activity`, `hotspots`, `health`, API Java multi-dépôts et `minos_git_activity` peuvent rendre une limitation de plus ; l'indexation distante refuse une extraction dont l'état n'est pas établi. IntelliJ et NEXUS : aucun.
- **ADR** : aucun nouveau. SEC-0083 est respecté : configuration, propriétaire, format, puis contenu.
- **Gates à rejouer** : `scripts/quality/check-remote-distributed-consistency.py`, `scripts/architecture/check-private-io.py`, `scripts/architecture/check-module-boundaries.py`. Aucun scope JaCoCo propre à ces classes.
- **Plateformes** : Windows et Linux. La règle est la même ; un endroit local s'y reconnaît autrement (design, D2).
- **Documentation durable** : dossier `analyse-git.md`, `docs/developer/multi-repo-git.md`, `docs/user/cli.md`, `docs/user/mcp.md`, `docs/user/release-notes/unreleased.md`.
- **Effet coûteux à inverser** : une valeur de plus dans `limitations`, ajout compatible.

## Questions ouvertes

Aucune.
