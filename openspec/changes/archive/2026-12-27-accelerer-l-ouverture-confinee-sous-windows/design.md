**Profil :** complet — le chemin de contrôle d'une primitive de sécurité change.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : « Socle d'E/S » (`minos-engine`, package `com.minos.io`).

## État vérifié au HEAD

[Existant vérifié] au commit `ef2c2f446`.

| Fait | Preuve |
|---|---|
| Sans `SecureDirectoryStream`, l'ouverture suit la voie `openAndVerifyWhileHeld` | `minos-engine/src/main/java/com/minos/io/ConfinedFileOpener.java:107-112` |
| Contrôle des parents, ouverture sans suivre de lien, contrôle des parents, attributs du fichier, chemin réel du fichier | même fichier, `:269-304` |
| Un parent lien, objet spécial ou autre qu'un répertoire est refusé par ses attributs | même fichier, `:312-314` |
| Le parent est ensuite résolu sans suivre les liens, et comparé à la racine | même fichier, `:315-317` |
| `relative` est normalisé, sans `..` ni partie absolue | même fichier, `requireConfinedRelativePath` |
| L'empreinte ouvre chaque fichier par cette primitive | `minos-engine/src/main/java/com/minos/incremental/ProjectFingerprintService.java:335-336` |

### Mesure de départ

Windows 10 Pro 19045, NTFS, Java 21.0.12.1, 4 337 fichiers du dépôt, profondeur moyenne 5,7, deux passes :

| Étape, pour tous les fichiers | Passe 1 | Passe 2 |
|---|---|---|
| Lecture directe | 0,34 s | 0,34 s |
| Ouverture confinée et lecture | 20,4 s | 19,5 s |
| Attributs de chaque parent, une fois | 0,15 s | 0,15 s |
| Attributs et chemin réel de chaque parent, une fois | 7,9 s | 8,7 s |
| Chemin réel du fichier, liens suivis | 1,7 s | 2,0 s |
| Ouverture confinée sans la résolution des parents, et lecture | 3,1 s | 3,5 s |

Mesure faite par un programme jetable qui compile la classe seule.

### Mesure après correction

27 décembre 2026, même poste, même JDK. Un programme jetable appelle `ProjectFingerprintService.capture` avec les classes
d'avant puis d'après, en alternance (avant, après, avant, après), deux passes chaque fois ; le corpus est le même avant et après.

| Corpus | Avant | Après | Empreintes avant et après |
|---|---|---|---|
| Dossier de travail, disque `N:`, 4 397 fichiers, 5,65 parents en moyenne | 26,4 ; 21,6 ; 26,3 ; 17,3 s | 5,9 ; 7,8 ; 4,6 ; 3,8 s | identiques (`8d794b4d…`) |
| Commit `135e975ca` extrait dans le dossier temporaire du compte, disque `C:`, onze niveaux sous la racine du volume, 4 395 fichiers | 124,2 ; 63,8 ; 91,1 ; 112,0 s | 24,5 ; 20,4 ; 26,4 ; 20,3 s | identiques (`c9561f08…`) |

L'empreinte comparée est `projectSha256`, qui couvre le chemin, la taille et le contenu de chaque fichier. La durée restante
dépend du poste : le nombre de chemins réels résolus par fichier est constant (deux, racine et fichier), mais Windows résout
chacun segment par segment depuis la racine du volume. Les deux disques diffèrent aussi : cette mesure ne sépare pas les deux causes.
Les builds d'un autre projet tournaient sur le poste pendant ces mesures : les durées absolues sont donc plutôt hautes et dispersées ; l'alternance avant et après garde la comparaison.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Aucun test ne place une jonction ailleurs que juste sous la racine, ni ne remplace un parent pendant l'ouverture sous Windows | `ConfinedFileOpenerWindowsJunctionTest` | garantie décrite par la Javadoc de la classe | Clos : tâche 1.1, `ConfinedFileOpenerAncestorTest` |

## Exigences couvertes

- stockage-prive-et-secrets › Le coût de l'ouverture confinée ne dépend pas de la profondeur en résolutions de chemin : D1, D2.
- stockage-prive-et-secrets › L'ouverture confinée refuse un parent qui sort de la racine à tout niveau : D1.
- stockage-prive-et-secrets › Un segment de chemin que Windows réécrit est refusé avant tout accès au disque sous la racine : D3.

## Objectifs et non-objectifs

Objectifs : retirer un travail qui ne refuse rien de plus ; appliquer la règle D3. Non-objectif : promettre la preuve d'identité des parents que Windows n'offre pas ici.

## Responsabilités et frontières des composants

`ConfinedFileOpener` seul. Aucun appelant ne change.

## Modèle de domaine et invariants

Non applicable : aucun type public ne change.

## Traitements et interactions

Voir la vue d'activité.

## États et transitions

Non applicable.

## Contrats d'interface

Aucun changement de signature publique. Un refus de confinement s'ajoute, sans chemin dans son message (D3).

## Persistance et intégrité

Non applicable : lecture seule ; l'empreinte d'un projet sans segment réécrit reste identique.

## Transactions, concurrence et idempotence

Un parent encore remplacé au second contrôle est refusé ; l'identité des parents n'est pas prouvée, limite que déclare la Javadoc. Aucun état statique modifiable (exigence existante).

## Sécurité et isolation

La résolution retirée ne suit pas les liens : partant d'une racine canonique et d'un chemin dont les segments sont acceptés, elle rend un chemin
sous la racine dès que les attributs ont accepté le parent. Ce qui refuse une évasion reste : les attributs de chaque
parent, deux fois, et le chemin réel du fichier, liens suivis, canal ouvert. Relecture des
sources de Java 21.0.12.1 (`sun.nio.fs`) : tout point de réanalyse est `isSymbolicLink` ou `isOther`, et le chemin réel
d'un parent est un préfixe de celui du fichier. Seul écart connu, sans évasion : la « Limite déclarée » de la proposition.

Contre-épreuve de la tâche 1.1 sur une copie jetable. Sans la lecture des attributs des parents mais avec leur résolution, les
mêmes quatre tests échouent que sans aucun des deux contrôles : jonction et lien dont la cible est dans la racine, parent remplacé par une
telle jonction, parent qui est un fichier. La résolution retirée ne portait donc aucun de ces refus. Les cibles hors de la racine restent
refusées par le chemin réel du fichier.

Seconde contre-épreuve, les autres contrôles étant égaux : 645 ouvertures donnent le même
résultat avec et sans la résolution retirée.

Relecture de sécurité indépendante du 27 décembre 2026 : verdict « acceptable » au second passage. Un canal reste ouvert si une
`Error` survient après l'ouverture ; ce comportement ne change pas, faute d'appelant qui poursuive après une `Error`.

## Erreurs et reprise

Un segment réécrit échoue par `ConfinementException` (D3) ; les autres exceptions ne changent pas. Un parent illisible échoue par la lecture de ses attributs.

## Observabilité

Non applicable.

## Performance et mesure

Mesure avant et après par l'empreinte du corpus source, tâche 2.2. Aucun seuil de durée n'est fixé : l'exigence compte des résolutions, stables d'un poste à l'autre.

## Compatibilité, migration et retour arrière

Aucune migration. Un projet Windows qui contient un nom finissant par un point ou une espace ne s'indexe pas, sauf si `.minosignore` exclut ce fichier. Retour arrière de l'accélération : rétablir la résolution ; la règle D3 reste.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui paie le coût de l'ouverture confinée ? | Socle d'E/S, Indexation, Surfaces | Le coût de l'ouverture confinée ne dépend pas de la profondeur en résolutions de chemin | `docs/architecture/diagrams/capacites/stockage-prive-et-secrets.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : primitive interne, sa vue d'activité montre les refus | | | |
| Activité ou décision | flowchart (activité) | Quels contrôles un fichier passe-t-il, et lequel disparaît ? | Socle d'E/S | les trois exigences | même dossier |
| Domaine | classDiagram (UML) | Non applicable : aucun type ne change | | | |
| États | stateDiagram-v2 (UML) | Non applicable : rien de tel ne change | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : rien de tel ne change | | | |
| Packages | flowchart (packages) | Non applicable : rien de tel ne change | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : rien de tel ne change | | | |
| Déploiement | flowchart (déploiement) | Non applicable : rien de tel ne change | | | |
| Contexte externe | flowchart (contexte) | Non applicable : rien de tel ne change | | | |

### Qui paie le coût de l'ouverture confinée ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant · Exigences : stockage-prive-et-secrets › Le coût de l'ouverture confinée ne dépend pas de la profondeur en résolutions de chemin

```mermaid
flowchart LR
  index["minos index"] --> empreinte["ProjectFingerprintService"]
  fraicheur["minos_snapshot_freshness"] --> empreinte
  source["LocalSourceReader"] --> ouverture
  empreinte --> ouverture["ConfinedFileOpener"]
  ouverture --> posix["descripteurs de répertoire : Linux"]
  ouverture --> chemins["chemins revalidés : Windows"]
```

L'empreinte ouvre chaque fichier du projet ; seule la voie Windows change.

### Quels contrôles un fichier passe-t-il, et lequel disparaît ?

Type : flowchart (activité, adaptation UML) · Portée : existant et cible · Exigences : les trois exigences du delta

```mermaid
flowchart TB
  debut["chemin relatif normalisé"] --> noms{"Windows : un segment finit par un point ou une espace ?"}
  noms -->|"oui"| refus
  noms -->|"non"| avant["attributs de chaque parent, sans suivre de lien"]
  avant -->|"lien, jonction, objet spécial"| refus["refus de confinement"]
  avant --> retire["chemin réel de chaque parent (retiré)"]
  avant --> ouvre["ouverture sans suivre de lien"]
  ouvre --> apres["attributs de chaque parent, canal ouvert"]
  apres -->|"parent encore remplacé"| refus
  apres --> feuille["attributs et chemin réel du fichier, liens suivis"]
  feuille -->|"hors de la racine"| refus
  feuille --> rendu["canal rendu"]
```

## Décisions

### D1 — Retirer la résolution des parents, garder leurs attributs

[Décision de conception] Écarté : un cache des parents contrôlés, qui ouvrirait une fenêtre de remplacement ; un appel natif par descripteur, qui demanderait du code propre à Windows dans le socle.

### D2 — Prouver par un compte, pas par une durée

[Décision de conception] Une entrée non publique reçoit du test les deux lectures (attributs, chemin réel), pour son seul appel, comme le traitement `beforeOpen` existant.

La voie par chemins revalidés (`openAndVerifyWhileHeld`) devient aussi visible du package, pour que ses refus et son compte
soient prouvés sous Linux, qui ne la choisit jamais en production.

### D3 — Refuser les segments que Windows réécrit

[Décision] Sous Windows, un segment de chemin que le système réécrit (fin par un point ou une espace) est refusé avant tout accès au disque sous la racine. Le contrôle porte sur chaque
segment du chemin relatif, fichier compris, dans la seule voie par chemins revalidés. Ces noms sont ordinaires sous Linux et y restent
lisibles.

## Qualification des capacités

Qualifiée sous Windows et Linux si les tests passent sur les deux. L'absence de preuve d'identité des parents sous Windows reste déclarée dans la Javadoc.

## Risques et compromis

| Risque | Mitigation |
|---|---|
| Un refus dépendait de la résolution retirée | tâche 1.1, tests adverses écrits et verts avant la correction ; relecture de sécurité |

## Vérification

`./mvnw -B -ntp -pl minos-engine,minos-application -am test` sous Windows ; les mêmes classes de test sous WSL ; `python scripts/remediation/check-p0-p2.py`.

## Documentation durable à mettre à jour

Dossier `stockage-prive-et-secrets.md` ; `docs/user/mcp.md` si la durée de `minos_snapshot_freshness` y est écrite ; `docs/user/release-notes/unreleased.md`.

| Document | État |
|---|---|
| `docs/architecture/diagrams/capacites/stockage-prive-et-secrets.md` | fait : deux vues et leurs preuves ; reste à l'archivage : une ligne de traçabilité par exigence nouvelle, puis le renvoi au changement dans la vue des composants |
| `docs/architecture/diagrams/capacites/README.md` | fait : nombre de diagrammes |
| `docs/user/mcp.md`, `docs/user/cli.md` | fait : durées |
| `docs/user/release-notes/unreleased.md` | fait : note nouvelle, durées, règle D3 |

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| stockage-prive-et-secrets › Le coût de l'ouverture confinée ne dépend pas de la profondeur en résolutions de chemin | Fichier peu profond et fichier profond | D1, D2 | 1.2, 2.1 | `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerCostTest.java#aDeepFileCostsAsManyRealPathsAsAShallowOne` (Windows), `#theFallbackResolvesAsManyRealPathsWhateverTheDepth` (Windows et Linux). Rouge avant correction : 4 résolutions à un niveau, 26 à douze |
| stockage-prive-et-secrets › Le coût de l'ouverture confinée ne dépend pas de la profondeur en résolutions de chemin | Parents contrôlés deux fois | D1, D2 | 1.2, 2.1 | `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerCostTest.java#eachParentIsLookedAtOnceBeforeTheOpenAndOnceAfter` (Windows), `#theFallbackLooksAtEachParentOnceBeforeTheOpenAndOnceAfter` (Windows et Linux) |
| stockage-prive-et-secrets › L'ouverture confinée refuse un parent qui sort de la racine à tout niveau | Jonction au milieu du chemin | D1 | 1.1 | `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerAncestorTest.java#refusesAJunctionInTheMiddleOfThePathThatLeavesTheRoot`, `#refusesAJunctionInTheMiddleOfThePathThatStaysInTheRoot` (Windows) ; lien symbolique et fichier à la place du parent : `#refusesASymbolicLinkInTheMiddleOfThePathWhereverItLeads`, `#theFallbackRefusesALinkedParentWhereverItLeads`, `#refusesAParentThatIsARegularFile` (Windows et Linux). Objet spécial autre qu'une jonction : non testé |
| stockage-prive-et-secrets › L'ouverture confinée refuse un parent qui sort de la racine à tout niveau | Parent remplacé juste avant l'ouverture | D1 | 1.1 | `#refusesAParentReplacedByAJunctionThatLeavesTheRootJustBeforeTheOpen`, `#refusesAParentReplacedByAJunctionThatStaysInTheRootJustBeforeTheOpen` (Windows), `#aParentReplacedByALinkJustBeforeTheOpenNeverYieldsTheTarget` (Linux), `#theFallbackRefusesAParentReplacedByALinkJustBeforeTheOpen` (Windows et Linux), même classe |
| stockage-prive-et-secrets › L'ouverture confinée refuse un parent qui sort de la racine à tout niveau | Nom court d'un répertoire | D1 | 1.1 | `#readsAFileOfARootNamedByItsShortName` (Windows), même classe ; sauté si le volume ne crée pas de nom court, exécuté sur le poste de mesure |
| stockage-prive-et-secrets › Un segment de chemin que Windows réécrit est refusé avant tout accès au disque sous la racine | Segment réécrit refusé | D3 | 2.1 | `minos-engine/src/test/java/com/minos/io/ConfinedFileOpenerRewrittenNameTest.java#aSegmentEndingWithADotIsRefusedBeforeAnyRead` (Windows), `#theRuleCoversEverySegmentTheFileIncluded` (Windows et Linux), `#theRuleCoversATrailingSpace` (Linux, sur la règle seule) |
| stockage-prive-et-secrets › Un segment de chemin que Windows réécrit est refusé avant tout accès au disque sous la racine | Point ou espace ailleurs dans le nom | D3 | 2.1 | `#aDotOrASpaceElsewhereInANameIsStillRead` (Windows et Linux), même classe |
| stockage-prive-et-secrets › Un segment de chemin que Windows réécrit est refusé avant tout accès au disque sous la racine | Même nom sous Linux | D3 | 2.1 | `#aNameEndingWithADotOrASpaceIsReadWhereTheSystemKeepsIt` (Linux), même classe |

## Questions ouvertes

Aucune.
