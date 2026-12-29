**Profil :** complet — deux lectures de contenu non fiable changent, dont une borne visible dans les sorties.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Git et indexation distante » (`minos-integration-git`) et « Intelligence de code » (`minos-application`, `com.minos.context`).

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`. `GitIntelligenceService` : `minos-integration-git/src/main/java/com/minos/integration/git/GitIntelligenceService.java`.

| Fait | Preuve |
|---|---|
| Au plus 200 000 commits parcourus par `git.log()` ; les plus anciens que la date sont ignorés après lecture | `GitIntelligenceService.java:116`, `:130-141` |
| Un second `RevWalk` lit les parents et reste ouvert pendant tout le parcours | `:109`, `:343` |
| Nom, e-mail, sujet et chemins gardés entiers | `:150-158` |
| Clé d'auteur gardée par fichier : e-mail entier, sinon nom | `:296`, `:414-420`, `:521` |
| Chaque zone garde l'ensemble de ses chemins, sans borne de nombre ni de longueur | `:533-549` |
| `ActivityBudget` borne des nombres : 2 000 entrées par diff, 20 000 fichiers, 5 000 zones, 50 000 chemins | `:483-490` |
| Le masque du MCP reconnaît une adresse dans un mot entier, séparé par des espacements ou de la ponctuation | `minos-application/src/main/java/com/minos/output/IdentityMask.java:26`, `:63-71` |
| Le contrôle des 8 Mio du MCP a lieu après le rendu | `minos-mcp/src/main/java/com/minos/mcp/MinosMcpTools.java:216-246` |
| `readSource` crée une chaîne par ligne, puis copie la liste | `minos-application/src/main/java/com/minos/context/LocalSourceReader.java:204-225` |
| `readFull` garde déjà un seul texte | même fichier, `:175-196` |
| Appelants de l'extrait : recherche de code, `minos_source`, corpus sémantique | `CodeSearchService.java:119`, `ProjectQueryService#readIndexedSource`, `SemanticDocumentFactory.java:54`, `SemanticCorpusQueryService.java:329` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| La documentation dit que le budget borne le travail de l'analyse | `docs/developer/multi-repo-git.md:152-174` | code : nombres seulement | Compléter la page |
| Les chemins d'une zone échappent au budget | constat AUD-SEC-24, qui ne le cite pas | `:533-549` | Inclus : ils comptent dans le total |

## Exigences couvertes

- analyse-git › Le texte retenu par l'analyse Git est borné et la coupe est déclarée : D1, D2.
- analyse-git › Un commit parcouru ne garde pas son message en mémoire : D4.
- analyse-git › Un sujet de commit coupé finit sur un mot entier : D3.
- analyse-git › La lecture des commits a un coût borné : D6.
- analyse-git › Un commit à l'identité illisible n'empêche pas l'analyse : D7.
- surfaces-publiques › La mémoire d'une lecture de source suit sa taille et non son nombre de lignes : D5.

## Objectifs et non-objectifs

Objectif : une mémoire bornée par des constantes de MINOS, pas par le dépôt. Le coût de lecture des commits l'est aussi (D6). Non-objectif : une durée maximale.

## Responsabilités et frontières des composants

- `RetainedActivity`, classe interne à l'adaptateur extraite de `GitIntelligenceService`, applique les bornes au moment où un texte est gardé ; `ActivityBudget` les porte. Les surfaces ne coupent rien elles-mêmes.
- `DiffWalkBounds` applique la borne d'un chemin pendant la lecture de l'arbre (D1) et celle du coût de cette lecture (D6).
- `LocalSourceReader` change sa représentation interne seulement.

Aucune dépendance de module nouvelle : `minos-integration-git` dépend déjà de `minos-engine`, qui porte `com.minos.io.Sha256`.

## Modèle de domaine et invariants

`CommitActivity` et `ActivityReport` ne changent pas de forme. `ActivityBudget`, type public de l'adaptateur, gagne neuf composants : voir la vue de domaine.

## Traitements et interactions

Voir la séquence et l'activité.

## États et transitions

Non applicable : aucun cycle de vie.

## Contrats d'interface

`limitations` peut contenir `COMMIT_TEXT_TRUNCATED` et `COMMIT_IDENTITY_UNREADABLE` (additif). Aucun champ ne change de nom ni de type. Outil MCP toujours en lecture seule.

## Persistance et intégrité

Non applicable : rien n'est écrit.

## Transactions, concurrence et idempotence

État local à l'appel ; la coupe est déterministe pour un même dépôt et un même budget.

## Sécurité et isolation

Le dépôt est toujours ouvert par `TrustedRepositoryOpening`, et la source par `ConfinedFileOpener`. Les limitations ne citent ni texte, ni chemin, ni auteur.
L'adresse d'auteur sert au décompte des auteurs distincts et reste en mémoire le temps de l'appel, telle quelle : DATA-0019 le prévoit et interdit de la remplacer par une empreinte. Elle n'est rendue que sur demande.

## Erreurs et reprise

Une borne atteinte n'est pas une erreur : la réponse est partielle et le dit. Le refus d'un fichier trop gros ne change pas.

## Observabilité

`limitations`, dans chaque surface.

## Performance et mesure

[Mesuré] sous Windows, JDK 21, 29 décembre 2026. JVM filles des tests, collecteur série :

| Lecture | Avant | Après | Tas du test |
|---|---|---|---|
| 129 commits de 1 Mio de message | échec à 64 Mio | réussite à 12 Mio, avec 257 commits | 64 Mio |
| Commits lus d'avance, messages de 1 Mio | échec à 64 Mio | réussite | 64 Mio |
| Source de 16 Mio, 8 Mi lignes | échec à 192 Mio | réussite à 80 Mio, échec à 56 Mio | 192 Mio |

À 64 Mio, retirer la libération du commit traité, ou garder les messages lus d'avance, fait échouer les scénarios de mémoire. Chacune des deux mesures est donc prouvée.

[Existant vérifié] Essai du 28 décembre 2026, JGit 7.8.1, 60 commits au message de 1 Mio : 126 Mio retenus sans libération, 6 Mio avec `disposeBody()`, et
126 Mio de nouveau si les sujets entiers sont gardés. Les deux corrections sont donc nécessaires. Mesure de l'audit, non rejouée : environ 450 Mio retenus pour un fichier à la limite de taille fait de lignes très courtes.
Après correction, ce cas coûte le texte et quatre octets par ligne. Aucun seuil de durée.

## Compatibilité, migration et retour arrière

Aucune migration. Un historique ordinaire reste sous les bornes ; un sujet de plus de 1 024 caractères est désormais coupé : note de version.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Où la mémoire d'une lecture d'un dépôt analysé est-elle bornée ? | Surfaces, Git et indexation distante, Intelligence de code | les six exigences | `docs/architecture/diagrams/capacites/analyse-git.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Que garde l'analyse d'un commit, et quand le libère-t-elle ? | Surfaces, Git et indexation distante | analyse-git › Un commit parcouru ne garde pas son message en mémoire ; › La lecture des commits a un coût borné ; › Un commit à l'identité illisible n'empêche pas l'analyse | même dossier |
| Séquence nominale et refus | sequenceDiagram (UML) | Que garde la lecture d'une plage de source ? | Surfaces, Intelligence de code | surfaces-publiques › La mémoire d'une lecture de source suit sa taille et non son nombre de lignes | `docs/architecture/diagrams/capacites/surfaces-publiques.md` |
| Activité ou décision | flowchart (activité) | Que devient un texte choisi par l'auteur ? | Git et indexation distante | les deux exigences sur le texte | `analyse-git.md` |
| Domaine | classDiagram (UML) | Quelles bornes le budget d'activité porte-t-il ? | Git et indexation distante | analyse-git › Le texte retenu par l'analyse Git est borné et la coupe est déclarée | `analyse-git.md` |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : rien n'est écrit | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance ne change | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande nouvelle | | | |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus ne change | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau | | | |

### Où la mémoire d'une lecture d'un dépôt analysé est-elle bornée ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant, cible en pointillé · Exigences : les six exigences du changement

```mermaid
flowchart LR
  subgraph surf["Surfaces et contrats"]
    cli["minos-cli : GitActivityCommand"]
    api["minos-api : LocalMinosMultiRepositoryApi"]
    mcp["minos-mcp : MinosMcpTools"]
  end
  subgraph intel["Intelligence de code : minos-application"]
    query["LocalProjectGitQuery"]
    mask["IdentityMask"]
    source["LocalSourceReader"]
  end
  subgraph gitpart["Git et indexation distante : minos-integration-git"]
    service["GitIntelligenceService"]
    walkbounds["DiffWalkBounds"]
    budget["ActivityBudget"]
  end
  depot[("Dépôt analysé, non fiable")]
  cli --> query
  api --> query
  mcp --> query
  mcp --> mask
  mcp --> source
  query --> service
  service --> budget
  service -.->|"cible : coût de lecture d'un commit"| walkbounds
  budget -.->|"cible : bornes de longueur et total"| service
  service --> depot
  source -->|"16 Mio au plus"| depot
  source -.->|"cible : un texte et des positions"| source
```

La borne est posée à la source, avant toute surface. Le masque reçoit un sujet déjà coupé entre deux mots. Les ports intermédiaires sont omis.

### Que garde l'analyse d'un commit, et quand le libère-t-elle ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : analyse-git › Un commit parcouru ne garde pas son message en mémoire

```mermaid
sequenceDiagram
  autonumber
  actor A as Appelant
  participant G as GitIntelligenceService
  participant O as TrustedRepositoryOpening
  participant J as JGit
  A->>G: analyze(racine, requête)
  G->>O: openContaining(racine)
  alt dépôt d'un autre propriétaire
    O-->>G: refus
    G-->>A: échec, aucun commit lu
  else dépôt de confiance
    O-->>G: dépôt ouvert
    loop chaque commit parcouru
      G->>J: commit suivant
      J-->>G: commit sans son message, parents compris
      G->>J: parseBody() de ce seul commit
      opt dans la période demandée
        G->>J: arbres du commit et du parent, parcours borné
        G->>G: garder les textes bornés
      end
      G->>J: disposeBody()
    end
    G-->>A: ActivityReport et limitations
  end
```

La libération a lieu dans tous les cas, y compris pour un commit ignoré ou un échec du traitement.

### Que garde la lecture d'une plage de source ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : surfaces-publiques › La mémoire d'une lecture de source suit sa taille et non son nombre de lignes

```mermaid
sequenceDiagram
  autonumber
  actor A as Appelant
  participant S as LocalSourceReader
  participant C as ConfinedFileOpener
  A->>S: read(fileId)
  S->>C: openConfinedRegularFile(racine, chemin relatif)
  alt chemin hors du projet, ou plus de 16 Mio
    S-->>A: refus, rien n'est gardé
  else source admise
    C-->>S: canal
    S->>S: texte aux fins de ligne normalisées
    S->>S: compter les lignes, puis noter le début de chacune
    S-->>A: SourceFile
    A->>S: range ou excerpt
    S-->>A: sous-chaîne, mêmes numéros et mêmes totaux
  end
```

Compter avant d'allouer donne un tableau de la taille exacte.

### Que devient un texte choisi par l'auteur ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : analyse-git › Le texte retenu par l'analyse Git est borné et la coupe est déclarée ; analyse-git › Un sujet de commit coupé finit sur un mot entier

```mermaid
flowchart TD
  debut(["Texte à garder"]) --> long{"dépasse sa borne ?"}
  long -->|"non"| total{"texte et coût fixe : tiennent dans le total restant de leur nature ?"}
  long -->|"oui"| nature{"nature du texte"}
  nature -->|"sujet"| mot{"espacement dans la borne ou juste après ?"}
  mot -->|"oui"| coupe["Coupé à cet espacement, COMMIT_TEXT_TRUNCATED"]
  mot -->|"non"| sansmot(["Sujet vide, COMMIT_TEXT_TRUNCATED"])
  nature -->|"nom"| nom["Coupé sans scinder un caractère, COMMIT_TEXT_TRUNCATED"]
  nature -->|"e-mail demandé"| mail["Valeur masquée, COMMIT_TEXT_TRUNCATED"]
  nature -->|"identité à compter"| cle(["Non comptée, FILE_TRACKING_TRUNCATED"])
  nature -->|"chemin"| chemin(["Ni suivi ni rendu, PATHS_TRUNCATED"])
  coupe --> total
  nom --> total
  mail --> total
  total -->|"oui"| garde(["Gardé"])
  total -->|"non"| vide(["Retiré, limitation déclarée"])
```

Le total se mesure sur le texte après coupe. Une identité à compter n'est jamais coupée ni remplacée : deux auteurs se confondraient, ou DATA-0019 serait enfreint.

### Quelles bornes le budget d'activité porte-t-il ?

Type : classDiagram (UML, classes) · Portée : cible · Exigences : analyse-git › Le texte retenu par l'analyse Git est borné et la coupe est déclarée

```mermaid
classDiagram
  class GitIntelligenceService {
    +ActivityReport analyze(Path, ActivityQuery)
  }
  class ActivityBudget {
    <<record>>
    +int maxDiffEntriesPerCommit
    +int maxTrackedFiles
    +int maxTrackedZones
    +int maxRetainedChangedPaths
    +int maxSubjectChars
    +int maxAuthorNameChars
    +int maxAuthorEmailChars
    +int maxAuthorIdentityChars
    +int maxPathChars
    +long maxRetainedCommitTextChars
    +long maxRetainedTrackingChars
    +int maxDiffWalkCost
    +long maxTotalDiffWalkCost
  }
  class ActivityReport {
    <<record>>
    +List~String~ limitations
  }
  GitIntelligenceService --> "1" ActivityBudget
  GitIntelligenceService ..> ActivityReport : produit
```

Les neuf derniers composants du budget sont nouveaux. `ActivityReport` est montré pour son seul champ concerné.

## Décisions

### D1 — Bornes

[Décision de conception], modifiables. Sujet : 1 024 caractères. Nom et e-mail rendus : 256. Identité servant au décompte des auteurs : 4 096. Chemin : 4 096, la valeur de `PATH_MAX` sous Linux. Deux totaux séparés,
pour que les chemins ne privent pas les commits de leur texte : 16 Mi caractères pour les textes de commit, 32 Mi pour le suivi, soit au plus 96 Mio de texte. 10 000 commits au sujet, au nom et à l'e-mail remplis jusqu'à la borne, coût fixe compris, tiennent dans le premier (16 millions). Aucune de ces valeurs ne vient d'une mesure d'usage. Écarté : borner seulement le total, qui laisserait un seul commit priver
tous les autres.

[Décision de réalisation] La borne d'un chemin joue deux fois. Un chemin de plus de trois octets par caractère admis dépasse à coup sûr la borne : `DiffWalkBounds` l'écarte de l'arbre avant d'en faire un texte, et le déclare seulement si le commit le modifie. Le contrôle exact, en caractères, reste celui de `RetainedActivity`.

### D2 — Ce qui compte dans le total

[Décision de conception] Chaque entrée gardée compte pour sa longueur plus 64 caractères de coût fixe, à chaque endroit où elle est ajoutée : sans ce coût, des chemins très courts et très nombreux échapperaient au total (l'ensemble des chemins d'une zone n'a pas de borne de nombre). Total des commits : sujet, nom et e-mail de chaque commit rendu, un coût fixe par commit. Total du suivi : chemin rendu, clé de fichier, clé de zone, chemin d'une zone, identité d'auteur. Une identité est gardée une fois par analyse et comptée une fois en entier ; chaque fichier y renvoie, pour le seul coût fixe. Un chemin partagé
compte plusieurs fois : le compte majore la mémoire et reste simple à vérifier. Au premier texte refusé, le total de sa nature est tenu pour atteint : plus aucun texte de cette nature n'est ajouté, même plus court. Une entrée déjà suivie continue d'être comptée, comme pour les bornes de nombre ; ce qui ne peut plus être ajouté est déclaré. `ActivityBudget` garde un
constructeur à quatre arguments, qui prend les valeurs par défaut des bornes nouvelles : `GitIntelligenceActivityBudgetTest` l'utilise.

### D3 — Coupe du sujet

[Décision de conception] « Espacement » a le sens de `\s` dans `IdentityMask`. Couper à la ponctuation ne suffirait pas : une adresse peut contenir un point. Écarté : masquer avant de couper, car le masque est propre au MCP et la CLI rend le sujet tel quel.

### D4 — Libérer le message

[Décision de conception] `RevCommit.disposeBody()` en `finally` pour chaque commit du parcours, et un seul `RevWalk`, en `setRetainBody(false)`, pour le parcours et pour les parents : les commits que JGit lit d'avance pour ordonner le parcours, aussi nombreux que l'historique est large, n'ont pas de message en mémoire. `parseBody` relit celui du commit à traiter, à son tour. L'API existe dans la version de JGit déjà utilisée. Le parcours part de `HEAD`
dans l'ordre par défaut de JGit, celui de `git.log()`, que ce `RevWalk` remplace : `git.log()` ne laisse pas choisir. Un dépôt sans commit donne toujours `UNBORN_HEAD`. La date reste lue dans le commit, et non par `getCommitTime()`, un entier de 32 bits qui déborde en 2038. Relire un commit ignoré coûte une lecture d'objet.

### D5 — Un texte et des positions

[Décision de conception] La source est gardée en un texte aux fins de ligne normalisées et un tableau d'entiers des débuts de ligne. Écarté : un plafond de lignes, qui refuserait des fichiers lisibles aujourd'hui et ferait échouer
l'index sémantique d'un projet entier (`SemanticDocumentFactory` laisse remonter l'erreur).

### D6 — Coût de lecture des commits

[Décision de conception] `maxDiffEntriesPerCommit` compte ce que le parcours rend, pas ce sur quoi il passe. `maxDiffWalkCost` borne donc à part le coût d'un parcours. Chaque entrée vue compte pour 1, gardée ou non, plus 1 par tranche de 32 octets de son chemin, que JGit lit aussi ; un répertoire modifié compte pour 50, parce qu'il faut le lire dans la base d'objets. Au-delà, `DiffWalkBounds` arrête le parcours par `StopWalkException`, que JGit traite comme une fin normale, et le commit porte
`DIFF_SCAN_TRUNCATED` avec les chemins déjà lus.

Valeur : 1 000 000, soit 500 par entrée du plus grand diff admis. Un commit de 2 000 fichiers peut donc toucher 10 000 répertoires et passer sur 500 000 entrées inchangées : un commit ordinaire n'est pas déclaré tronqué, ce que prouve un test à 200 000 entrées. Le commit le plus coûteux de l'historique de MINOS coûte 34 867.

[Décision] `maxTotalDiffWalkCost`, 50 000 000, borne en plus la somme des coûts de l'analyse. S'y ajoute le message de chaque commit lu, pour 1 par tranche de 32 octets, commits plus anciens que la date demandée compris : ils sont lus aussi. L'historique entier de MINOS coûte 5,8 millions. Au-delà, l'historique s'arrête, ce qui est lu est gardé et le rapport porte `HISTORY_TRUNCATED` et `HISTORY_SCAN_LIMIT`. Le commit sur lequel le total s'épuise n'est pas rendu : sans tous ses chemins, il paraîtrait
modifier moins qu'il ne fait. Écarté : continuer avec des commits sans chemins. Ce total borne un travail compté, pas une durée.

Un seul parcours mesure le commit et garde ses premiers chemins ; il remplace la mesure suivie d'un repli. `DiffFormatter.scan` ne vient qu'ensuite, avec le plafond d'un commit et sur les mêmes arbres : son coût, déjà connu, ne peut pas le dépasser et n'est pas compté une seconde fois dans le total. Une modification écartée pour son chemin compte toujours dans `maxDiffEntriesPerCommit`, et le parcours s'arrête aussi dès que ces seules modifications le dépassent.
Écarté : compter les entrées vues dans `maxDiffEntriesPerCommit`, qui déclarerait tronqués des commits ordinaires de grands dépôts.

### D7 — Identité illisible

[Décision de conception] JGit ne rend rien d'un auteur ou d'un committer mal formé, ni d'une date hors du calendrier. Il rend en revanche une date de 1970 pour une ligne sans date, et des textes vides pour un auteur sans nom ni adresse : ces deux cas sont tenus pour illisibles aussi. Une date de 1970 réellement écrite, ou un auteur qui a un nom sans adresse, reste lisible. Le commit est rendu, avec un nom vide, `[masked]` pour adresse, et son auteur n'est pas compté ; son sujet et ses chemins restent des faits. Sans committer lisible, la date est celle d'après laquelle Git l'ordonne (`getCommitTime()`), l'origine des temps à défaut : le commit peut alors être écarté comme trop ancien. La limitation nouvelle
`COMMIT_IDENTITY_UNREADABLE` est posée dans tous les cas, y compris pour un commit écarté. Une limitation distincte de `COMMIT_TEXT_TRUNCATED`, car rien n'a été coupé. Écarté : ignorer le commit, qui perdrait ses chemins ; refuser l'analyse, qui priverait l'utilisateur de tout l'historique pour un commit.

## Qualification des capacités

Activité Git et lecture de source : qualifiées, sous bornes déclarées. Windows et Linux identiques.

## Risques et compromis

| Risque | Mitigation |
|---|---|
| Un vrai sujet de plus de 1 024 caractères est coupé | limitation et note de version |
| Une identité d'auteur de plus de 4 096 caractères n'est pas comptée | limitation `FILE_TRACKING_TRUNCATED` ; aucune adresse réelle n'atteint cette taille |
| Un très grand dépôt atteint le total du suivi | total séparé de celui des commits, limitation déclarée ; relever sur l'historique de MINOS la part consommée |
| Une différence de lecture sur une fin de ligne rare | comparaison champ par champ avec `BufferedReader.readLine` |
| Un commit ou un historique ordinaire est déclaré tronqué par son coût | plafonds distincts et larges, test d'un grand commit ordinaire, mesure sur l'historique de MINOS |
| Une preuve par JVM fille dépend du tas choisi | le rouge est montré avec le même tas ; le résultat attendu est un compte exact, pas l'absence d'erreur |

## Vérification

`./mvnw -B -ntp -pl minos-integration-git,minos-application,minos-api,minos-cli,minos-mcp,minos-app -am test` ; les gates nommés dans la proposition ; relecture de sécurité indépendante.

Lancé pendant la réalisation, en contrôles ciblés : voir les tâches 3.1 et 4.2. La suite entière revient au pilote de la campagne, et la preuve sous Linux à la CI.

### Textes retenus et leur borne

Liste pour la relecture de sécurité (`minos-security-reviewer`).

| Texte retenu | Borne de longueur | Total | Au-delà |
|---|---|---|---|
| Sujet de commit | 1 024 | textes de commit | coupé entre deux mots, `COMMIT_TEXT_TRUNCATED` |
| Nom d'auteur rendu | 256 | textes de commit | coupé, `COMMIT_TEXT_TRUNCATED` |
| E-mail rendu, sur demande seulement | 256 | textes de commit | `[masked]`, `COMMIT_TEXT_TRUNCATED` |
| Identité d'auteur, clé du décompte | 4 096 | suivi, une fois par analyse | non comptée, `FILE_TRACKING_TRUNCATED` |
| Renvoi d'un fichier à une identité | coût fixe | suivi | non compté, `FILE_TRACKING_TRUNCATED` |
| Chemin rendu, clé de fichier, chemin d'une zone | 4 096 | suivi, à chaque endroit | `PATHS_TRUNCATED`, `FILE_TRACKING_TRUNCATED`, `ZONE_TRACKING_TRUNCATED` |
| Clé de zone | celle du chemin | suivi | `ZONE_TRACKING_TRUNCATED` |
| Message brut d'un commit | — | — | un seul à la fois : lu à son tour, puis libéré |
| Source lue | 16 Mio par fichier | — | refus, comme avant |

## Suivi d'audit proposé

Statuts à écrire en fin de campagne, après la fusion : AUD-SEC-24 « corrigé » (exigences de `analyse-git`), AUD-SEC-26 « corrigé » (exigence de `surfaces-publiques`).

## Documentation durable à mettre à jour

Dossiers `analyse-git.md` et `surfaces-publiques.md`, index des dossiers ; `docs/developer/multi-repo-git.md` (« Frontière de ressources de l'analyse ») ; `docs/developer/public-surfaces.md` (le masque ne reçoit plus un sujet sans borne) ; `docs/user/cli.md`, `docs/user/mcp.md` et `docs/user/java-api.md` (textes coupés ou vides) ; `docs/user/architecture-graph.md` (activité par module incomplète) ; `docs/user/release-notes/unreleased.md`.

Bilan : tous faits. Reste à l'archivage : déplacer dans « Traçabilité » les lignes de « Exigences à rattacher à l'archivage » des deux dossiers.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › Le texte retenu par l'analyse Git est borné et la coupe est déclarée | les neuf scénarios | D1, D2, activité, domaine | 1.1, 1.2 | `GitIntelligenceRetainedTextTest`, une méthode par scénario |
| analyse-git › Un commit parcouru ne garde pas son message en mémoire | Commits rendus ; Commits plus anciens que la date demandée ; Commits lus d'avance | D4, séquence | 1.3, 1.5 | `GitIntelligenceHeapTest`, JVM fille, une méthode par scénario |
| analyse-git › Un sujet de commit coupé finit sur un mot entier | Adresse à cheval sur la borne | D3, activité | 1.1, 1.2 | `McpGitActivityTest#anAddressAcrossTheLimitOfASubjectIsNotRenderedEvenInPart` (sortie réelle du MCP) |
| même exigence | Espacement juste après la borne ; Aucun espacement | D3 | 1.1, 1.2 | `GitIntelligenceRetainedTextTest#aCutSubjectKeepsTheWordThatEndsAtTheLimit`, `#aLongSubjectOfOneWordIsEmptyRatherThanCutInsideIt` |
| analyse-git › La lecture des commits a un coût borné | les six scénarios | D6, séquence, domaine | 1.4, 1.7 | `GitIntelligenceDiffWalkTest` |
| analyse-git › Un commit à l'identité illisible n'empêche pas l'analyse | les trois scénarios | D7, séquence | 1.6 | `GitIntelligenceUnreadableIdentityTest`, une méthode par scénario |
| surfaces-publiques › La mémoire d'une lecture de source suit sa taille et non son nombre de lignes | les quatre scénarios | D5, séquence | 2.1, 2.2 | `LocalSourceReaderHeapTest` (JVM fille) pour le premier, `LocalSourceReaderTest` pour les trois autres |

## Questions ouvertes

Aucune.
