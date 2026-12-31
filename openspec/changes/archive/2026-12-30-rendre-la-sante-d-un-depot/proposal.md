# Proposition

## Why

La feuille de route propose un « Rapport de santé d'un dépôt » : cycles, zones souvent modifiées et règles non tenues en une page (`docs/project/governance/ROADMAP.md`, « Idées de fonctionnalités »), avec pour condition l'accord du propriétaire. [Décision] Sa demande du 28 décembre 2026 de spécifier ce qui reste de la feuille de route vaut accord pour spécifier ; le développement reste à lancer par lui.

[Existant vérifié] Tous les faits sont déjà calculés, par `minos architecture-check`, `minos hotspots` et le service de fraîcheur. Il faut aujourd'hui trois lectures, un fichier de règles pour voir un simple cycle, et rapprocher soi-même des sorties qui peuvent venir de snapshots différents.

## What Changes

Type : fonctionnel, additif. Parties touchées : Intelligence de code, Git et indexation distante, Surfaces et contrats.

- Une commande `minos health <projet> [--rules <fichier>] [--freshness] [--days <n>] [--format text|json]` rend une page : cycles entre modules, règles non tenues, modules les plus modifiés, et fraîcheur du snapshot si elle est demandée.
- Les cycles sont cherchés sans fichier de règles.
- Le rapport ne donne ni note, ni couleur, ni verdict global.
- Une section qui ne peut pas être calculée (aucun module, projet hors Git) est déclarée indisponible avec sa raison ; les autres sont rendues.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `program-graph-et-architecture` : rapport de santé d'un projet (exigences ajoutées).

## Hors périmètre

- Une note de qualité, un seuil, un classement ou une tendance dans le temps.
- Remplacer `minos architecture-check` : il reste l'outil qui fait échouer une CI.
- Remplacer `minos doctor` : il diagnostique l'installation, pas le dépôt analysé.
- Un outil MCP, une méthode de l'API Java publique, le plugin et NEXUS : la CLI d'abord, le catalogue MCP étant déjà à 36 outils (AUD-ARC-21).
- Couverture de tests, dette, vulnérabilités, complexité : MINOS ne les mesure pas.

## Statut des informations

| Affirmation | Statut | Source |
|---|---|---|
| Aucun score ne combine activité et centralité | Exigence | analyse-git › Les signaux d'activité et de centralité restent séparés |
| Sans violation, rien ne prouve la conformité | Exigence | program-graph-et-architecture › Une vérification sans violation ne prouve pas la conformité |
| Une seule lecture d'architecture suffit aux cycles, aux règles et à l'activité | Existant vérifié | design, « État vérifié au HEAD » |
| Code 0 même avec des cycles ou des violations | Proposition | design, D3 |
| Dix modules au plus dans la page | Proposition | design, D5 |

## Impact

- **Modules** : `minos-domain` (type d'erreur), `minos-integration-git`, `minos-application`, `minos-cli`, `minos-app` (golden).
- **Surfaces** : CLI, additive (ARCH-0016) ; sorties de `hotspots`, `architecture-check` et `git-activity` inchangées à l'octet, sauf deux cas. Un dépôt présent mais inutilisable n'est plus annoncé hors de Git : il est refusé, et l'API Java rend `IO_FAILURE`. Hors de tout dépôt Git, quand le nom du dossier est jugé sensible, le message est remplacé par le nom de la classe d'erreur, qui devient `NotAGitRepositoryException`.
- **ADR** : aucun nouveau ; ARCH-0016 et ARCH-0072 (factuel, dérivé, indisponible) sont suivis.
- **Coût d'inversion** : une commande publique ; aucun format persisté.
- **Gates** : `check-module-boundaries.py`, `check-current-docs.py`, `product-facts.py --check`, `check-remote-distributed-consistency.py`, `check-capability-dossiers.py`, puis `run_gates.py` complet.
- **Plateformes** : Windows et Linux ; seule la durée de `--freshness` diffère.
- **Documentation durable** : dossier `program-graph-et-architecture.md`, `docs/user/cli.md`, `docs/user/architecture-graph.md`, notes de version, ligne de la feuille de route.

### Dépendances et ordre

Après `refuser-un-depot-git-au-format-sha-256`, dont le refus devient une raison du rapport, et après `aligner-la-reference-publique-sur-le-catalogue`, qui réécrit l'aide des commandes. `comparer-deux-snapshots-d-un-projet` et `actualiser-l-index-quand-les-fichiers-changent` touchent aussi `MinosCli`, `MinosCliRunner`, `docs/user/cli.md` et `product-facts.md` : intégrer l'un après l'autre à la branche de campagne.

## Questions ouvertes

Aucune.
