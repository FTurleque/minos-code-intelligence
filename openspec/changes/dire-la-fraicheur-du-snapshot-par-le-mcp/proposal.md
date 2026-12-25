## Why

Un agent ne peut pas savoir si les réponses de MINOS décrivent encore le code qu'il a sous les yeux. `minos_index_status`
dit qu'un snapshot est actif, pas si les sources ont changé depuis. La comparaison existe : `minos index --dry-run` prend
l'empreinte de l'arbre et la compare à celle de la dernière indexation
(`minos-application/src/main/java/com/minos/application/indexing/ProjectIndexingUseCase.java:444-452`). Mais ce plan
négocie aussi les providers et leurs runtimes (`:462-470`), ce que le MCP s'interdit (exigence « L'état d'exécution des
runtimes n'est jamais présenté comme inspecté par le statut MCP »), et il n'est offert que par la CLI.

Conséquence pratique : après une modification, un agent continue d'interroger un état périmé sans aucun signal, sauf
pour les trois outils Java qui déclarent déjà lire le disque (`docs/user/mcp.md`, limitation
`PROGRAM_GRAPH_REFLECTS_DISK_AS_OF_AT_MOST_5_SECONDS_AGO_NOT_INDEXED_STATE`).

## What Changes

- Nouvel outil MCP en lecture seule `minos_snapshot_freshness` : état `FRESH`, `STALE` ou `UNKNOWN`, nombres de fichiers ajoutés, modifiés et supprimés depuis l'indexation, et un échantillon borné de leurs chemins relatifs.
- L'outil compare l'empreinte courante de l'arbre à celle de l'indexation ; il n'écrit rien, ne négocie aucun provider et n'inspecte aucun runtime.
- Le résultat est réutilisé pendant un délai court pour ne pas relire l'arbre à chaque appel ; la réponse le déclare.
- `minos_index_status` ne change pas : il reste une lecture sans parcours de dépôt.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `surfaces-publiques` : trois exigences ajoutées (état de fraîcheur, absence d'effet et de négociation, réutilisation déclarée).

## Hors périmètre

- Réindexer depuis le MCP, ou surveiller les fichiers en continu : ARCH-0017 (lecture seule) ; la surveillance relève de l'ancien lot U5 de l'étude d'octobre 2026.
- Ajouter la fraîcheur à chaque réponse des autres outils : coût d'une empreinte par appel ; à proposer après mesure.
- La fraîcheur de l'index sémantique, déjà rendue par `minos_semantic_index_status`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le plan à blanc compare l'empreinte courante à la référence | [Existant vérifié] | `ProjectIndexingUseCase.java:444-452` |
| Le même plan négocie les providers | [Existant vérifié] | même fichier, `:462-470` |
| L'empreinte hache le contenu de chaque fichier | [Existant vérifié] | `minos-engine/src/main/java/com/minos/incremental/ProjectFingerprintService.java:60-61`, `:304-319` |
| Le jeu de changements nomme fichiers ajoutés et modifiés | [Existant vérifié] | `minos-engine/src/main/java/com/minos/incremental/ProjectChangeSet.java:14-22` |
| Un mémo borné par un délai existe pour une empreinte de sources | [Existant vérifié] | `minos-application/src/main/java/com/minos/program/analysis/SourceStateKeyMemo.java:14-24` |
| Une référence d'empreinte illisible est déjà déclarée, jamais tue | [Existant vérifié] | `ProjectIndexingUseCase.java:453-461` |
| Délai de réutilisation de 5 secondes | [Proposition] | design, D3 ; même délai que le graphe de programme Java |
| Temps de l'empreinte sur un grand dépôt | [Question] | non mesuré ; tâche 1.1 |

## Impact

- **Modules du reactor** : `minos-application` (service de fraîcheur), `minos-mcp`, `minos-bootstrap` (composition), `minos-app` (goldens).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : MCP, additif (ARCH-0016) — un outil de plus. CLI, API Java, plugin, NEXUS : inchangés.
- **ADR** : aucun nouveau ; ARCH-0017 et ARCH-0042 (composition dans `minos-bootstrap`) respectés.
- **Gates à rejouer** : `scripts/docs/product-facts.py`, `scripts/docs/check-current-docs.py`, `scripts/architecture/check-module-boundaries.py`, `scripts/quality/check-private-io.py`, scopes JaCoCo de `minos-mcp` et `minos-application`.
- **Plateformes** : Windows et Linux — même calcul ; en runtime Docker, l'arbre lu est le projet monté en lecture seule.
- **Documentation durable et diagrammes** : `docs/user/mcp.md`, `docs/user/autonomous-indexing.md`, `docs/developer/public-surfaces.md`, `product-facts.md` (généré), dossier `surfaces-publiques.md`, notes de version.

## Questions ouvertes

- Non bloquante : temps de l'empreinte sur le corpus du banc de scalabilité ; si elle dépasse ce qu'un client MCP attend, proposer une borne de temps dans un changement suivant.
