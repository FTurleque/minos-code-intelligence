# Design

**Profil :** complet. Le changement ajoute une commande publique et un processus de longue durée, après une mesure qui peut l'arrêter.

## Contexte

**Changement arrêté après le groupe 1** : la règle de D6 n'est pas tenue, aucun code produit n'est écrit. Ce qui suit décrit la cible étudiée, pas un comportement livré.

Motivation : `proposal.md`. Les exigences fixent ce que la surveillance garantit, quel que soit le mécanisme de détection. Le mécanisme et la durée de calme devaient venir du groupe 1 ; ils ne sont pas fixés, le changement étant arrêté.

## État vérifié au HEAD

Relu au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| `INCREMENTAL_INDEXING` est non supporté pour tout le catalogue | `minos-provider-scip/src/main/java/com/minos/adapter/scip/ScipIndexerCatalog.java:240`, `:260`, `:278`, `:323` |
| Le plan est donc complet dès qu'un fichier change | `minos-engine/src/main/java/com/minos/orchestration/IncrementalIndexingPlanner.java:38` |
| L'exécution capture une empreinte avant et après ; si elles diffèrent, la référence n'est pas promue | `minos-application/src/main/java/com/minos/application/indexing/ProjectIndexingUseCase.java:273-279` |
| Sans référence de l'actif, l'exécution suivante est complète même si rien n'a changé | `minos-engine/src/main/java/com/minos/orchestration/ProjectInvalidationService.java:79-81` |
| Un arbre identique à la référence répond `NO_CHANGES`, sans indexeur | `ProjectIndexingUseCase.java`, `noChanges` |
| L'indexation prend le bail du projet | `ProjectIndexingUseCase.java`, `execute` |
| La politique d'exclusion dit si un chemin est ignoré | `minos-engine/src/main/java/com/minos/discovery/ProjectIgnorePolicy.java:57`, `:87` |
| `ProjectIgnorePolicy.load(Path)`, seule entrée publique, fige les règles au chargement et garde en mémoire les noms de fichiers vus ; elle ne décompte aucun budget (`null`), contrairement à la découverte, qui en passe un | `ProjectIgnorePolicy.java:47-54`, `:130-136`, `:182-192` ; `minos-engine/src/main/java/com/minos/discovery/ProjectDiscoveryService.java:81` |
| Un arrêt propre sur signal existe dans l'explorateur | `minos-explorer/src/main/java/com/minos/explorer/ExplorerSession.java:55` |
| Aucun `WatchService` en production | recherche dans `minos-*/src/main` |
| Une lecture complète de l'arbre : 4 à 26 s sous Windows pour 4 400 fichiers, moins de 2 s sous Linux | `docs/user/mcp.md`, « Coût » |

La durée d'une mise à jour, le délai de détection et l'effet d'une surveillance sur les outils de l'utilisateur ont été mesurés par le groupe 1 : voir « Verdict du 30 décembre 2026 », sous D6.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Relancer dès qu'une référence n'est pas promue ferait tourner l'indexation en boucle pendant que l'on écrit | `ProjectIndexingUseCase.java:273-279` | `ProjectInvalidationService.java:79-81` | D3 : un seul rattrapage par rafale |
| La cible « 5 s » de l'étude d'octobre est indicative | `docs/project/research/minos-evolution-2026-10/EVALUATION.md:70` | aucune exigence | Point de comparaison de la mesure, jamais un engagement |

## Exigences couvertes

| Exigence | Section |
|---|---|
| decouverte-et-negociation › La surveillance d'un projet est une commande explicite au premier plan | D1, D5 |
| decouverte-et-negociation › Une rafale de modifications donne une seule indexation | D3, états |
| decouverte-et-negociation › Une modification pendant l'indexation donne un seul rattrapage | D3, états |
| decouverte-et-negociation › Une perte d'événements de fichiers est rattrapée ou refusée | D2, D4 |
| decouverte-et-negociation › Un échec d'indexation surveillée garde le snapshot actif | D3, séquence |

## Objectifs et non-objectifs

Objectif : un index à jour après une pause de travail, sans coût caché. Non-objectif : un index à jour à chaque frappe.

## Responsabilités et frontières des composants

- `ProjectWatchService` (`com.minos.application.indexing`) tient la boucle : attendre, indexer, rattraper, s'arrêter. Il ne coordonne aucune étape d'indexation : il appelle `ProjectIndexingUseCase`.
- `SourceChangeFeed`, interface du même paquet, rend « quelque chose de visible a changé », « des événements ont pu être perdus » ou « couverture impossible ». Interface justifiée : entrée-sortie du système, avec une horloge et une source simulées dans les tests.
- `WatchCommand` (`minos-cli`) refuse, annonce et traduit l'arrêt.

`minos-application` accède déjà au système de fichiers par les services du cœur ; aucune dépendance nouvelle entre modules (ARCH-0068).

## Modèle de domaine et invariants

Voir la vue « Domaine ». Invariants : au plus une indexation en cours ; au plus un rattrapage en attente ; aucune indexation sans modification signalée ou constatée par une relecture, hors démarrage.

## Traitements et interactions

Voir la vue « Séquence ».

## États et transitions

Voir la vue « États ».

## Contrats d'interface

`minos watch <projet> [--quiet-period <secondes>]`. Au premier plan ; sortie texte, une ligne par indexation (résultat, identifiant du snapshot, durée) et une par échec, avec les textes publics de `minos index`. Codes : 0 arrêt demandé ; 1 refus au démarrage, couverture impossible ou stockage en échec ; 2 usage. Bornes et défaut de `--quiet-period` : non fixés, le changement étant arrêté. Compatibilité : additive.

## Persistance et intégrité

Aucun format, aucun état propre : l'arrêt et le redémarrage repartent de l'empreinte active. Chaque indexation publie et applique la rétention comme aujourd'hui.

## Transactions, concurrence et idempotence

Le bail du projet sérialise avec une autre commande `minos index`. Deux surveillances du même projet ne se corrompent pas : la seconde trouve l'arbre inchangé et répond `NO_CHANGES`, au prix d'une lecture.

## Sécurité et isolation

Le code du projet n'est exécuté que par la voie d'indexation existante, dans son bac à sable (SEC-0070). La détection ne suit pas un lien symbolique et ne lit aucun contenu. Un dépôt hostile peut provoquer des événements en nombre : la file n'en garde qu'un indicateur, donc sa taille est bornée. Aucun chemin absolu n'est rendu.

## Erreurs et cas limites

| Cas | Comportement |
|---|---|
| Runtime d'indexeur non prêt, Java sous Windows natif | Refus au démarrage, avec le diagnostic du plan |
| Indexation en échec | Annoncé, actif gardé, attente d'une modification |
| Racine supprimée ou démontée | Code 1, raison sans chemin absolu |
| Événements perdus, après une réussite ou un échec | Relecture ; une indexation seulement si l'empreinte diffère de celle de la dernière tentative |
| Limite d'abonnements du système | Code 1, limite nommée |

## Observabilité et diagnostic

Les runs restent visibles par `minos index-status`. Un échec interne suit la trace privée existante.

## Performance et volumétrie

Mesures du groupe 1, sous Windows et sous WSL2, pour un petit projet et un moyen (environ 1 500 fichiers) de chaque langage indexable du poste :

1. durée d'une mise à jour après la modification d'un fichier, découpée en empreinte, indexeurs, publication et sémantique ;
2. délai entre l'écriture et le signal, et événements manqués, pour les deux mécanismes de D2 ;
3. effet des abonnements sur la suppression et le renommage de répertoires par l'utilisateur, et nombre d'abonnements ;
4. rejeu d'une séance d'édition enregistrée : indexations lancées, temps passé à indexer, part du temps où l'index est à jour.

La règle qui en tire un verdict est en D6. Ses nombres servent à décider de s'arrêter, ils ne deviennent pas des exigences.

## Compatibilité et migration

Additive. Retour arrière : retirer la commande ; aucun état à nettoyer.

## Diagrammes

### Vues du changement

| Vue | Statut |
|---|---|
| Composants | Dessinée |
| Séquence nominale et refus | Dessinée |
| Activité ou décision | Dessinée : poursuivre ou s'arrêter après la mesure |
| Domaine | Dessinée |
| États | Dessinée |
| Persistance | Non applicable : aucun format ni schéma |
| Packages | Non applicable : aucune dépendance nouvelle entre modules ou packages |
| Cas d'utilisation | Dessinée |
| Déploiement | Non applicable : la commande vit dans le processus de la CLI, au premier plan, sans service installé |
| Contexte externe | Non applicable : aucun système externe |

### Quelles parties surveillent, et laquelle indexe ?

Type : composants (flowchart) · Portée : cible, nouveautés marquées « nouveau » · Exigences : commande explicite, rafale.

```mermaid
flowchart LR
  subgraph cli["minos-cli"]
    cmd["WatchCommand (nouveau)"]
  end
  subgraph app["minos-application"]
    watch["ProjectWatchService (nouveau)"]
    feed["SourceChangeFeed (nouveau)"]
    uc["ProjectIndexingUseCase"]
  end
  subgraph engine["minos-engine"]
    ignore["ProjectIgnorePolicy"]
    fp["ProjectFingerprintService"]
  end
  subgraph mcp["minos-mcp"]
    server["MinosMcpServer"]
  end
  cmd --> watch
  watch --> feed
  watch --> uc
  feed --> ignore
  uc --> fp
  server -. "aucun lien" .- watch
```

### Que se passe-t-il entre l'écriture d'un fichier et le nouvel index ?

Type : séquence UML · Portée : une rafale, son rattrapage et un échec · Exigences : les cinq.

```mermaid
sequenceDiagram
  actor D as Développeur
  participant W as ProjectWatchService
  participant F as SourceChangeFeed
  participant I as ProjectIndexingUseCase
  D->>W: minos watch projet
  W->>I: planSummary(projet)
  alt indexeur non prêt
    W-->>D: code 1, raison
  else indexable
    W->>F: ouvrir la surveillance
    alt couverture impossible
      F-->>W: limite du système
      W-->>D: code 1, limite nommée
    else couverte
      W->>I: executeSummary, au démarrage
      D->>F: écrit des fichiers
      F-->>W: changement visible
      W->>W: attendre la période de calme
      W->>I: executeSummary
      alt échec
        I-->>W: erreur, snapshot actif gardé
        W-->>D: échec annoncé, attente
      else réussite
        I-->>W: snapshot, empreinte promue ou non
        W-->>D: une ligne
        opt changement pendant l'indexation
          W->>W: nouvelle période de calme
          W->>I: executeSummary, une seule fois
        end
      end
      D->>W: Ctrl+C
      W-->>D: code 0
    end
  end
```

La surveillance s'ouvre avant l'indexation de démarrage : une écriture entre les deux n'est pas perdue.

### Dans quel état la surveillance peut-elle être ?

Type : états UML · Portée : `ProjectWatchService` · Exigences : rafale, rattrapage, échec.

```mermaid
stateDiagram-v2
  [*] --> Demarrage
  Demarrage --> Refusee : projet non indexable ou arbre non couvert
  Demarrage --> Indexation : première mise à jour
  AJour --> Calme : changement visible
  AJour --> Relecture : événements perdus
  Calme --> Calme : nouveau changement
  Calme --> Indexation : période écoulée
  Relecture --> AJour : empreinte de la dernière réussite
  Relecture --> EnEchec : empreinte de la dernière tentative en échec
  Relecture --> Indexation : empreinte différente
  Indexation --> AJour : réussite sans changement
  Indexation --> Calme : changement pendant l'indexation
  Indexation --> EnEchec : échec, actif gardé
  EnEchec --> Calme : changement visible
  EnEchec --> Relecture : événements perdus
  AJour --> Arretee : arrêt demandé
  Calme --> Arretee : arrêt demandé
  Indexation --> Arretee : arrêt demandé
  EnEchec --> Arretee : arrêt demandé
  AJour --> Refusee : couverture perdue
  Refusee --> [*] : code 1
  Arretee --> [*] : code 0
```

Aucune transition ne va d'« EnEchec » ou d'« AJour » vers « Indexation » sans changement ni relecture : c'est ce qui interdit la boucle.

Pendant « Calme » ou « Indexation », une perte d'événements compte comme un changement visible. En « EnEchec », elle mène à une relecture : le même arbre échouerait de nouveau, donc seule une empreinte différente relance. Une couverture perdue mène à « Refusee » une fois l'indexation en cours terminée.

### Quels types portent la surveillance ?

Type : classes UML · Portée : cible · Exigences : perte d'événements, une indexation à la fois.

```mermaid
classDiagram
  class ProjectWatchService {
    +watch(String projet, Duration calme, WatchListener) WatchEnd
  }
  class SourceChangeFeed {
    <<interface>>
    +await(Duration) ChangeSignal
    +close()
  }
  class ChangeSignal {
    <<enumeration>>
    NONE
    CHANGED
    EVENTS_LOST
    COVERAGE_LOST
  }
  class WatchListener {
    <<interface>>
    +indexed(IndexExecutionSummary)
    +failed(String raison)
  }
  class ProjectIndexingUseCase
  ProjectWatchService --> SourceChangeFeed
  ProjectWatchService --> ProjectIndexingUseCase
  ProjectWatchService ..> WatchListener
  SourceChangeFeed ..> ChangeSignal
```

### Qui lance une mise à jour, et qui ne le peut pas ?

Type : cas d'utilisation (flowchart) · Portée : mise à jour de l'index · Exigence : commande explicite.

```mermaid
flowchart LR
  dev(("Développeur"))
  ia(("Assistant IA, par MCP"))
  subgraph minos["MINOS"]
    w(["Surveiller un projet"])
    i(["Mettre à jour une fois : index"])
    f(["Savoir si l'index est périmé"])
  end
  dev --> w
  dev --> i
  dev --> f
  ia --> f
  w -. "inclut" .-> i
```

### La mesure autorise-t-elle la suite ?

Type : activité (flowchart) · Portée : fin du groupe 1 · Exigence : aucune ; règle de D6.

```mermaid
flowchart TD
  m["Mesures 1 à 4, Windows et WSL2"] --> c{"minimum mesuré : TypeScript sur les deux ?"}
  c -- non --> o["Arrêt : aucun code des groupes 2 et 3"]
  c -- oui --> d{"un mécanisme tient les cinq critères ?"}
  d -- non --> o
  d -- oui --> s["Écrire mécanisme, calme et bornes, puis groupe 2"]
  o --> x["Mesure publiée, archivage sans exigence, idée mise à jour"]
  x --> r["Le propriétaire peut rouvrir l'idée"]
```

## Décisions

### D1 — Une commande au premier plan

[Proposition] Elle se voit, s'arrête par Ctrl+C et n'ajoute ni service, ni démarrage automatique, ni droit. Écartés : le MCP, que ARCH-0017 garde sans effet ; un service résident, qui demanderait un ADR et une gestion de version entre processus.

### D2 — Le mécanisme de détection se choisit sur la mesure

[Sans suite] Deux candidats, sans dépendance nouvelle : `java.nio.file.WatchService` du JDK 21, avec un abonnement par répertoire visible, et une relecture périodique des métadonnées (taille, date) selon la politique d'exclusion. Le premier est rapide mais n'a pas de mode récursif dans l'API publique et dépend de limites du système ; le second est simple et identique partout, mais coûte à chaque passage. La mesure devait trancher ; aucun des deux ne tient la règle de D6. Une bibliothèque tierce est écartée : ce serait l'arbitrage du propriétaire.

Quel que soit le mécanisme, la politique d'exclusion et un budget de parcours neuf (`SourceBudgetPolicy.DEFAULT.tracker`) sont créés à chaque passage, jamais gardés entre deux. Un passage est une relecture périodique, l'ouverture des abonnements, une relecture après perte ou le tri d'une rafale d'événements. Une politique gardée appliquerait d'anciennes règles et grossirait avec la durée ; un budget gardé finirait par refuser un projet sain. Un budget dépassé en un seul passage vaut « couverture impossible » (D4). La modification d'un fichier d'exclusion est elle-même un changement visible.

### D3 — Un indicateur, pas une file

[Proposition] Une modification lève un indicateur ; l'indexation le baisse en démarrant. À la fin, l'indicateur levé donne une période de calme et une indexation. L'état « empreinte non promue » seul ne relance rien : il s'accompagne d'un changement signalé, et la relecture après perte couvre le cas où le signal manque. Pour la comparer, le service garde en mémoire l'empreinte relevée par l'exécution au début de la dernière tentative ; elle n'est pas recalculée, car une lecture de l'arbre coûte plusieurs secondes sous Windows.

### D4 — Couvrir tout, ou s'arrêter

[Proposition] Une surveillance partielle donnerait un index faux avec l'air d'être à jour.

### D5 — Contrôler l'indexabilité par le plan

[Proposition] `planSummary` rend déjà l'état des indexeurs sans rien écrire : même message que `minos index`, avant de surveiller.

### D6 — Mesurer, puis décider

[Décision] Propriétaire, 28 décembre 2026 : mesurer d'abord, s'arrêter si le résultat est défavorable.

[Proposition] Règle chiffrée, écrite avant toute mesure. La suite est autorisée si un même mécanisme tient les cinq critères sous Windows et sous WSL2 :

| Critère | Mesure | Seuil |
|---|---|---|
| Modifications manquées sans signal de perte | 200 modifications | 0 |
| Opérations de l'utilisateur bloquées | 50 suppressions et renommages de répertoires | 0 |
| Délai de détection médian | 30 écritures isolées | 5 s au plus |
| Délai de détection au 95e centile | les mêmes | 10 s au plus |
| Mises à jour finies avant la rafale suivante | séance rejouée, TypeScript, environ 1 500 fichiers | la moitié au moins |

Le premier délai reprend la cible indicative de l'étude d'octobre ; les autres nombres sont des propositions. Minimum à mesurer : TypeScript sur les deux systèmes. Tout autre couple non mesuré est `NOT_RUN` et reste non qualifié, sans arrêter le changement. Si les deux mécanismes tiennent, D2 départage.

#### Verdict du 30 décembre 2026 : s'arrêter

| Critère | Seuil | Windows, `watch-service` | Windows, `polling` | WSL2, `watch-service` | WSL2, `polling` |
|---|---|---|---|---|---|
| Modifications manquées | 0 | 0 sur 400, tenu | 0 sur 400, tenu | 0 sur 400, tenu | 0 sur 400, tenu |
| Opérations bloquées | 0 | 50 sur 100, **non tenu** | 0 sur 100, tenu | 0 sur 100, tenu | 0 sur 100, tenu |
| Délai médian | 5 s | 2 ms, tenu | 1 352 ms, tenu | moins de 1 ms, tenu | 1 233 ms, tenu |
| Délai au 95e centile | 10 s | 3 ms, tenu | 1 994 ms, tenu | 1 ms, tenu | 1 952 ms, tenu |
| Rafales suivies d'une mise à jour finie à temps | la moitié | 4 sur 20, **non tenu** | 3 sur 20, **non tenu** | `NOT_RUN` | `NOT_RUN` |

Le minimum n'est pas mesuré (indexeur TypeScript absent de WSL2), et aucun mécanisme ne tient les cinq critères sous Windows. Chaque raison suffit. Le poste n'était pas au repos : le cinquième critère sous Windows est à remesurer avant toute réouverture ; la première raison n'en dépend pas. Détail, réserves et conditions de réouverture : `docs/project/research/minos-evolution-2026-10/MESURE-ACTUALISATION-AUTOMATIQUE.md`.

## Qualification des capacités

Non supportée : la règle de D6 n'est pas tenue, la commande n'existe pas.

## Risques et retour arrière

| Risque | Parade |
|---|---|
| Réindexation continue pendant le travail | Période de calme, un seul rattrapage, mesure 4 |
| Un abonnement empêche de supprimer un répertoire sous Windows | Mesure 3, critère d'arrêt |
| Les historiques sont remplacés en trois mises à jour | Documenté ; pas de rétention nouvelle |
| Un projet qui écrit dans son arbre visible à chaque indexation se relance | Test sur chaque langage mesuré ; refus de conclure sinon |

## Vérification

Groupe 1 : mesure et environnement publiés ; `WatchFeasibilityTest` contrôle la justesse du banc ; il passe sous Windows, et sa preuve sous Linux viendra de la CI après le push. Aucun code produit à vérifier. `run_gates.py` complet avant le push.

## Documentation durable à mettre à jour

Mesure : `docs/project/research/minos-evolution-2026-10/MESURE-ACTUALISATION-AUTOMATIQUE.md`, indexée dans le `README.md` du même dossier ; idée mise à jour dans `docs/project/governance/ROADMAP.md`. Aucun autre document ne change, car aucun comportement n'est livré : ni le dossier `decouverte-et-negociation.md`, ni `docs/user/`, ni les notes de version.

## Traçabilité

Aucune exigence n'est réalisée ni intégrée : l'archivage se fait avec `--skip-specs`.

| Exigence | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| La surveillance d'un projet est une commande explicite au premier plan | quatre scénarios | D1, D5, composants | Aucune | Non réalisée |
| Une rafale de modifications donne une seule indexation | deux scénarios | D3, états | Aucune | Non réalisée |
| Une modification pendant l'indexation donne un seul rattrapage | deux scénarios | D3, états | Aucune | Non réalisée |
| Une perte d'événements de fichiers est rattrapée ou refusée | quatre scénarios | D2 à D4, états | Aucune | Non réalisée |
| Un échec d'indexation surveillée garde le snapshot actif | deux scénarios | séquence, états | Aucune | Non réalisée |

## Questions ouvertes

- [Question] Rouvrir ou abandonner l'idée : décision du propriétaire, au vu de la mesure. Recommandation : ne pas rouvrir tant qu'une mise à jour d'environ 1 500 fichiers dépasse 30 s.
