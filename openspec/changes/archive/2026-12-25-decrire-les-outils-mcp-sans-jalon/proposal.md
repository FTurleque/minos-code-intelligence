## Why

Les descriptions du catalogue MCP sont le seul texte dont dispose un agent pour choisir un outil. Six d'entre elles
citent un jalon interne — « M6 architecture context », « M19 program graph », « M8 impact », « M20 semantic index »
(`minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java:135`, `:138`, `:144`, `:146`, `:150`, `:156`) — que rien
n'explique à un client. Les dix outils qui exigent `symbolId` ne disent pas d'où vient cet identifiant. Les instructions
rendues à l'initialisation tiennent en une phrase générale (`MinosMcpServer.java:58`) et n'indiquent pas par quel outil
commencer.

La règle du dépôt écarte déjà les numéros de jalon des identifiants et des commentaires
(`.claude/rules/java-production.md:33-34`) ; elle ne couvre pas les chaînes publiées.

## What Changes

- Aucune description d'outil MCP ne cite de numéro de jalon ; chacune dit ce que l'outil rend en termes du produit.
- La description d'un outil qui exige `symbolId` nomme l'outil qui le fournit (`minos_find_symbols`).
- Les instructions du serveur nomment l'outil d'entrée (`minos_projects`), la lecture seule et le sens d'une liste vide
  accompagnée d'une limitation.
- Une description qui promet plus que la réponse est corrigée ; le tableau avant/après est dans le design.
- Aucun nom d'outil, schéma ni réponse ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `surfaces-publiques` : trois exigences ajoutées (description sans jalon, provenance de `symbolId`, instructions du
  serveur).

## Hors périmètre

- Les profils d'outils au démarrage (tâche U6-01 de `docs/project/research/minos-evolution-2026-10/ROADMAP.md`).
- Accepter un nom qualifié à la place de `symbolId` dans les outils de relation : changement de schéma, à proposer à part.
- Les jalons cités dans des commentaires ou des valeurs de données (`providerVersion":"M3"` des relations dérivées) :
  ce sont des données persistées, pas des descriptions.
- La traduction des descriptions : elles restent en anglais, langue du protocole.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Six descriptions citent un jalon | [Existant vérifié] | `MinosMcpTools.java:135`, `:138`, `:144`, `:146`, `:150`, `:156` au commit `26840f07f` (recherche de `\bM[0-9]+\b` dans les chaînes) |
| Dix outils exigent `symbolId` | [Existant vérifié] | `minos-mcp/src/main/java/com/minos/mcp/McpToolSchemas.java:23-28`, `:60-66`, `:123-128` et leurs emplois dans `MinosMcpTools.java:119-131`, `:142`, `:146`, `:162` |
| Les instructions du serveur ne nomment aucun outil | [Existant vérifié] | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpServer.java:58` |
| Aucun gate ni golden ne fige le texte d'une description | [Existant vérifié] | recherche des six libellés dans `scripts/`, `minos-*/src/test` et les goldens : aucune occurrence hors `MinosMcpTools.java` |
| `minos_projects` existe | [Existant vérifié] | `MinosMcpTools.java:109`, changement `lister-les-projets-par-le-mcp` |

## Impact

- **Modules du reactor** : `minos-mcp` ; `minos-app` (test d'intégration du serveur).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : MCP, textes seulement ; additif au sens d'ARCH-0016
  (aucun nom, schéma ni format de réponse modifié).
- **ADR** : aucun.
- **Gates à rejouer** : `scripts/quality/check-comment-language.py`, `scripts/quality/check-milestone-identifiers.py`,
  `scripts/docs/product-facts.py` (noms d'outils inchangés), scope JaCoCo de `minos-mcp`.
- **Plateformes** : Windows et Linux — identique.
- **Documentation durable et diagrammes** : `docs/user/mcp.md` (catalogue), dossier
  `docs/architecture/diagrams/capacites/surfaces-publiques.md`.

## Questions ouvertes

Aucune question bloquante. Le texte exact des descriptions est relu par le propriétaire (tâche manuelle).
