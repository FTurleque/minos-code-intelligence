Profil : complet.

## Contexte

Motivation : voir `proposal.md`. Un dépôt analysé est une donnée hostile : ce qu'il coûte et les endroits où il mène se décident dans MINOS, avant que JGit ne lise.

## État vérifié au HEAD

Relevé au commit `b2303d09e`, complété par ce changement.

| Fait | Preuve |
|---|---|
| Une seule ouverture sert toutes les lectures du module | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java:167` |
| Un gate refuse toute autre ouverture et tout appel au statut de JGit | `scripts/quality/check-remote-distributed-consistency.py:85-116` |

Chemins courts ci-dessous : `minos-integration-git/src/main/java/com/minos/integration/git/`.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| La spécification ne porte ni ces limites ni la nouvelle limitation | `openspec/specs/analyse-git/spec.md` | code | Quatre exigences ajoutées, une précisée |

## Exigences couvertes

Les quatre exigences ajoutées et l'exigence modifiée de `specs/analyse-git/spec.md`.

## Objectifs et non-objectifs

- **Objectifs** : une quantité de travail et de mémoire bornée, des chemins jugés avant d'être suivis, une réponse qui dit ce qu'elle ne sait pas.
- **Non-objectifs** : garantir une durée ; rendre les limites réglables.

## Responsabilités et frontières des composants

| Composant | Rôle |
|---|---|
| `TrustedRepositoryOpening` | ordre des contrôles, seule ouverture |
| `RepositoryPlaces` | recherche du dépôt, chemins qu'il désigne, taille des listes |
| `ObjectFiles` | fichiers des répertoires d'objets : genre, nombre, taille des index |
| `LocalFileLookup` | dit si un chemin mène à un endroit local, lien par lien |
| `DeclaredConfiguration` | configuration et inclusions dans leurs limites |
| `WorkTreeState` et ses limites | état du dossier de travail |
| `HistoryWalk`, `OpenTrees`, `RenameSearch` | historique, arbres, renommages |

Tout reste dans `minos-integration-git` : la direction des dépendances (ARCH-0068) ne change pas. JGit 7.8 n'offre pas ces limites ; `ConfinedFileOpener` et `BoundedInputStream` de MINOS sont repris.

## Sécurité et isolation

L'ordre de SEC-0083 est gardé : configuration, propriétaire, format, puis contenu. Les chemins que JGit suit en construisant le dépôt sont jugés avec la configuration ; ceux qu'il suit au premier objet le sont après le propriétaire. Les messages sont fixes, sans chemin.

## Erreurs et reprise

| Cas | Réponse |
|---|---|
| Limite de configuration ou de liste, endroit non local | refus de l'ouverture |
| Limite d'un commit | premiers chemins, `DIFF_SCAN_TRUNCATED` |
| Total de l'analyse | `HISTORY_TRUNCATED`, `HISTORY_SCAN_LIMIT` |
| État non établi | `clean` à `false`, `WORK_TREE_STATUS_NOT_ESTABLISHED` ; refus d'une extraction distante |

## Performance et mesure

Sur l'historique de MINOS, relevé au commit `0ca49620a`, les sorties sont identiques avant et après. La taille d'un arbre n'est lue qu'au premier des deux parcours d'un commit. Aucune durée n'est promise.

## Compatibilité, migration et retour arrière

Aucun format persisté. Une valeur de plus dans `limitations`, ajout compatible. Le retour arrière est celui du commit.

Persistance, transactions, états et observabilité : sans objet, rien n'est écrit et aucun cycle de vie ne change.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quel composant borne quelle lecture ? | Surfaces, Git et indexation distante | les cinq exigences | `docs/architecture/diagrams/capacites/analyse-git.md`, vue V13 |
| Séquence nominale et refus | sequenceDiagram (UML) | Dans quel ordre un dépôt est-il jugé puis lu ? | Surfaces, Git et indexation distante | les cinq exigences | `analyse-git.md`, vue V1 |
| Activité ou décision | flowchart (activité) | Un chemin désigné par le dépôt est-il suivi ? | Git et indexation distante | analyse-git › Un chemin désigné par le dépôt analysé mène à un endroit local | `analyse-git.md`, vue V18 |
| Domaine | classDiagram (UML) | Non applicable : aucun type du domaine ne change | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : rien n'est écrit | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance ne change | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande nouvelle | | | |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus ne change | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau | | | |

### Quel composant borne quelle lecture ?

Type : flowchart (composants, adaptation UML) · Portée : cible · Exigences : les cinq

```mermaid
flowchart LR
  surf["Surfaces : CLI, API Java, MCP"] --> service["GitIntelligenceService"]
  remote["JGitRemoteRepositoryMaterializer"] --> opening
  remote --> state
  subgraph gitpart["Git et indexation distante : minos-integration-git"]
    service --> opening["TrustedRepositoryOpening"]
    opening --> places["RepositoryPlaces : chemins et listes"]
    opening --> config["DeclaredConfiguration : configuration"]
    places --> objects["ObjectFiles : fichiers d'objets"]
    objects --> lookup
    places --> lookup["LocalFileLookup : endroit local ?"]
    config --> lookup
    service --> state["WorkTreeState : état du dossier"]
    service --> history["HistoryWalk : historique"]
    history --> trees["OpenTrees : arbres"]
    history --> renames["RenameSearch : renommages"]
  end
```

Chaque limite est posée par le composant qui fait la lecture.

### Dans quel ordre un dépôt est-il jugé puis lu ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : les cinq

```mermaid
sequenceDiagram
  autonumber
  actor A as Appelant
  participant S as GitIntelligenceService
  participant O as TrustedRepositoryOpening
  participant P as RepositoryPlaces
  participant J as JGit
  A->>S: inspect ou analyze(racine)
  S->>O: openContaining(racine)
  O->>P: cherche le dépôt et juge ses chemins
  O->>O: lit la configuration dans ses limites
  alt endroit non local ou limite dépassée
    O-->>A: refus, message sans chemin
  else accepté
    O->>J: construit le dépôt
    O->>O: contrôle le propriétaire, puis le format
    O->>P: juge les listes et les objets empruntés
    alt refus
      O-->>A: refus, message sans chemin
    else accepté
      O-->>S: dépôt ouvert
      S->>J: état et historique, dans leurs limites
      S-->>A: réponse et limitations
    end
  end
```

### Un chemin désigné par le dépôt est-il suivi ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigence : « Un chemin désigné par le dépôt analysé mène à un endroit local »

```mermaid
flowchart TD
  lire(["Fichier qui désigne un chemin"]) --> taille{"dans sa limite ?"}
  taille -->|"non"| refus(["Refus, message sans chemin"])
  taille -->|"oui"| racine{"racine locale, ou celle du projet ?"}
  racine -->|"non"| refus
  racine -->|"oui"| pas["Composant suivant"]
  pas --> lien{"lien ?"}
  lien -->|"oui"| racine
  lien -->|"non"| genre{"fichier ou répertoire ordinaire ?"}
  genre -->|"non"| refus
  genre -->|"oui"| fin{"dernier composant ?"}
  fin -->|"non"| pas
  fin -->|"oui"| suivi(["Suivi"])
```

Un composant absent arrête la recherche sans refus, sauf si le chemin remonte ensuite (`..`) : ce chemin est refusé.

## Décisions

### D1 — Limites

[Décision] Valeurs fixées dans le code, larges pour un dépôt ordinaire : configuration 1 Mio, 64 inclusions, 8 192 octets par ligne, 256 filtres ; fichier qui désigne un chemin 64 Kio ; 64 emprunts ; références compactées 32 Mio ; liste `shallow` 8 Mio ; cinq références suivies depuis `HEAD` ; 1 000 000 fichiers d'objets dont 10 000 dans `pack`, 1 Gio d'index de packs (28 octets par objet dans l'index de son pack, autant dans l'index commun : 19 millions d'objets présents dans les deux), 256 octets par nom de pack dans l'index commun ; index 128 Mio et 500 000 entrées ; arbres ouverts ensemble 16 Mio, lus 256 Mio par commit et 16 Gio par analyse ; renommages 400 fichiers, 2 Gio par commit et 8 Gio par analyse. Alternative écartée : des options, qui déplaceraient la décision vers l'utilisateur.

### D2 — Endroit local

[Décision] Sous Windows, la racine d'un chemin est comparée avant toute lecture : une lettre de lecteur, ou la racine du projet, serveur et partage compris, sans tenir compte de la casse. Sous Linux, les répertoires des périphériques et des processus sont écartés ; un projet que l'utilisateur a placé dans l'un d'eux, comme `/dev/shm`, reste lu avec ce qui est à côté de lui. Alternative écartée : refuser tout chemin désigné, ce qui casserait les worktrees liés et les sous-modules.

### D3 — `clean` et une limitation

[Décision] `clean` reste un booléen : `false` avec une limitation est la lecture prudente et ne rompt aucun client. Alternative écartée : une troisième valeur, incompatible avec le contrat.

### D4 — L'état sans la liste des différences

[Décision] Le parcours ne garde que la réponse. Il va jusqu'au bout même après une différence : `GitIntelligenceTrustTest` l'exige, car ses dépôts sont déjà différents avant le fichier dont la relecture éprouve qu'aucun filtre ne s'exécute. S'arrêter plus tôt laisserait ce contrôle vert sans rien prouver.

### D5 — Format `reftable` refusé

[Décision] Refus par un message qui nomme le format. JGit 7.8 rend la branche du dépôt principal pour un worktree lié. Alternative écartée : ne refuser que les worktrees liés, une règle plus difficile à expliquer pour un format encore rare.

### D6 — Fichier rangé à part par Windows

[Décision] Java ne distingue pas un fichier dédupliqué d'un fichier spécial. Dans le répertoire Git, il est refusé, comme partout dans MINOS ; dans le dossier de travail, l'état est déclaré non établi. Alternative écartée : l'ouvrir, sans savoir ce qu'il est.

## Qualification des capacités

L'activité Git garde sa qualification. L'absence de `WORK_TREE_STATUS_NOT_ESTABLISHED` est la condition pour lire `clean` comme un fait.

## Risques et compromis

| Risque | Mitigation |
|---|---|
| Un dépôt hors norme mais légitime est refusé, ou un dépôt `reftable` | limites larges, message qui dit la raison, note de version |
| Le dépôt change entre le contrôle et la lecture | les réponses restent sans chemin ; un processus local qui écrit dans le dépôt a déjà les droits du compte |

## Vérification

Voir `tasks.md`. Tests de `minos-integration-git`, comparaison avec `git status` de JGit, gates.

## Documentation durable à mettre à jour

Celle de la section Impact de la proposition ; les quatre lignes de traçabilité entrent dans le dossier `analyse-git.md` à l'archivage.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › La lecture d'un dépôt analysé tient dans des limites fixes | Configuration ; liste gardée entière | D1, séquence | 1.1, 1.3 | `DeclaredConfigurationTest`, `RepositoryPlacesTest#theListsKeptWholeHaveALimit` |
| même exigence | arbres ; total ; renommages ; réglage | D1, composants | 1.1 | `OpenTreesTest`, `RenameSearchTest` |
| analyse-git › Un chemin désigné par le dépôt analysé mène à un endroit local | les huit scénarios | D2, activité | 1.3 | `RepositoryPlacesTest`, `DeclaredConfigurationTest` |
| analyse-git › Les fichiers internes d'un dépôt analysé sont ordinaires | les six scénarios | D1, D5, D6, composants | 1.6 | `ObjectFilesTest`, `RepositoryPlacesTest` |
| analyse-git › Un état du dossier de travail non établi est déclaré | les six scénarios | D3, D4 | 1.2 | `WorkTreeStateTest`, `IndexFileLimitsTest`, `RemoteMaterializationFilterTest#aCheckoutWhoseStateIsNotEstablishedIsRefused` |
| analyse-git › Aucun filtre déclaré par le dépôt analysé ne s'exécute | les quatre scénarios, inchangés | D3 | 1.2 | `GitIntelligenceTrustTest` |

## Questions ouvertes

Aucune.
