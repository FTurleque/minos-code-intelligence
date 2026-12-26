## Why

Un agent connecté par MCP ne peut pas savoir ce qui a changé récemment dans un dépôt. `minos git-activity` rend les
commits, fichiers et zones actifs (`minos-cli/src/main/java/com/minos/cli/command/GitActivityCommand.java:35-53`), mais
aucun outil du catalogue ne l'expose (`minos-mcp/src/main/java/com/minos/mcp/MinosMcpBackend.java:6-32`). Le commentaire
du garde des e-mails l'écrit : « Le MCP n'a pas d'outil Git »
(`minos-app/src/test/java/com/minos/app/mcp/McpAuthorEmailGuardTest.java:25-26`).

Deux obstacles expliquent l'absence. Le rendu JSON vit dans la commande CLI (`GitActivityCommand.java:112-165`), donc hors
de portée de `minos-mcp`, qui ne dépend que de `minos-application`. Et la sortie de la CLI porte le nom et l'e-mail de
chaque auteur ainsi que le chemin absolu du dépôt, que le MCP ne doit pas envoyer au modèle connecté.

## What Changes

- Nouvel outil MCP en lecture seule `minos_git_activity` : dépôt, commits récents, fichiers et zones actifs, limitations.
- L'outil ne rend ni nom ni e-mail d'auteur, ni chemin absolu du dépôt ; il garde `uniqueAuthorCount`. Les adresses et les lignes d'identité écrites dans le sujet d'un commit sont masquées.
- L'outil répond aussi sur un répertoire de données en lecture seule : quand le fichier témoin du contrôle du propriétaire ne peut pas être créé, le compte du processus est demandé au système. La CLI, l'API et le clone distant partagent ce contrôle.
- Le rendu JSON de l'activité Git passe de `minos-cli` à `minos-application` ; la sortie de `minos git-activity` ne change pas d'un octet.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `analyse-git` : six exigences ajoutées (outil MCP sans identité d'auteur, sujet d'un commit sans adresse ni ligne d'identité, refus sans cause, propriétaire attendu lu sans écrire, bornes de l'outil, sortie de la CLI inchangée).

## Hors périmètre

- Rendre le nom des auteurs au modèle, même sur demande : aucune option ne le permet par le MCP.
- Un diff entre deux révisions : le port `GitIntelligence` n'offre que `inspect` et `analyze` (`minos-engine/src/main/java/com/minos/git/GitIntelligence.java:26-28`).
- Le croisement de l'activité et de l'architecture : changement `croiser-activite-git-et-centralite`.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Aucun outil MCP ne rend l'activité Git | [Existant vérifié] | `MinosMcpBackend.java:6-32`, `McpAuthorEmailGuardTest.java:25-26` |
| Le rendu JSON est dans la commande CLI | [Existant vérifié] | `GitActivityCommand.java:112-165` |
| La CLI rend `workTree`, `authorName` et `authorEmail` | [Existant vérifié] | `GitActivityCommand.java:131`, `:146-147` |
| Bornes de la CLI : jours 1 à 3650, commits et fichiers 1 à 10000, profondeur 1 à 8 | [Existant vérifié] | `GitActivityCommand.java:39-42`, `:50-53` |
| Aucun outil MCP ne doit rendre l'e-mail d'un auteur | [Existant vérifié] | spec `analyse-git`, « L'e-mail d'un auteur n'est rendu que sur demande explicite » |
| Le garde appelle chaque outil du catalogue sur un dépôt réel | [Existant vérifié] | `McpAuthorEmailGuardTest.java:44-56` |
| Le nom d'auteur est lui aussi retiré de la réponse MCP | [Décision] | design, D2, confirmé par le propriétaire |

## Impact

- **Modules du reactor** : `minos-integration-git` (propriétaire attendu), `minos-application` (rendu partagé, package `output`), `minos-cli` (délègue le rendu), `minos-mcp`, `minos-app` (goldens, garde).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : MCP, additif (ARCH-0016) — un outil de plus. CLI : sortie inchangée. API Java, plugin, NEXUS : inchangés.
- **ADR** : aucun nouveau ; DATA-0019 (faits Git, e-mail masqué), ARCH-0017 (lecture seule) et SEC-0083 (ouverture de confiance) respectés.
- **Gates à rejouer** : `scripts/docs/product-facts.py`, `scripts/docs/check-current-docs.py`, `scripts/quality/check-remote-distributed-consistency.py` (ouverture de confiance), `scripts/architecture/check-module-boundaries.py`, Archgate (règle de DATA-0019 sur l'e-mail), scopes JaCoCo de `minos-mcp` et `minos-application`.
- **Plateformes** : Windows et Linux — même comportement ; seule la lecture du compte du processus diffère (design, D7) : un processus Windows élevé, sur un répertoire de données en lecture seule, est refusé.
- **Documentation durable et diagrammes** : `docs/user/mcp.md`, `docs/developer/public-surfaces.md`, `docs/developer/multi-repo-git.md`, `docs/developer/generated/product-facts.md` (généré), dossier `docs/architecture/diagrams/capacites/analyse-git.md`, notes `docs/user/release-notes/unreleased.md`.

## Questions ouvertes

Aucune.
