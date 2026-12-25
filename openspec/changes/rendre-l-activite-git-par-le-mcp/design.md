**Profil :** complet — un outil MCP est ajouté et un rendu change de module.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Surfaces et contrats » (`minos-mcp`, `minos-cli`, rendu de
`minos-application`) et « Analyse Git » en lecture (`ProjectGitQuery`). Dépend du changement
`lister-les-projets-par-le-mcp` seulement pour le compte d'outils cité dans la documentation.

## État vérifié au HEAD

[Existant vérifié] au commit `641f638a2` (`origin/main`). Lecture du code ; aucun build ni test lancé pour ce relevé.

| Fait | Preuve |
|---|---|
| La commande rend le dépôt, les commits, les fichiers et les zones en JSON par des méthodes privées | `minos-cli/src/main/java/com/minos/cli/command/GitActivityCommand.java:112-165` |
| `workTree` est le chemin absolu du dépôt | même fichier, `:131` ; `docs/user/cli.md`, « Activité Git » |
| `authorName` et `authorEmail` sont rendus par commit | même fichier, `:146-147` |
| Bornes et défauts des options | même fichier, `:39-42`, `:50-53`, `:199-200` |
| Le port applicatif Git a deux lectures : `inspect` et `analyze` | `minos-application/src/main/java/com/minos/application/ProjectGitQuery.java:24-28` |
| L'e-mail est masqué par défaut dans le modèle | `minos-engine/src/main/java/com/minos/git/GitIntelligence.java:19-24` |
| Le garde appelle chaque outil avec ses arguments requis sur un dépôt Git réel | `minos-app/src/test/java/com/minos/app/mcp/McpAuthorEmailGuardTest.java:44-56` |
| Le catalogue n'a pas d'opération Git | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpBackend.java:6-32` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Le commentaire du garde affirme l'absence d'outil Git | `McpAuthorEmailGuardTest.java:25-26` | cible : un outil Git sans identité | Commentaire réécrit dans ce changement ; le garde reste et couvre l'outil |

## Exigences couvertes

- analyse-git › Le MCP rend l'activité Git sans identité d'auteur : D1, D2, D3.
- analyse-git › L'outil Git du MCP a les bornes de la commande et aucune option d'e-mail : D4.
- analyse-git › Le rendu partagé de l'activité Git laisse la sortie de la CLI inchangée : D1.

## Objectifs et non-objectifs

Objectif : donner à un agent l'activité récente d'un dépôt sans rien divulguer des personnes ni du poste. Non-objectif : un outil d'historique général (diff, blame, recherche de commit).

## Responsabilités et frontières des composants

- `minos-application` (package `output`) reçoit le rendu de l'activité Git, avec un paramètre qui dit si l'identité des
  auteurs et le chemin du dépôt sont rendus.
- `minos-cli` : `GitActivityCommand` garde l'analyse des options et délègue le rendu.
- `minos-mcp` : `MinosMcpBackend` gagne `gitActivity`, `MinosApplicationMcpBackend` appelle `ProjectGitQuery` et le rendu
  sans identité ; `McpToolSchemas` porte le schéma.

Direction inchangée : surface → application → moteur (ARCH-0068) ; `minos-mcp` ne dépend pas de `minos-cli`.

## Modèle de domaine et invariants

Non applicable.

## Traitements et interactions

Voir la vue de séquence.

## États et transitions

Non applicable.

## Contrats d'interface

Outil MCP `minos_git_activity`, lecture seule. Arguments : `project` (requis), `days`, `maxCommits`, `maxFiles`,
`zoneDepth` (facultatifs, bornes de la CLI). Réponse : le JSON de `minos git-activity`, privé de `repository.workTree`,
`recentCommits[].authorName` et `recentCommits[].authorEmail`. Erreurs : argument hors bornes ou inconnu (messages
existants), échec Git (voie opaque avec référence). Compatibilité : additive.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Lecture seule du dépôt ; aucun verrou pris, aucun état gardé entre deux appels.

## Sécurité et isolation

- Le dépôt analysé n'est pas de confiance : l'ouverture passe par `TrustedRepositoryOpening`, comme pour la CLI (règle 5
  de `.claude/rules/securite.md`) ; aucun nouvel appel JGit n'est ajouté.
- Les messages de commit et les chemins sont des données hostiles : rendus en chaînes JSON échappées.
- Ni nom, ni e-mail, ni chemin absolu : retirés au rendu, pas masqués ; l'outil n'a aucune option pour les rétablir.
- Limite assumée : un message de commit peut contenir un nom ou une adresse écrits par son auteur.

## Erreurs et reprise

Projet sans dépôt Git ou dépôt refusé par le contrôle du propriétaire : l'échec suit la voie existante du MCP (erreur opaque avec référence), sans chemin.

## Observabilité

Non applicable.

## Performance et mesure

Coût : celui de `minos git-activity`, borné par `maxCommits`. Aucun objectif chiffré ; non mesuré.

## Compatibilité, migration et retour arrière

Additif. Retour arrière : retirer l'outil ; le rendu partagé peut rester.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Où vit le rendu, et qui l'appelle ? | Surfaces et contrats, Analyse Git | les trois exigences | `docs/architecture/diagrams/capacites/analyse-git.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Qu'est-ce qui est retiré avant la réponse ? | Surfaces et contrats | analyse-git › Le MCP rend l'activité Git sans identité d'auteur | même dossier |
| Activité ou décision | flowchart (activité) | Non applicable : aucune décision à l'exécution hors le contrôle des bornes, montré par la séquence |  |  |  |
| Domaine | classDiagram (UML) | Non applicable : aucun type de domaine nouveau |  |  |  |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie |  |  |  |
| Persistance | erDiagram (entité-relation) | Non applicable : aucune écriture ni format |  |  |  |
| Packages | flowchart (packages) | Non applicable : aucune dépendance de module ajoutée |  |  |  |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : un seul cas, montré par la séquence |  |  |  |
| Déploiement | flowchart (déploiement) | Non applicable : même processus, natif ou Docker |  |  |  |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau |  |  |  |

### Où vit le rendu, et qui l'appelle ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : les trois exigences du delta

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats"]
    cli["minos-cli : GitActivityCommand"]
    mcp["minos-mcp : minos_git_activity (cible)"]
  end
  subgraph application["minos-application"]
    render["output : rendu de l'activité Git (cible)"]
    query["ProjectGitQuery"]
  end
  subgraph git["Analyse Git : minos-integration-git"]
    service["GitIntelligenceService"]
    trust["TrustedRepositoryOpening"]
  end
  cli --> query
  cli -.->|"cible : délègue"| render
  mcp -.->|"cible"| query
  mcp -.->|"cible : sans identité"| render
  query --> service
  service --> trust
```

Le rendu quitte la commande pour le module que les deux surfaces voient déjà.

### Qu'est-ce qui est retiré avant la réponse ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : analyse-git › Le MCP rend l'activité Git sans identité d'auteur

```mermaid
sequenceDiagram
  autonumber
  actor A as Agent IA
  participant T as MinosMcpTools
  participant B as MinosApplicationMcpBackend
  participant G as ProjectGitQuery
  participant R as rendu partagé
  A->>T: minos_git_activity(project, bornes)
  alt argument inconnu ou hors bornes
    T-->>A: erreur d'argument
  else arguments valides
    T->>B: gitActivity
    B->>G: inspect, analyze (e-mails masqués)
    G-->>B: dépôt, rapport
    B->>R: rendre sans identité ni chemin
    R-->>B: JSON sans authorName, authorEmail, workTree
    B-->>T: JSON
    T-->>A: résultat d'outil
  end
```

La requête au port ne demande jamais les e-mails : le rendu retire en plus le nom et le chemin.

## Décisions

### D1 — Le rendu passe dans `minos-application`

[Proposition] C'est le seul module commun aux deux surfaces. Écarté : recopier le rendu dans `minos-mcp`, que
l'exigence « La CLI ne recopie pas à l'identique un résumé applicatif » de `surfaces-publiques` interdit dans l'esprit.

### D2 — Ni nom ni e-mail

[Proposition — à confirmer par le propriétaire] Le MCP envoie ses réponses à un modèle tiers ; le nom d'une personne n'aide
pas à comprendre le code. `uniqueAuthorCount` garde l'information utile.

### D3 — Retrait au rendu, pas masquage

[Décision de conception] Une clé absente ne peut pas être prise pour une valeur ; le garde vérifie l'absence des clés.

### D4 — Mêmes bornes que la commande, lues au même endroit

[Proposition] Les bornes deviennent des constantes partagées par la CLI et le schéma MCP, pour ne pas diverger.

## Qualification des capacités

Qualifiée sur les deux systèmes pour un dépôt local dont l'utilisateur est propriétaire. Non qualifiée : dépôt d'un autre propriétaire (refusé par l'ouverture de confiance, comportement existant).

## Risques et compromis

- [Risque] Un message de commit contient une donnée personnelle → limite écrite dans `docs/user/mcp.md`.
- [Risque] Le déplacement du rendu change un octet de la sortie CLI → golden comparé avant et après (tâche 1.1).

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-cli,minos-mcp,minos-app -am test` ; `python scripts/architecture/check-module-boundaries.py` ; `python .claude/scripts/run_gates.py`. Archgate non rejouable hors du poste configuré : le dire dans la PR.

## Documentation durable à mettre à jour

`docs/user/mcp.md` (catalogue, limite assumée), `docs/developer/public-surfaces.md`, `docs/developer/multi-repo-git.md`, `docs/developer/generated/product-facts.md` (généré), dossier `analyse-git.md`, `docs/user/release-notes/unreleased.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › Le MCP rend l'activité Git sans identité d'auteur | Commit d'un auteur connu ; Nombre d'auteurs conservé ; Aucun chemin absolu | D2, D3, séquence | 2.1, 2.2 | à écrire |
| idem | Remote local non divulgué ; Garde des e-mails toujours tenu | « Sécurité et isolation » | 2.1, 2.2, 2.3 | à écrire ; garde existant |
| analyse-git › L'outil Git du MCP a les bornes de la commande et aucune option d'e-mail | les trois scénarios | D4 | 2.1, 2.2 | à écrire |
| analyse-git › Le rendu partagé de l'activité Git laisse la sortie de la CLI inchangée | Sortie JSON caractérisée ; E-mail masqué par défaut en CLI | D1, composants | 1.1, 1.2 | golden existant |

## Questions ouvertes

Aucune question bloquante. Le retrait du nom d'auteur (D2) est à confirmer par le propriétaire.
