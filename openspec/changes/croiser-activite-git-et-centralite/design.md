**Profil :** complet — une commande CLI est ajoutée.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Analyse Git » et « Intelligence de code » en lecture
(`ProjectGitQuery`, services d'architecture), « Surfaces et contrats » (`minos-cli`).

## État vérifié au HEAD

[Existant vérifié] au commit `641f638a2` (`origin/main`). Lecture du code ; aucun build ni test lancé pour ce relevé.

| Fait | Preuve |
|---|---|
| `FileActivity` : chemin, nombre de commits, nombre d'auteurs, dernière modification | `minos-domain/src/main/java/com/minos/domain/git/FileActivity.java:6-12` |
| `ZoneActivity` agrège par préfixe de répertoires de profondeur fixe | `minos-domain/src/main/java/com/minos/domain/git/ZoneActivity.java:6-11` ; `GitActivityCommand.java:42` |
| `ArchitectureModuleCentrality` : comptes entrants et sortants par module | `minos-application/src/main/java/com/minos/architecture/ArchitectureModuleCentrality.java:17-26` |
| `ArchitectureModule` : identifiant, nom, chemin relatif | `minos-application/src/main/java/com/minos/architecture/ArchitectureModule.java:14-17` |
| Le chemin relatif d'un module est rendu portable | `minos-application/src/main/java/com/minos/architecture/ArchitectureTopologyService.java:159-162` |
| Le port applicatif Git rend le rapport d'activité | `minos-application/src/main/java/com/minos/application/ProjectGitQuery.java:24-28` |

## Écarts

Aucun écart constaté entre code, spec, ADR et documentation sur ce périmètre.

## Exigences couvertes

- analyse-git › L'activité Git est rendue par module d'architecture : D1, D2.
- analyse-git › Les signaux d'activité et de centralité restent séparés : D3.
- analyse-git › L'activité hors de tout module est comptée à part : D4.

## Objectifs et non-objectifs

Objectif : mettre sur une ligne ce qui change et ce dont on dépend. Non-objectif : dire quoi refactorer.

## Responsabilités et frontières des composants

- `minos-application` gagne un service qui lit le rapport d'activité (`ProjectGitQuery.analyze`) et la vue
  d'architecture (`ArchitectureIntelligenceService`), rattache les fichiers aux modules et rend un rapport.
- `minos-cli` : nouvelle commande ; `minos-bootstrap` câble le service.
- Le service ne lit ni dépôt ni snapshot lui-même : il compose deux lectures existantes.

## Modèle de domaine et invariants

Non applicable : un record de rapport par module, sans invariant propre.

## Traitements et interactions

Voir la vue de séquence et la vue d'activité.

## États et transitions

Non applicable.

## Contrats d'interface

CLI : `minos hotspots <projet> [--days <1..3650>] [--max-commits <1..10000>] [--max-files <1..10000>] [--format <text|json>]`,
défauts de `git-activity`. Codes : 0, 1, 2. `commitTouches` d'un module est le nombre de couples commit-fichier de la
fenêtre dont le fichier est rattaché à ce module.

JSON : `projectId`, `snapshotId`, `query`, `historyTruncated`, `filesTruncated`, `modules` (liste de `module`,
`relativePath`, `commitTouches`, `changedFileCount`, `lastChangedAt`, `incomingModuleCount`, `outgoingModuleCount`,
`incomingDependencyCount`, `activityNature`, `centralityNature`), `unassigned`, `limitations`.

## Persistance et intégrité

Non applicable : rien n'est écrit.

## Transactions, concurrence et idempotence

Non applicable.

## Sécurité et isolation

- Le dépôt est ouvert par l'ouverture de confiance existante ; aucun appel JGit n'est ajouté.
- La requête d'activité ne demande pas les e-mails ; le rapport ne rend ni nom ni e-mail.
- Chemins de modules et de fichiers : relatifs, rendus échappés en texte (`TerminalText`).

## Erreurs et reprise

Projet sans dépôt Git, dépôt refusé ou sans snapshot actif : messages existants des deux lectures, code 1.

## Observabilité

Non applicable.

## Performance et mesure

Coût : une analyse d'activité bornée par `--max-commits` et une vue d'architecture, déjà mises en cache par leurs services. Rattachement linéaire en fichiers × profondeur de chemin ; non mesuré.

## Compatibilité, migration et retour arrière

Additif. Retour arrière : retirer la commande.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quelles lectures existantes sont composées ? | Analyse Git, Intelligence de code, Surfaces et contrats | analyse-git › L'activité Git est rendue par module d'architecture | `docs/architecture/diagrams/capacites/analyse-git.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Dans quel ordre les deux signaux sont-ils lus ? | les mêmes | les trois exigences | même dossier |
| Activité ou décision | flowchart (activité) | À quel module un fichier est-il rattaché ? | Intelligence de code | analyse-git › L'activité hors de tout module est comptée à part | même dossier |
| Domaine | classDiagram (UML) | Non applicable : un record de rapport sans invariant |  |  |  |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie |  |  |  |
| Persistance | erDiagram (entité-relation) | Non applicable : aucune écriture ni format |  |  |  |
| Packages | flowchart (packages) | Non applicable : aucune dépendance de module ajoutée |  |  |  |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucun acteur ni cas nouveau hors celui de la séquence |  |  |  |
| Déploiement | flowchart (déploiement) | Non applicable : même processus, natif ou Docker |  |  |  |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau |  |  |  |

### Quelles lectures existantes sont composées ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : analyse-git › L'activité Git est rendue par module d'architecture

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats : minos-cli"]
    cmd["hotspots (cible)"]
  end
  subgraph application["minos-application"]
    svc["service de croisement (cible)"]
    gitq["ProjectGitQuery"]
    arch["ArchitectureIntelligenceService"]
  end
  cmd -.-> svc
  svc -.-> gitq
  svc -.-> arch
```

### Dans quel ordre les deux signaux sont-ils lus ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : les trois exigences du delta

```mermaid
sequenceDiagram
  autonumber
  actor U as Développeur
  participant C as hotspots
  participant S as service de croisement
  participant A as ArchitectureIntelligenceService
  participant G as ProjectGitQuery
  U->>C: projet, fenêtre
  alt option hors bornes
    C-->>U: erreur d'usage, code 2
  else
    C->>S: croiser
    S->>A: modules et centralité du snapshot actif
    A-->>S: modules, centralité, limitations
    S->>G: analyze(racine, fenêtre, sans e-mails)
    G-->>S: fichiers actifs, limitations
    S-->>C: lignes par module, unassigned, limitations
    C-->>U: texte ou JSON
  end
```

### À quel module un fichier est-il rattaché ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : analyse-git › L'activité hors de tout module est comptée à part

```mermaid
flowchart TD
  f(["Fichier actif, chemin relatif"]) --> c{"Un chemin de module est-il un préfixe de répertoires du fichier ?"}
  c -->|"aucun"| u["Compté dans unassigned"]
  c -->|"un ou plusieurs"| l["Module de plus long chemin"]
  l --> m["Compté dans ce module"]
```

Le préfixe est comparé segment par segment : `core` n'est pas un préfixe de `core-utils/a.ts`.

## Décisions

### D1 — Recompter par fichier, pas réutiliser les zones

[Proposition] Les zones ont une profondeur fixe qui ne coïncide pas avec les modules ; le rapport par fichier permet un
rattachement exact.

### D2 — Plus long préfixe de répertoires

[Proposition] Règle déterministe pour les modules imbriqués. Un module de chemin vide (racine) reçoit ce qu'aucun autre
ne prend ; sans un tel module, le reste va dans `unassigned`.

### D3 — Aucun score

[Décision de conception] Combiner les deux nombres demanderait une pondération sans source. La sortie trie par activité
et montre la centralité ; le lecteur juge.

### D4 — `unassigned` conserve la somme

[Proposition] Le total reste vérifiable : rien ne disparaît entre le rapport Git et le rapport par module.

## Qualification des capacités

Qualifiée pour un projet dont le snapshot porte des modules et dont le dépôt est lisible par l'ouverture de confiance. Partielle : `--max-files` peut tronquer la liste des fichiers actifs, ce que `filesTruncated` déclare ; les compteurs par module sont alors des minorants.

## Risques et compromis

- [Risque] Lu comme un classement d'importance → limitation rendue, aucun score.
- [Risque] Fichiers tronqués par `--max-files` → compteurs minorants, déclarés.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-cli,minos-bootstrap,minos-app -am test` ; `python scripts/quality/check-remote-distributed-consistency.py` ; `python .claude/scripts/run_gates.py`.

## Documentation durable à mettre à jour

`docs/user/cli.md`, `docs/user/architecture-graph.md`, `docs/developer/multi-repo-git.md`, `product-facts.md` (généré), dossier `analyse-git.md`, notes de version.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › L'activité Git est rendue par module d'architecture | Deux modules, un seul actif ; Modules imbriqués ; Préfixe de nom, pas de répertoire ; Fenêtre bornée | D1, D2, activité | 1.1, 1.2, 2.1 | à écrire |
| analyse-git › Les signaux d'activité et de centralité restent séparés | les trois scénarios | D3 | 1.1, 1.2 | à écrire |
| analyse-git › L'activité hors de tout module est comptée à part | les trois scénarios | D4, activité | 1.1, 1.2 | à écrire |

## Questions ouvertes

Aucune question bloquante.
