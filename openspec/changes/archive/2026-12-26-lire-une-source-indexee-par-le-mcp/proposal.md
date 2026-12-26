## Why

Un agent connecté par MCP ne peut pas lire le corps d'une déclaration qu'un outil vient de lui désigner. Les réponses
portent des emplacements (`fileId`, lignes), mais l'extrait rendu par `minos_search_code` et `minos_symbol_context` est
borné à 50 lignes de contexte autour du nom (`minos-mcp/src/main/java/com/minos/mcp/McpToolSchemas.java:46`,
`:56`), et aucun outil ne rend une plage de lignes demandée. La commande `minos get-source` existe en CLI
(`docs/developer/generated/product-facts.md`, « Commandes CLI ») et pas dans le catalogue MCP.

L'opération de la CLI ne peut pas être exposée telle quelle : elle lit **tout fichier régulier sous la racine du projet**
(`minos-application/src/main/java/com/minos/context/LocalSourceReader.java:146-166`, `:231-257`), y compris un fichier
qui n'a jamais été indexé, par exemple un fichier d'environnement. Par le MCP, ce contenu partirait vers le modèle
connecté.

## What Changes

- Nouvel outil MCP en lecture seule `minos_source` : rend une plage de lignes d'un fichier, sous un budget de tokens,
  avec `truncated` et le nombre de lignes du fichier.
- L'outil ne lit qu'un fichier **connu du snapshot actif** (au moins un symbole indexé dans ce fichier). Tout autre
  fichier du projet est refusé sans que son existence soit révélée.
- La réponse déclare que le contenu vient du disque et non de l'état indexé.
- `minos get-source` (CLI) et l'API Java ne changent pas.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `surfaces-publiques` : trois exigences ajoutées (extrait borné, périmètre limité au snapshot actif, provenance
  déclarée).

## Hors périmètre

- L'activité Git par le MCP : son rendu JSON vit dans `minos-cli` (`GitActivityCommand.java:120-160`) et il faudrait
  décider de ce que le modèle voit de l'identité des auteurs ; à proposer à part.
- Lire un fichier non indexé (documentation, configuration) : relève du corpus documentaire de l'étude d'octobre
  (tâche U2-03), avec ses propres exclusions.
- Rendre le corps d'un symbole par son identifiant : le snapshot ne connaît que l'emplacement du nom d'une déclaration
  (`minos-provider-scip/src/main/java/com/minos/adapter/scip/ingestion/ScipRangeMapper.java:16-51`) ; voir « Questions
  ouvertes ».
- Restreindre `minos get-source` de la CLI : la CLI est locale et son appelant a déjà accès au disque.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Aucun outil MCP ne rend une plage de lignes demandée | [Existant vérifié] | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpBackend.java:6-32` |
| `getSource` lit tout fichier régulier sous la racine | [Existant vérifié] | `minos-application/src/main/java/com/minos/application/ProjectQueryService.java:92-95`, `LocalSourceReader.java:146-166`, `:231-257` |
| La lecture est confinée à la racine et bornée à 16 Mio | [Existant vérifié] | `LocalSourceReader.java:29`, `:245-252` |
| Le snapshot sait dire si un fichier porte des symboles | [Existant vérifié] | `minos-engine/src/main/java/com/minos/store/CodeKnowledgeReader.java:35` (`findFileSymbols`) |
| Bornes de `maxTokens` déjà publiées : 256 à 32768 | [Existant vérifié] | `McpToolSchemas.java:47`, `:57` |
| Nom `minos_source`, périmètre « fichier porteur d'un symbole » | [Décision] | design, D1 et D2, confirmés par le propriétaire le 25 décembre 2026 (`docs/project/sprints/campaigns/AUDIT-S23-S29.json`) |

## Impact

- **Modules du reactor** : `minos-mcp`, `minos-application` (lecture d'une plage avec contrôle d'appartenance),
  `minos-app` (goldens).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : MCP, additif (ARCH-0016). Le catalogue gagne un outil.
- **ADR** : aucun nouveau. ARCH-0017 respecté (lecture seule). La restriction au snapshot est une règle de divulgation
  nouvelle : à consigner dans le dossier de capacité, pas dans un ADR.
- **Gates à rejouer** : `scripts/docs/product-facts.py`, `scripts/docs/check-current-docs.py`,
  `scripts/quality/check-private-io.py` (aucune lecture brute nouvelle), `scripts/architecture/check-module-boundaries.py`,
  scopes JaCoCo de `minos-mcp` et `minos-application`.
- **Plateformes** : Windows et Linux — la lecture passe par `ConfinedFileOpener` sur les deux ; le repli Windows de
  lecture confinée reste celui du risque R-20 (`docs/architecture/risks/register.md`).
- **Documentation durable et diagrammes** : `docs/user/mcp.md`, `docs/developer/public-surfaces.md`,
  `docs/developer/generated/product-facts.md` (généré), dossier `docs/architecture/diagrams/capacites/surfaces-publiques.md`,
  `docs/user/release-notes/unreleased.md`.

## Questions ouvertes

- Non bloquante : l'étendue du corps d'une déclaration. Mesure du 25 décembre 2026 sur les quatre index SCIP des
  fixtures TypeScript (scip-typescript 0.4.0) : 57 des 96 occurrences de définition portent le champ `enclosing_range`,
  que l'ingestion ne lit pas. Le persister demanderait un format de snapshot 4 : décision du propriétaire, hors de ce
  changement.
