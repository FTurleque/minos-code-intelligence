## Why

MINOS sait estimer l'impact d'**un** symbole (`minos impact <projet> <symbol-id>`, `minos_impact`) et trouver ses tests
liés, mais pas répondre à la question que pose un développeur avant de pousser : « j'ai modifié ces fichiers, qu'est-ce
qui peut casser et quels tests lancer ? ». L'analyse part d'un identifiant de symbole
(`minos-application/src/main/java/com/minos/impact/ImpactAnalysisRequest.java:8-12`) ; pour dix fichiers modifiés, il faut
aujourd'hui lister leurs symboles puis appeler l'impact et les tests liés une fois par symbole.

Les deux briques manquantes existent déjà : le snapshot rend les symboles d'un fichier
(`minos-engine/src/main/java/com/minos/store/CodeKnowledgeReader.java:35`), et l'empreinte de projet sait quels fichiers
ont changé depuis l'indexation (`minos-engine/src/main/java/com/minos/incremental/ProjectChangeSet.java:14-22`).

## What Changes

- Nouvelle commande `minos change-impact <projet> [--files <id[,id…]>]` et nouvel outil MCP `minos_change_impact`.
- Entrée : une liste de fichiers, ou à défaut les fichiers modifiés ou supprimés depuis la dernière indexation.
- Sortie : symboles racines pris dans ces fichiers, symboles potentiellement impactés (bornés), tests liés dédoublonnés, fichiers sans symbole connu, limitations.
- La réponse déclare que **tous** les symboles d'un fichier modifié sont pris pour racines : les lignes modifiées ne sont pas rapprochées des symboles.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `tests-lies-et-impact` : trois exigences ajoutées (impact d'un ensemble de fichiers, fichiers par défaut, bornes et limitation de granularité).

## Hors périmètre

- Calculer un diff Git entre deux révisions : le port `GitIntelligence` ne l'offre pas ; l'appelant passe la liste (`git diff --name-only`).
- Rapprocher les lignes modifiées des symboles : demande l'étendue des déclarations (changement `lire-l-etendue-d-une-declaration`).
- Lancer les tests : MINOS les désigne, il n'exécute rien.
- L'impact avancé par graphe de programme (`minos_impact_v2`) : à étendre ensuite, si la mesure le justifie.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| L'analyse d'impact part d'un seul symbole, profondeur 1 à 32, résultats 1 à 10000 | [Existant vérifié] | `ImpactAnalysisRequest.java:8-27` |
| Le snapshot rend les symboles d'un fichier | [Existant vérifié] | `CodeKnowledgeReader.java:35` |
| Les tests liés sont un genre de relation du snapshot | [Existant vérifié] | `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java:161` |
| Les index d'impact sont construits une fois par vue | [Existant vérifié] | spec `tests-lies-et-impact`, « Les index d'impact sont construits une fois par vue ou par graphe en cache » |
| La CLI refuse une option répétée ; une liste se passe par virgules | [Existant vérifié] | `docs/user/cli.md`, « Règles des arguments » ; `minos-cli/src/main/java/com/minos/cli/command/SemanticProjectionCommand.java:33` |
| Bornes proposées : 500 fichiers, 1000 symboles racines | [Proposition] | design, D4 ; valeurs déjà publiées ailleurs (`--max-files` par défaut, `limit` des relations) |
| Coût d'un parcours à plusieurs racines | [Question] | non mesuré ; tâche 1.1 |

## Impact

- **Modules du reactor** : `minos-application` (package `impact`), `minos-cli`, `minos-mcp`, `minos-bootstrap` (composition), `minos-app` (goldens).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : CLI (commande nouvelle) et MCP (outil nouveau), additifs (ARCH-0016). API Java, plugin, NEXUS : inchangés.
- **ADR** : aucun nouveau ; ARCH-0016 et ARCH-0017 respectés.
- **Gates à rejouer** : `scripts/docs/product-facts.py`, `scripts/docs/check-current-docs.py`, `scripts/quality/check-partial-result-consumers.py` (codes de sortie), `scripts/architecture/check-module-boundaries.py`, scopes JaCoCo.
- **Plateformes** : Windows et Linux — identique ; les identifiants de fichier utilisent `/`.
- **Documentation durable et diagrammes** : `docs/user/cli.md`, `docs/user/mcp.md`, `docs/developer/public-surfaces.md`, `product-facts.md` (généré), dossier `docs/architecture/diagrams/capacites/tests-lies-et-impact.md`, notes de version.

## Questions ouvertes

- Non bloquante : coût mesuré d'un parcours à 1000 racines sur le corpus du banc (tâche 1.1).
