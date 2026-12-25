## Why

Un client MCP ne peut pas découvrir les projets enregistrés. Aucun des 31 outils du catalogue ne les liste
(`minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java:105-170`), alors que 26 d'entre eux exigent l'argument
`project`. L'erreur rendue pour une référence inconnue renvoie à `minos project list`
(`minos-application/src/main/java/com/minos/application/resolution/ProjectResolver.java:21-24`), une commande de la CLI
qu'un agent connecté par MCP ne peut pas lancer.

Constaté le 25 décembre 2026 pendant l'étude d'amélioration : sur le poste du mainteneur, deux appels MCP
(`minos_index_status`, `minos_project_structure`) ont répondu `unknown project`, et l'étude n'a pas pu interroger MINOS
par son propre serveur faute de connaître un nom enregistré.

## What Changes

- Nouvel outil MCP en lecture seule `minos_projects` : identifiant, nom, nom du répertoire racine, disponibilité de la
  racine, état d'index et snapshot actif de chaque projet du registre. Le catalogue passe de 31 à 32 outils.
- L'outil ne parcourt aucun dépôt, n'écrit rien et ne rend aucun chemin absolu.
- Une entrée de registre illisible est une ligne à l'état `UNREADABLE`, pas un échec de l'outil.
- Sur le MCP, l'erreur de projet inconnu ou ambigu nomme `minos_projects` au lieu de `minos project list`. Les messages
  de la CLI et de l'API Java ne changent pas.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `surfaces-publiques` : trois exigences ajoutées (liste des projets, entrée illisible isolée, borne de la liste) ;
  l'exigence « Une référence de projet inconnue, ambiguë ou invalide reçoit une erreur actionnable sans fuite » reçoit
  un scénario et voit le scénario « Nom inconnu non sensible conservé » réécrit pour le MCP.

## Hors périmètre

- Résoudre un projet par le chemin de sa racine : la règle de non-divulgation des chemins (AUD-SEC-10) reste entière.
- Enregistrer, renommer ou retirer un projet par le MCP (ARCH-0017 : lecture seule).
- La réécriture des descriptions d'outils et des instructions du serveur : changement
  `decrire-les-outils-mcp-sans-jalon`, qui dépend de celui-ci.
- Les langages, systèmes de build et modules d'un projet : ils demandent la découverte du dépôt et restent à
  `minos_project_structure`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Aucun outil du catalogue ne liste les projets | [Existant vérifié] | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java:105-170`, `MinosMcpBackend.java:6-32` |
| L'erreur de projet inconnu renvoie à une commande CLI | [Existant vérifié] | `ProjectResolver.java:21-24`, rendue par `MinosMcpTools.java:205-208` |
| Un inventaire tolérant aux entrées illisibles existe, avec découverte | [Existant vérifié] | `minos-application/src/main/java/com/minos/application/ProjectInspectionService.java:89-107` (appelle `view`, `:194`) |
| Une vue d'état sans découverte existe pour un projet | [Existant vérifié] | même fichier, `statusView`, `:140-143` |
| Les gates sur le nombre d'outils acceptent un sur-ensemble | [Existant vérifié] | `scripts/quality/check-runtime-dynamic-consistency.py:111-113`, `check-hosted-control-plane-consistency.py:133-136` |
| Nom de l'outil `minos_projects` | [Proposition] | design, D1 |
| Borne de 1000 projets rendus | [Proposition] | design, D4 ; même maximum que `limit` des recherches (`McpToolSchemas.java:34`) |

## Impact

- **Modules du reactor** : `minos-mcp`, `minos-application` (inventaire d'état sans découverte), `minos-app` (goldens).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : MCP, additif (ARCH-0016). CLI, API Java, plugin et NEXUS
  inchangés ; le message d'erreur du MCP pour un projet inconnu gagne une phrase.
- **ADR** : aucun. ARCH-0017 (lecture seule) et la règle AUD-SEC-10 (pas de racine absolue) sont respectés.
- **Gates à rejouer** : `scripts/docs/product-facts.py` puis `scripts/docs/check-current-docs.py`,
  `scripts/quality/check-runtime-dynamic-consistency.py`, `scripts/quality/check-hosted-control-plane-consistency.py`,
  `scripts/architecture/check-module-boundaries.py`, `check-comment-language.py` ; scopes JaCoCo de `minos-mcp` et de
  `minos-application`.
- **Plateformes** : Windows et Linux — même comportement ; le nom du répertoire racine est calculé pour les deux styles
  de séparateur (`MinosApplicationMcpBackend.rootDirectoryName`).
- **Documentation durable et diagrammes** : `docs/user/mcp.md`, `docs/user/README.md`, `docs/user/cli.md`,
  `docs/developer/public-surfaces.md`, `docs/developer/generated/product-facts.md` (généré), dossier
  `docs/architecture/diagrams/capacites/surfaces-publiques.md`, notes `docs/user/release-notes/unreleased.md`.

## Questions ouvertes

Aucune question bloquante. Le nom de l'outil et la borne sont des propositions du design (D1, D4).
