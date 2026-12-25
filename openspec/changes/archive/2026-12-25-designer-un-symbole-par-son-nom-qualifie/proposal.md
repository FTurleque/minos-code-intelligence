## Why

Dix outils MCP exigent `symbolId` (`minos-mcp/src/main/java/com/minos/mcp/McpToolSchemas.java:23-28`, `:60-66`,
`:123-128`). Un agent qui connaît déjà le nom qualifié d'une classe ou d'une méthode doit donc appeler
`minos_find_symbols`, lire un identifiant long, puis rappeler l'outil voulu : deux appels pour chaque question de
relation, d'impact ou d'observation (`MinosMcpTools.java:429-431`).

Le snapshot sait pourtant retrouver un symbole par son nom qualifié exact
(`minos-engine/src/main/java/com/minos/store/InMemoryCodeKnowledgeStore.java:205-206`, `:352-354`), et
`minos_find_symbols` publie déjà cet argument.

## What Changes

- Les dix outils qui exigent `symbolId` acceptent à sa place `qualifiedName` ; exactement un des deux est requis.
- Un nom qualifié qui désigne un seul symbole non externe est résolu, et la réponse est celle de l'appel par identifiant.
- Un nom absent du snapshot, ou porté par plusieurs symboles, est refusé avant toute exécution, avec le nombre de candidats et le renvoi à `minos_find_symbols`.
- `symbolId` n'est plus dans `required` du schéma publié ; un appel qui le fournit se comporte comme avant.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `surfaces-publiques` : deux exigences ajoutées (nom qualifié accepté ; nom absent ou ambigu refusé).

## Hors périmètre

- Une recherche approchée ou par nom simple : `minos_symbol_context` et `minos_find_symbols` la font.
- Les commandes de la CLI (`find-usages <symbol-id>`), où l'identifiant se passe par un tube.
- Choisir un symbole parmi des surcharges : l'appelant passe par `minos_find_symbols`.
- `minos_security_paths`, dont l'argument est `sourceNodeId`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Dix outils exigent `symbolId` | [Existant vérifié] | `McpToolSchemas.java:23-28`, `:60-66`, `:123-128` ; `MinosMcpTools.java:122-135`, `:145`, `:149`, `:165` |
| La requête de relation ne porte que projet, identifiant et limite | [Existant vérifié] | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpBackend.java:44` |
| Le store filtre par nom qualifié exact | [Existant vérifié] | `InMemoryCodeKnowledgeStore.java:205-206`, `:352-354` |
| Une valeur d'argument n'est jamais recopiée dans une erreur MCP | [Existant vérifié] | `docs/user/mcp.md`, « Arguments inconnus » |
| Le changement `decrire-les-outils-mcp-sans-jalon` lit la propriété `symbolId` du schéma, pas `required` | [Existant vérifié] | sa spec, ajustée le 25 décembre 2026 pour ce changement |

## Impact

- **Modules du reactor** : `minos-mcp` ; `minos-application` (résolution d'un nom qualifié unique) ; `minos-app` (goldens).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : MCP. Additif pour les appels (ARCH-0016) ; le schéma publié change (`required` ne liste plus `symbolId`) — un client qui valide ses appels contre le schéma accepte toujours les anciens.
- **ADR** : aucun.
- **Gates à rejouer** : `scripts/docs/check-current-docs.py`, scope JaCoCo de `minos-mcp` ; goldens `mcp.golden` et `mcp-all-tools.golden`.
- **Plateformes** : Windows et Linux — identique.
- **Documentation durable et diagrammes** : `docs/user/mcp.md`, dossier `surfaces-publiques.md`, notes de version.

## Questions ouvertes

Aucune question bloquante.
