**Profil :** complet — une commande CLI et un outil MCP sont ajoutés.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Intelligence de code » (`minos-application`, package `impact`),
« Surfaces et contrats » (`minos-cli`, `minos-mcp`), « Indexation » en lecture (empreintes).

## État vérifié au HEAD

[Existant vérifié] au commit `641f638a2` (`origin/main`). Lecture du code ; aucun build ni test lancé pour ce relevé.

| Fait | Preuve |
|---|---|
| Une requête d'impact porte un `symbolId`, une profondeur (1 à 32) et un nombre de résultats (1 à 10000) | `minos-application/src/main/java/com/minos/impact/ImpactAnalysisRequest.java:8-22` |
| Défauts : profondeur 4, 200 résultats | même fichier, `:25-27` |
| Le service analyse sur une vue de lecture du snapshot | `minos-application/src/main/java/com/minos/impact/ImpactAnalysisService.java:63` |
| `findFileSymbols(projectId, fileId, limit)` existe sur le lecteur de connaissance | `minos-engine/src/main/java/com/minos/store/CodeKnowledgeReader.java:35` |
| Les tests liés sont lus comme des relations | `minos-mcp/src/main/java/com/minos/mcp/MinosApplicationMcpBackend.java:152-171` |
| Le jeu de changements nomme les fichiers ajoutés et modifiés | `minos-engine/src/main/java/com/minos/incremental/ProjectChangeSet.java:14-22` |
| Une liste en ligne de commande se passe par virgules | `minos-cli/src/main/java/com/minos/cli/command/SemanticProjectionCommand.java:33` |

## Écarts

Aucun écart constaté entre code, spec, ADR et documentation sur ce périmètre.

## Exigences couvertes

- tests-lies-et-impact › L'impact d'un ensemble de fichiers agrège leurs symboles : D1, D2.
- tests-lies-et-impact › Sans liste, l'impact porte sur les fichiers changés depuis l'indexation : D3.
- tests-lies-et-impact › L'impact d'un ensemble de fichiers est borné et déclare sa granularité : D4, D5.

## Objectifs et non-objectifs

Objectif : une réponse en un appel à « que peut casser ce changement, quels tests lancer ». Non-objectif : une sélection de tests prouvée complète — l'impact reste potentiel.

## Responsabilités et frontières des composants

- `minos-application` (package `impact`) gagne un service d'impact de changement : il rassemble les racines par
  `findFileSymbols`, demande à `ImpactAnalysisService` un parcours à plusieurs racines, lit les tests liés des racines.
- `ImpactAnalysisService` gagne une analyse à plusieurs racines qui partage ses index par vue ; l'analyse à une racine
  garde sa signature et son résultat.
- Sans liste, le service lit la référence d'empreinte et capture l'empreinte courante (mêmes ports que le changement
  `dire-la-fraicheur-du-snapshot-par-le-mcp`, sans en dépendre).
- `minos-cli` et `minos-mcp` appellent le même service ; un seul rendu JSON dans `minos-application/output`.

## Modèle de domaine et invariants

Non applicable.

## Traitements et interactions

Voir la vue de séquence et la vue d'activité.

## États et transitions

Non applicable.

## Contrats d'interface

CLI : `minos change-impact <projet> [--files <id[,id…]>] [--depth <1..32>] [--limit <1..10000>] [--format <text|json>]`.
Codes : 0 succès (même sans changement), 1 erreur d'exécution, 2 erreur d'usage.

MCP : `minos_change_impact`, arguments `project` (requis), `files` (tableau de chaînes, au plus 500), `depth`, `limit`.

Réponse JSON : `projectId`, `snapshotId`, `source` (`FILES_GIVEN` ou `CHANGED_SINCE_INDEX`), `changedFiles`,
`filesWithoutSymbols`, `rootSymbolCount`, `impacted` (forme de `minos impact`), `relatedTests`, `truncated`,
`limitations`. Additif ; sans effet.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Lecture seule du snapshot actif, résolu une fois par appel ; aucun bail.

## Sécurité et isolation

- Un `fileId` reçu n'est jamais ouvert : il sert de clé dans le snapshot. Un chemin hors racine n'y correspond à rien.
- Sans liste, l'arbre est lu par la capture d'empreinte existante (pas de lien suivi hors racine, exclusions respectées).
- Sorties : identifiants de fichier relatifs, aucune racine absolue ; noms de symboles en JSON échappé.

## Erreurs et reprise

Référence d'empreinte absente sans `--files` : erreur d'exécution au message fixe. Projet sans snapshot actif : erreur existante de l'impact.

## Observabilité

Non applicable.

## Performance et mesure

Un parcours à plusieurs racines sur des index déjà construits par vue. Mesure demandée en tâche 1.1 (1, 100 et 1000 racines sur le corpus du banc) ; aucun seuil fixé.

## Compatibilité, migration et retour arrière

Additif. `minos impact` et `minos_impact` inchangés. Retour arrière : retirer la commande et l'outil.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quelles briques existantes le service assemble-t-il ? | Intelligence de code, Surfaces et contrats, Indexation | tests-lies-et-impact › L'impact d'un ensemble de fichiers agrège leurs symboles | `docs/architecture/diagrams/capacites/tests-lies-et-impact.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Dans quel ordre le snapshot est-il interrogé ? | les mêmes | les trois exigences | même dossier |
| Activité ou décision | flowchart (activité) | D'où viennent les fichiers, et que devient un fichier inconnu ? | Intelligence de code | tests-lies-et-impact › Sans liste, l'impact porte sur les fichiers changés depuis l'indexation | même dossier |
| Domaine | classDiagram (UML) | Non applicable : aucun type de domaine nouveau |  |  |  |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie |  |  |  |
| Persistance | erDiagram (entité-relation) | Non applicable : aucune écriture ni format |  |  |  |
| Packages | flowchart (packages) | Non applicable : aucune dépendance de module ajoutée |  |  |  |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : un seul cas, montré par la séquence |  |  |  |
| Déploiement | flowchart (déploiement) | Non applicable : même processus, natif ou Docker |  |  |  |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau |  |  |  |

### Quelles briques existantes le service assemble-t-il ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : tests-lies-et-impact › L'impact d'un ensemble de fichiers agrège leurs symboles

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats"]
    cli["minos-cli : change-impact (cible)"]
    mcp["minos-mcp : minos_change_impact (cible)"]
  end
  subgraph application["Intelligence de code : minos-application"]
    change["service d'impact de changement (cible)"]
    impact["ImpactAnalysisService"]
  end
  subgraph moteur["minos-engine"]
    reader["CodeKnowledgeReader : findFileSymbols, relations"]
    fp["empreintes : référence et capture"]
  end
  cli -.-> change
  mcp -.-> change
  change -.-> impact
  change -.-> reader
  change -.->|"sans liste"| fp
  impact --> reader
```

### Dans quel ordre le snapshot est-il interrogé ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : les trois exigences du delta

```mermaid
sequenceDiagram
  autonumber
  actor U as Développeur ou agent
  participant S as surface (CLI ou MCP)
  participant C as service d'impact de changement
  participant R as CodeKnowledgeReader
  participant I as ImpactAnalysisService
  U->>S: projet, fichiers, bornes
  alt plus de 500 fichiers ou borne invalide
    S-->>U: erreur d'usage
  else demande valide
    S->>C: analyser
    loop chaque fichier
      C->>R: findFileSymbols(fichier)
      R-->>C: symboles ou rien
    end
    C->>I: parcours depuis les racines (au plus 1000)
    I-->>C: impactés, limitations
    C->>R: tests liés des racines
    R-->>C: relations
    C-->>S: rapport, truncated, limitation de granularité
    S-->>U: texte ou JSON
  end
```

### D'où viennent les fichiers, et que devient un fichier inconnu ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : tests-lies-et-impact › Sans liste, l'impact porte sur les fichiers changés depuis l'indexation

```mermaid
flowchart TD
  debut(["Demande d'impact"]) --> liste{"Liste de fichiers donnée ?"}
  liste -->|"oui"| donnes["source : FILES_GIVEN"]
  liste -->|"non"| ref{"Référence d'empreinte lisible ?"}
  ref -->|"non"| echec(["Erreur : passer une liste de fichiers"])
  ref -->|"oui"| changes["Fichiers modifiés et supprimés : source CHANGED_SINCE_INDEX ; ajoutés : sans symbole"]
  donnes --> chaque{"Le snapshot situe-t-il des symboles dans le fichier ?"}
  changes --> chaque
  chaque -->|"oui"| racines["Symboles non externes : racines"]
  chaque -->|"non"| sans["filesWithoutSymbols"]
  racines --> fin(["Parcours et tests liés"])
  sans --> fin
```

## Décisions

### D1 — Un parcours à plusieurs racines, pas N analyses

[Proposition] Répéter l'analyse par racine recompterait les mêmes impactés. Le service d'impact reçoit l'ensemble des
racines et ne rend aucune d'elles comme impactée.

### D2 — Tests liés des racines seulement

[Proposition] Ce sont les tests dont la preuve porte sur le code modifié. Les tests des impactés sont lisibles par
`minos_related_tests` ; les ajouter ici gonflerait la liste sans preuve directe.

### D3 — Sans liste : l'empreinte, pas Git

[Proposition] L'empreinte répond à « qu'ai-je changé depuis l'indexation » sans rien ajouter au port Git. Pour une
branche entière, l'appelant passe `git diff --name-only`.

### D4 — Bornes reprises de valeurs déjà publiées

[Proposition] 500 fichiers (défaut de `--max-files` de `git-activity`), 1000 racines (maximum de `limit` des relations),
profondeur et nombre d'impactés de `ImpactAnalysisRequest`. Toute troncature est déclarée.

### D5 — La granularité fichier est dite à chaque réponse

[Décision de conception] Tant que l'étendue d'une déclaration n'est pas connue, prendre tout le fichier est la seule
règle exacte ; la limitation la nomme pour que personne ne lise le résultat comme un impact à la ligne.

## Qualification des capacités

Qualifiée pour tout langage dont le provider situe les symboles dans leurs fichiers. Partielle : sur-estimation systématique (tous les symboles du fichier) ; tests liés limités aux conventions reconnues par la dérivation existante.

## Risques et compromis

- [Risque] Un fichier très central rend des milliers d'impactés → `limit` et `truncated`.
- [Risque] L'utilisateur lit la liste de tests comme suffisante → documentation et limitations de l'impact de base conservées.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-cli,minos-mcp,minos-bootstrap,minos-app -am test` ; `python scripts/quality/check-partial-result-consumers.py` ; `python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/user/cli.md`, `docs/user/mcp.md`, `docs/developer/public-surfaces.md`, `product-facts.md` (généré), dossier `tests-lies-et-impact.md`, notes de version.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| tests-lies-et-impact › L'impact d'un ensemble de fichiers agrège leurs symboles | Un fichier modifié ; Deux fichiers au même test ; Fichier sans symbole connu | D1, D2, séquence | 2.1, 2.2 | à écrire |
| idem | Même résultat par les deux surfaces ; Limitations de l'impact conservées | composants | 3.1, 3.2 | à écrire |
| tests-lies-et-impact › Sans liste, l'impact porte sur les fichiers changés depuis l'indexation | les trois scénarios | D3, activité | 2.3 | à écrire |
| tests-lies-et-impact › L'impact d'un ensemble de fichiers est borné et déclare sa granularité | les cinq scénarios | D4, D5 | 2.1, 2.2, 3.1 | à écrire |

## Questions ouvertes

- Non bloquante : coût mesuré d'un parcours à 1000 racines sur le corpus du banc (tâche 1.1).
