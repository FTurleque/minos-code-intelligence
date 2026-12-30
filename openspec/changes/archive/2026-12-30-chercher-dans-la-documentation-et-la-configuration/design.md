**Profil :** complet — un outil MCP, un port et une règle d'admission de fichiers s'ajoutent.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : « Sémantique et explorateur », « Surfaces et contrats », « Git et
indexation distante » (règles Git), « Persistance et secrets » (refus), « Composition et frontières » (port).

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`. Lecture du code ; aucun build lancé.

| Fait | Preuve |
|---|---|
| L'index sémantique ne décrit que des symboles et leurs fichiers | `minos-application/src/main/java/com/minos/application/semantic/SemanticDocumentFactory.java` |
| `SemanticDocumentKind` est relu par `valueOf` dans deux magasins : une valeur nouvelle rend l'index illisible par une version antérieure | `minos-storage/`, `FileSemanticVectorStore`, `PostgresSemanticReadQueries` |
| Un index tient au plus 32 768 documents à 768 dimensions | `minos-application/src/main/java/com/minos/application/semantic/SemanticIndexBudget.java:15-19` |
| L'index lexical se construit depuis une liste de textes, sans dépendre d'un symbole | `minos-application/src/main/java/com/minos/application/semantic/LexicalCorpus.java#of` |
| `.gitignore` et `.minosignore` de la racine seulement ; règles imbriquées et `info/exclude` non lues, par choix écrit | `minos-engine/src/main/java/com/minos/source/ProjectIgnoreRules.java#load` |
| Répertoires toujours ignorés : `.git`, `.idea`, `.minos`, `.minos-m0`, `node_modules`, `target`, `dist`, `out` | même fichier, `HARD_IGNORED_DIRECTORY_NAMES` |
| Lecture confinée, liens refusés, 16 Mio au plus, UTF-8 | `minos-application/src/main/java/com/minos/context/LocalSourceReader.java:244`, `:284` |
| Tout dépôt analysé s'ouvre par `TrustedRepositoryOpening` ; un gate refuse une autre ouverture | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java`, `scripts/quality/check-remote-distributed-consistency.py` |
| « Hors d'un dépôt » et « dépôt refusé » sont deux échecs distincts à l'ouverture | même classe, `openContaining` |
| Budgets de parcours : 100 000 fichiers, 2 Gio | `minos-engine/src/main/java/com/minos/source/SourceBudgetPolicy.java` |
| Le port Git existe et le composeur le fournit | `minos-engine/src/main/java/com/minos/git/GitIntelligence.java`, `minos-bootstrap/src/main/java/com/minos/bootstrap/DefaultMinosApplicationComposer.java:150` |
| 36 outils MCP, nombre tenu par un test et cité dans cinq pages | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpToolsTest.java:33`, `docs/user/mcp.md:3`, `docs/user/README.md:231`, `docs/user/cli.md:553`, `docs/developer/public-surfaces.md:223`, `docs/architecture/diagrams/capacites/surfaces-publiques.md:221` |

JGit évalue lui-même les règles imbriquées, `info/exclude` et le fichier d'exclusion de l'utilisateur :
`WorkingTreeIterator#isEntryIgnored`, vérifié dans l'archive JGit déclarée par le projet.

Relu au commit `c0c0b7432`, départ de la réalisation : ces faits tiennent, sauf un. Le corpus hybride peut être construit
deux fois par deux requêtes simultanées ; seule la première construction est gardée (`HybridSearchService#corpus`).

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| « Ignoré par Git » demande plus que ce que MINOS lit | décision du propriétaire du 28 décembre 2026 | `ProjectIgnoreRules#load` | Les règles Git complètes, lues par JGit, pour cette recherche seulement |

## Exigences couvertes

- recherche-semantique › La recherche dans les documents ne lit qu'une liste fermée de formats : D1, D2.
- recherche-semantique › Un fichier ignoré n'est jamais lu par la recherche dans les documents : D3.
- recherche-semantique › La recherche dans les documents déclare une configuration Git non lue : D3.
- recherche-semantique › Un fichier au nom de secret est toujours refusé : D4.
- recherche-semantique › Un résultat de recherche dans les documents est situé et déclaré : D5.
- recherche-semantique › La recherche dans les documents est bornée : D6.
- surfaces-publiques › Une recherche dans la documentation et la configuration est offerte sur demande : D7.
- surfaces-publiques › Le MCP ne lit que les fichiers connus du snapshot actif : D5.

## Objectifs et non-objectifs

Objectif : trouver la bonne page ou le bon réglage, sans exposer ce qui est privé. Non-objectif : comprendre la
configuration, ou la relier au code.

## Responsabilités et frontières des composants

- `ProjectFileListing` (nouveau port, `com.minos.git`, `minos-engine`) : fichiers d'un projet que ni Git ni MINOS n'ignorent, avec deux indications : règles de Git appliquées ou projet hors de Git, dépôts imbriqués laissés de côté.
- `GitProjectFileListing` (`minos-integration-git`) : implémentation JGit, par `TrustedRepositoryOpening`. `GitIgnoreRules` lit les fichiers de règles et borne leur coût, `GitIgnorePattern` évalue une règle, `ProjectTreeWalk` parcourt l'arbre.
- `CorpusCache` (`com.minos.application.semantic`) : cache des corpus de recherche, partagé par la recherche hybride et par celle-ci.
- `DocumentAdmission` (`com.minos.source`, `minos-engine`) : formats par portée et noms de secrets ; fonction pure sur un chemin relatif.
- `DocumentSearchService` (`com.minos.application.semantic`) : admission, lecture, découpage, classement. Il doit vivre à côté de `LexicalCorpus`, qui n'est pas public.
- `DocumentSections` (même package) : découpage en sections.
- `DocumentSearchApi` et `LocalDocumentSearchApi` (`minos-api`), outil MCP, opération CLI.

## Modèle de domaine et invariants

Voir le classDiagram. Invariants : aucun fichier n'est ouvert avant d'avoir passé les cinq contrôles ; un résultat ne se
présente jamais comme un fait de code.

## Traitements et interactions

Voir la séquence et l'activité.

## États et transitions

Non applicable : aucun état durable ; le cache se recalcule.

## Contrats d'interface

Entrée : `project`, `query` (64 Kio au plus, comme la recherche hybride), `scope`, `limit` 1 à 100.

```json
{"contractVersion":"1","mode":"DOCUMENT_SEARCH","projectId":"…","scope":"documentation",
 "filesSearched":214,"secretNamedFilesSkipped":3,"unreadableFilesSkipped":0,
 "hits":[{"fileId":"docs/guide.md","startLine":18,"endLine":41,"heading":"Installation",
   "content":"…","score":0.82,"truncated":false}],
 "limitations":["SOURCE_READ_FROM_DISK_NOT_FROM_INDEXED_STATE","DOCUMENT_SEARCH_IS_LEXICAL_ONLY",
   "SENSITIVE_VALUES_IN_ORDINARY_FILES_NOT_DETECTED"]}
```

Les compteurs portent sur les fichiers au format de la portée que ni Git ni MINOS n'ignorent. Les fichiers ignorés ne sont pas
comptés : un répertoire ignoré n'est pas parcouru, leur nombre serait donc faux.

CLI : `minos ide document-search <project> <query> --scope documentation|configuration [--limit N]`.

## Persistance et intégrité

Non applicable : rien n'est écrit ; formats de snapshot, de vecteurs et schéma PostgreSQL inchangés.

## Transactions, concurrence et idempotence

Le corpus en mémoire porte l'identité de ses fichiers (chemin, taille, date de modification), relevée à chaque requête ; si
elle diffère, il est reconstruit. Le cache est celui du corpus hybride, extrait de son service ; la clé porte le projet et le genre de corpus. Une seule construction à la fois, tous projets
confondus : deux constructions simultanées ajouteraient leur mémoire. Un corpus dont un fichier n'a pas pu être ouvert n'est pas
gardé, car cet échec peut cesser sans changer ni taille ni date. Une modification qui garde taille et date n'est pas vue : limite acceptée, identique à celle d'un outil de construction.

## Sécurité et isolation

- **Dépôt hostile** : les règles Git viennent d'un dépôt non fiable. Elles sont lues après l'ouverture de confiance, sous des bornes de taille et de coût (D9) ; aucun filtre n'est exécuté, car aucun contenu ne passe par l'index Git.
- **Fermé par défaut** : un doute écarte le fichier ou refuse la recherche. Refusent la recherche : un fichier de règles trop grand, qui n'est pas en UTF-8 ou qui est un lien ; une règle que JGit ne sait pas appliquer ; un `core.excludesFile` que le dépôt déclare hors de son arbre de travail ; un dépôt dont l'arbre de travail n'est pas le dossier qui porte `.git` ; une règle de `.minosignore` inutilisable, que l'indexation, elle, passe avec un avertissement.
- **Ordre** : règles de Git, règles de MINOS, format, nom de secret, puis ouverture confinée sans suivre de lien. Le nom suffit à refuser : aucun octet n'est lu.
- **Consentement** : un agent qui a accès au serveur peut lire tout fichier admis. C'est plus large que `minos_source`. Le guide utilisateur le dit, avec le moyen d'écarter un fichier : `.minosignore`.
- **Contenu non fiable** : le texte rendu est une donnée ; la description de l'outil le dit.
- **Sorties** : chemins relatifs seulement ; le compte des fichiers écartés, jamais leurs noms.

## Erreurs et reprise

Portée ou requête invalide : erreur d'usage. Racine absente, dépôt refusé, budget dépassé : erreur sans chemin absolu, sans
résultat partiel. Aucune erreur ni aucun journal ne reprend le texte d'une règle. Relancer suffit après correction.

## Observabilité

Compteurs et limitations dans la réponse ; `latencyMillis` n'est pas ajouté, pour garder une réponse déterministe.

## Performance et mesure

Chaque requête parcourt l'arbre pour relever tailles et dates, puis lit le corpus en mémoire. La durée est mesurée sur MINOS
par la tâche 5.1, à froid et à chaud, et consignée sans seuil : aucune source n'en fixe un. La pertinence n'est pas mesurée,
faute de corpus annoté pour ces fichiers ; elle reste nommée dans la feuille de route.

[Existant vérifié] Mesure du 30 décembre 2026 : dépôt MINOS au commit `cf38b61df`, Windows 10, AMD Ryzen 7 5700G (8 cœurs),
48 Gio, JDK 21, requête de trois mots, dix résultats. Cinq JVM neuves par taille de tas ; dans chacune, une recherche à froid puis
dix à chaud par portée, la documentation d'abord. Les valeurs sont les bornes des cinq JVM ; « à chaud » est une médiane par JVM.

| Portée | Fichiers | Tas | À froid | À chaud |
|---|---|---|---|---|
| `documentation` | 1 853 | 1 Gio | 3,3 à 3,8 s | 1,9 à 2,3 s |
| `documentation` | 1 853 | 4 Gio | 3,4 à 3,9 s | 0,38 à 0,48 s |
| `configuration` | 475 | 1 Gio | 0,7 à 0,9 s | 0,31 à 0,37 s |
| `configuration` | 475 | 4 Gio | 0,7 à 1,1 s | 0,34 à 0,45 s |

Avec 1 Gio, le corpus de la documentation (83 Mo estimés) dépasse la part du cache (64 Mo) : il n'est pas gardé et chaque
recherche relit les fichiers. La réponse est la même, seule la durée change. Avec 4 Gio, il est gardé.

## Compatibilité, migration et retour arrière

Additif. Retour arrière sans conséquence : aucun fichier écrit.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui parcourt, qui refuse et qui classe ? | Surfaces, Sémantique, Git | recherche-semantique › La recherche dans les documents ne lit qu'une liste fermée de formats | `docs/architecture/diagrams/capacites/recherche-semantique.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Comment une recherche répond-elle, et quand est-elle refusée ? | les mêmes | recherche-semantique › Un fichier ignoré n'est jamais lu par la recherche dans les documents | même dossier |
| Activité ou décision | flowchart (activité) | Quels contrôles un fichier passe-t-il avant d'être ouvert ? | Sémantique, Git | recherche-semantique › Un fichier au nom de secret est toujours refusé | même dossier |
| Domaine | classDiagram (UML) | Quels ports et types s'ajoutent ? | minos-engine, minos-application | recherche-semantique › Un résultat de recherche dans les documents est situé et déclaré | même dossier |
| États | stateDiagram-v2 (UML) | Non applicable : aucun état durable |  |  |  |
| Persistance | erDiagram (entité-relation) | Non applicable : rien n'est écrit |  |  |  |
| Packages | flowchart (packages) | Quelles dépendances de modules sont empruntées ? | Composition et frontières | recherche-semantique › Un fichier ignoré n'est jamais lu par la recherche dans les documents | même dossier |
| Cas d'utilisation | flowchart (cas d'utilisation) | Qui peut faire quoi avec la recherche dans les documents ? | Surfaces | surfaces-publiques › Une recherche dans la documentation et la configuration est offerte sur demande | `docs/architecture/diagrams/capacites/surfaces-publiques.md` |
| Déploiement | flowchart (déploiement) | Non applicable : mêmes processus, mêmes montages |  |  |  |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe |  |  |  |

### Qui parcourt, qui refuse et qui classe ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : recherche-semantique › La recherche dans les documents ne lit qu'une liste fermée de formats

```mermaid
flowchart LR
  subgraph surfaces["Surfaces et contrats"]
    mcp["minos_search_documents (cible)"]
    cli["minos ide document-search (cible)"]
    api["DocumentSearchApi (cible)"]
  end
  subgraph semantique["minos-application"]
    service["DocumentSearchService (cible)"]
    sections["DocumentSections (cible)"]
    lexical["LexicalCorpus"]
    cache["CorpusCache (cible)"]
    hybride["HybridSearchService"]
  end
  subgraph moteur["minos-engine"]
    admission["DocumentAdmission (cible)"]
    regles["ProjectIgnoreRules"]
    port["ProjectFileListing (cible)"]
    lecteur["ConfinedFileOpener"]
  end
  subgraph git["minos-integration-git"]
    adaptateur["GitProjectFileListing (cible)"]
    reglesgit["GitIgnoreRules (cible)"]
    confiance["TrustedRepositoryOpening"]
  end
  mcp -.-> service
  cli -.-> service
  api -.-> service
  service -.-> admission
  service -.-> regles
  service -.-> port
  service -.-> lecteur
  service -.-> sections
  service -.-> lexical
  service -.-> cache
  hybride -.-> cache
  adaptateur -.->|"implémente"| port
  adaptateur -.-> confiance
  adaptateur -.-> reglesgit
  adaptateur -.-> regles
```

### Comment une recherche répond-elle, et quand est-elle refusée ?

Type : sequenceDiagram (UML, séquence) · Portée : cible · Exigences : recherche-semantique › Un fichier ignoré n'est jamais lu par la recherche dans les documents

```mermaid
sequenceDiagram
  autonumber
  actor A as Assistant
  participant S as DocumentSearchService
  participant G as ProjectFileListing
  participant D as DocumentAdmission
  participant L as Lecture confinée
  A->>S: projet, requête, portée
  S->>G: fichiers que ni Git ni MINOS n'ignorent
  alt dépôt refusé ou règles illisibles
    G-->>S: échec
    S-->>A: erreur, aucun fichier ouvert
  else liste rendue, ou projet hors de Git
    G-->>S: chemins, tailles, dates
    S->>D: format et nom
    D-->>S: admis ou refusé
    opt identité changée depuis le dernier corpus
      S->>L: lire les fichiers admis
      L-->>S: contenus
      S->>S: découper et construire le corpus
    end
    S-->>A: sections classées, compteurs, limitations
  end
```

### Quels contrôles un fichier passe-t-il avant d'être ouvert ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : recherche-semantique › Un fichier au nom de secret est toujours refusé

```mermaid
flowchart TD
  debut(["Fichier du projet"]) --> git{"Écarté par les règles de Git ?"}
  git -->|"oui"| ignore(["Écarté, non compté"])
  git -->|"non, ou hors de Git"| minos{"Écarté par les règles de MINOS ?"}
  minos -->|"oui"| ignore
  minos -->|"non"| format{"Format de la portée ?"}
  format -->|"non"| ignore
  format -->|"oui"| secret{"Un composant au nom de secret ?"}
  secret -->|"oui"| refuse(["Écarté et compté"])
  secret -->|"non"| lien{"Fichier ordinaire, sans lien ?"}
  lien -->|"non"| ignore
  lien -->|"oui"| lisible{"16 Mio au plus et UTF-8 ?"}
  lisible -->|"non"| refuse
  lisible -->|"oui"| admis(["Découpé et cherché"])
```

### Quels ports et types s'ajoutent ?

Type : classDiagram (UML, classes) · Portée : cible · Exigences : recherche-semantique › Un résultat de recherche dans les documents est situé et déclaré

```mermaid
classDiagram
  class ProjectFileListing {
    <<interface>>
    +list(Path projectRoot, ProjectIgnoreRules ignoreRules, SourceBudgetPolicy budget) FileListing
  }
  class FileListing {
    <<record>>
    +boolean gitRulesApplied
    +boolean nestedRepositoriesLeftOut
    +boolean conditionalConfigurationLeftOut
    +List files
  }
  class DocumentScope {
    <<enumeration>>
    DOCUMENTATION
    CONFIGURATION
  }
  class DocumentAdmission {
    +inScope(DocumentScope scope, String relativePath) boolean
    +secretNamed(String relativePath) boolean
  }
  class DocumentHit {
    <<record>>
    +String fileId
    +int startLine
    +int endLine
    +String heading
    +String content
    +double score
    +boolean truncated
  }
  class CorpusCache {
    +stats() CorpusCacheStats
  }
  class DocumentSearchService {
    +search(String projectReference, DocumentRequest request) DocumentResponse
  }
  class HybridSearchService
  DocumentSearchService --> ProjectFileListing
  DocumentSearchService --> CorpusCache
  HybridSearchService --> CorpusCache
  DocumentSearchService ..> DocumentAdmission
  DocumentSearchService ..> DocumentHit
  ProjectFileListing ..> FileListing
  DocumentAdmission ..> DocumentScope
```

### Quelles dépendances de modules sont empruntées ?

Type : flowchart (vue de packages, adaptation UML) · Portée : existant et cible · Exigences : recherche-semantique › Un fichier ignoré n'est jamais lu par la recherche dans les documents

```mermaid
flowchart LR
  bootstrap["minos-bootstrap"] --> application["minos-application"]
  bootstrap --> git["minos-integration-git"]
  application --> engine["minos-engine"]
  git --> engine
  engine --> domain["minos-domain"]
```

Aucune arête nouvelle : l'application ne connaît que le port, et la composition fournit l'adaptateur, comme pour
`GitIntelligence`.

### Qui peut faire quoi avec la recherche dans les documents ?

Type : flowchart (vue de cas d'utilisation, adaptation UML) · Portée : cible · Exigences : surfaces-publiques › Une recherche dans la documentation et la configuration est offerte sur demande

```mermaid
flowchart LR
  assistant(["Assistant de code"])
  developpeur(["Développeur"])
  hote(["Application Java hôte"])
  subgraph minos["MINOS"]
    doc(["Chercher dans la documentation"])
    conf(["Chercher dans la configuration"])
    ecarter(["Écarter un fichier par .minosignore"])
  end
  assistant -.-> doc
  assistant -.-> conf
  developpeur -.-> doc
  developpeur -.-> conf
  developpeur --> ecarter
  hote -.-> doc
  hote -.-> conf
```

## Décisions

### D1 — Une recherche à la demande, hors de l'index

[Proposition] Ajouter ces fichiers à l'index sémantique changerait son format, rendrait un index neuf illisible par une
version antérieure, forcerait une reconstruction, enverrait la configuration à un modèle et consommerait un budget de
documents que MINOS lui-même dépasse déjà à 768 dimensions. Alternative écartée pour ces raisons ; elle reste possible si une
mesure de pertinence montre que les mots ne suffisent pas.

### D2 — Deux portées, jamais mêlées

[Décision] Propriétaire, 28 décembre 2026 : liste fermée de formats. [Proposition] La portée est obligatoire : un agent qui
cherche un guide ne reçoit pas de configuration sans l'avoir demandé.

### D3 — Les règles de Git par JGit, sans regarder ce que Git suit

[Décision] « moins les fichiers ignorés par Git ». [Proposition] Un fichier qu'une règle écarte reste écarté même s'il est
suivi : l'intention écrite est de le tenir à part, et lire l'index Git d'un dépôt non fiable serait une surface de plus.
Alternative écartée : étendre `ProjectIgnoreRules`, dont la Javadoc refuse une version partielle de la sémantique de Git.

[Existant vérifié] `TrustedRepositoryOpening#openContaining` lève la même `IllegalArgumentException` pour un projet hors de Git et
pour un `.git` que JGit ne reconnaît pas. [Proposition] Le port rend donc un résultat typé. « Hors de Git » n'est rendu que si aucune
entrée `.git` n'existe à la racine ni dans un dossier parent ; une entrée présente mais inutilisable refuse la recherche.

[Décision] Prises à la réalisation :

- Le port reçoit aussi `ProjectIgnoreRules` : un seul parcours applique les deux jeux de règles, sans entrer dans un répertoire que l'un d'eux écarte.
- JGit ouvre le dépôt et lit sa configuration ; MINOS lit les fichiers de règles et évalue chaque règle (`GitIgnorePattern`). `WorkingTreeIterator` lit ces fichiers sans borne, passe une règle invalide après l'avoir écrite dans le journal, et ne suit pas `core.ignoreCase`. `FastIgnoreRule` compare des caractères là où Git compare des octets, et sa durée ne se borne pas. `GitProjectFileListingTest#anUnusualRuleSetsAsideWhatGitSetsAside` et `#theListedFilesAreThoseGitDoesNotIgnore` comparent le résultat à celui de Git.
- En cas de doute sur une règle, la recherche refuse : fichier qui n'est pas en UTF-8, règle mal formée (crochet non fermé, classe inconnue), `core.excludesFile` du dépôt qui désigne un fichier hors de lui ou une forme à développer (`~`, `%(…)`), réglage d'exclusion dans `config.worktree` ou sur la ligne de son en-tête. Une configuration sous condition (`includeIf`) est déclarée par `GIT_CONDITIONAL_CONFIGURATION_NOT_READ`, même placée après un autre en-tête sur la même ligne.
- `ProjectIgnoreRules#loadStrictly` applique la même prudence au `.minosignore` et au `.gitignore` de la racine : UTF-8 exigé. `ProjectTreeWalk` n'entre pas dans un dossier qu'une de leurs règles désigne, barre finale ou non. L'indexation garde `load` et son empreinte : elle juge chaque fichier seul.
- Un dépôt imbriqué, sous-module compris, n'est pas parcouru : ses règles sont les siennes. La réponse le dit par `NESTED_GIT_REPOSITORIES_NOT_SEARCHED`.

### D4 — Liste des noms de secrets

[Décision] Les noms de secrets sont toujours refusés. [Proposition] La liste, comparée en `Locale.ROOT` à chaque composant du
chemin : commence par `.env` ; contient `secret`, `password`, `passwd`, `credential`, `token`, `apikey`, `api-key`,
`api_key`, `private-key`, `private_key` ; égale `.npmrc`, `.pypirc`, `settings.xml`, `settings-security.xml`. Elle refuse
trop plutôt que pas assez : une page nommée `stockage-prive-et-secrets.md` est écartée. Le compte rendu à l'appelant évite
que cette absence passe pour une réponse.

[Décision] À la réalisation, après relecture : la liste gagne `.yarnrc.yml`, `auth.json`, `gradle.properties`, `*.tfvars.json`,
`.docker/config.json`, `.claude/settings.local.json`, tout nom qui commence par `mot-de-passe` (pluriel et variantes compris) et
les noms `identifiant(s)` et `jeton(s)`, extension mise à part. Un fichier de configuration est aussi refusé quand un
composant contient `service-account` ou `kubeconfig`, ou commence par `identifiants` ou `jeton`, ou quand son nom contient un des
mots français. Une page qui parle de ces sujets reste cherchée. Sur ce dépôt, ces ajouts écartent un fichier de plus,
`minos-intellij/gradle.properties`, et aucune page ; au total 48 pages et 7 fichiers de configuration sont écartés.

### D5 — Le résultat porte son extrait

[Proposition] `minos_source` ne lit pas ces fichiers, et son contrat ne s'élargit pas : ce serait ouvrir tout fichier admis,
au lieu des sections trouvées. Une section Markdown va d'un titre au suivant ; les autres formats se coupent par blocs de
lignes. Un extrait suit la borne des extraits de code, 768 tokens ; une section plus longue donne plusieurs blocs.

[Décision] À la réalisation : seuls les titres `#` ouvrent une section, pas un titre souligné. `truncated` est vrai quand une seule
ligne dépasse la borne : elle est alors coupée en plusieurs extraits, pour que chacun de ses mots reste trouvable. L'en-tête YAML d'une page, un commentaire HTML et
un bloc de code n'ouvrent pas de section ; une citation qui finit ferme le bloc ouvert en elle.

[Limite] Une liste se reconnaît à sa puce, sans arbre Markdown : un bloc de code qu'un élément laisse ouvert continue après lui,
et une clôture très indentée dans un code indenté de liste peut en ouvrir un. Le titre rendu peut alors être faux ; le texte reste cherché.

### D6 — Les budgets existants, aucun nouveau

[Existant vérifié] `SourceBudgetPolicy.DEFAULT` pour le parcours, `SemanticIndexBudget.DEFAULT` pour les documents et leur
contenu, la part `HYBRID_CORPUS` pour le cache. Les deux corpus partagent une seule instance de cache : deux caches de même part
doubleraient le plafond.

[Existant vérifié] `LocalSourceReader` décode avec remplacement des octets invalides. [Proposition] Cette recherche décode
strictement et compte le fichier refusé ; le lecteur existant garde son comportement pour `minos_source`.

[Décision] À la réalisation : la construction d'un corpus est aussi bornée au quart du tas, sinon les budgets de l'index, faits pour
un tas large, pourraient épuiser un tas réduit. Au-delà, la recherche échoue et nomme les deux remèdes.

### D7 — Un outil nouveau plutôt qu'un argument

[Proposition] Ajouter une portée à `minos_search_code` ou à `minos_hybrid_search` mêlerait des résultats sans symbole à des
contrats qui en promettent un.

### D8 — Recherche d'une solution existante

[Existant vérifié] JGit, déjà déclaré, ouvre le dépôt et lit sa configuration ; son évaluation des règles ne convient pas (D3) ; `LexicalCorpus` classe des textes. Aucune dépendance
ajoutée : pas d'analyseur Markdown, un titre et un bloc de code se reconnaissent ligne par ligne.

### D9 — Bornes des règles d'exclusion

[Décision] À la réalisation. Un fichier de règles : 1 Mio, 8 192 octets par ligne. Les règles en vigueur au même endroit : 2 Mio en
mémoire. L'application des règles : 5 × 10^8 pas, comptés et non mesurés à l'horloge, pour que le verdict soit le même sur
chaque machine. Au-delà, la recherche est refusée. Une règle coûte au plus sa longueur multipliée par celle du nom comparé,
classes comprises. Une interruption du fil d'exécution arrête le calcul.

Mesures du 30 décembre 2026 (Ryzen 7 5700G, Windows 10, JDK 21, trois exécutions par forme de règles) : les huit formes les plus
coûteuses essayées atteignent le plafond en 2,2 à 5,3 s. Un parcours simulé de 200 000 fichiers sous 300 règles usuelles demande
2,9 × 10^8 pas et 3,1 s (une exécution) ; les 4 696 fichiers de ce dépôt sont listés en 1,3 s.

Les règles de MINOS (`.minosignore`, et `.gitignore` de la racine) ont leur propre budget de 5 × 10^8 pas pour tout le parcours,
avec le même refus et la même interruption (`ProjectIgnoreRules#loadStrictly`). Une règle est d'abord écartée quand le chemin ne
contient pas son plus long texte sans joker ; son verdict reste celui de l'indexation, qui n'a pas ce budget. Mêmes conditions de
mesure : douze formes de règles atteignent le plafond en 1,8 à 5,1 s. Les 200 000 fichiers sous 300 règles usuelles demandent
8,5 × 10^7 pas et 0,7 s (une exécution).

## Qualification des capacités

Recherche dans la documentation et recherche dans la configuration : **partielles**, pertinence non mesurée. Aucune des deux n'a de signal sémantique, et la réponse le dit.

## Risques et compromis

- [Risque] Un secret dans un fichier au nom ordinaire est rendu à l'agent → limitation dans chaque réponse, guide, `.minosignore`.
- [Risque] Le parcours de chaque requête est lent sur un grand dépôt → mesuré ; la portée exclut les répertoires ignorés avant d'y entrer.
- [Limite] JGit ne lit pas `includeIf` : un `core.excludesFile` déclaré dans un fichier inclus sous condition n'est pas appliqué ; la réponse le dit.
- [Limite] Dans le conteneur Docker, la configuration Git du compte de l'hôte est absente : le guide le dit, la réponse ne peut pas le savoir.
- [Limite] Un réglage écrit sur la ligne de son en-tête, dans un fichier lui-même inclus par la configuration, n'est pas détecté.
- [Limite] Un dépôt de plusieurs centaines de milliers de fichiers aux règles très nombreuses peut dépasser le plafond de D9 : la recherche est refusée.
- [Compromis] Une question sans mot commun avec la page ne la trouve pas.

## Vérification

Groupes 1 à 3, sous Windows, le 30 décembre 2026, tests ciblés lancés par le wrapper Maven : `DocumentAdmissionTest`,
`ProjectIgnoreRules*Test`, `GitProjectFileListingTest`, `GitIntelligenceTrustTest`, `GitRefusalMessagePathTest`,
`DocumentSectionsTest`, `DocumentSearchServiceTest`, `DocumentSearchCompositionTest`, `Hybrid*Test` et `Semantic*Test`, verts.

- Rouge observé : 42 tests d'admission et de règles Git échouent quand les noms ne sont pas contrôlés et que les règles de Git ne sont pas lues. Dix-huit gardes retirées une à une font chacune échouer au moins un test.
- Sauté sous Windows : `GitProjectFileListingTest#aSymbolicLinkIsNotFollowedAndALinkedRuleFileRefuses` (Linux seul). Les jonctions sont éprouvées sous Windows.
- Sous Linux (WSL, JDK 21), par le lanceur JUnit sur les mêmes classes compilées : `DocumentAdmissionTest`, `ProjectIgnoreRulesHostileInputTest`, `GitProjectFileListingTest` (liens symboliques compris), `DocumentSectionsTest` et `DocumentSearchServiceTest`, verts ; les deux tests de jonction y sont sautés.
- Surfaces, sous Windows : `MinosMcpSearchDocumentsTest`, `IdeIntelligenceCommandTest`, `DocumentSearchSurfacesTest`, `A2SurfaceCharacterizationTest` et les tests voisins du MCP et de la CLI, verts. Rouge observé avant le code : 12 échecs, le tool et l'opération n'existant pas.
- Non exécuté sous Linux : les tests des surfaces, `DocumentSearchCompositionTest` et le build Maven ; la CI les lance après le push.

Corrections après les relectures, sous Windows : test rouge observé avant les corrections, et dix-neuf gardes retirées une à une
font chacune échouer au moins un test. Comparaison aléatoire à
Git 2.51 : 2 000 dépôts aux règles et aux noms tirés au sort (graines 100000 à 101999), 43 281 fichiers listés, 28 073 écartés par Git. Aucun
fichier de trop, aucun de moins ; un dépôt refusé pour une règle mal formée. Le harnais n'est pas livré.

La suite Maven complète revient au pilote, avant le push. Relecture de sécurité : agent `minos-security-reviewer`, après la
réalisation.

## Documentation durable à mettre à jour

Dossiers `recherche-semantique.md` et `surfaces-publiques.md` ; `docs/user/README.md`, `docs/user/mcp.md`, `docs/user/cli.md`,
`docs/user/java-api.md`, `docs/developer/public-surfaces.md`, `docs/developer/generated/product-facts.md` ; notes de
version ; ROADMAP.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| recherche-semantique › La recherche dans les documents ne lit qu'une liste fermée de formats | Formats admis | D2, activité | 1.1, 1.2, 3.1 | `DocumentAdmissionTest`, `DocumentSearchServiceTest#eachScopeOpensItsFormatsOnly` |
| idem | Modèle configuré | D1 | 3.1, 3.3, 7.3 | `DocumentSearchServiceTest#theSearchCallsNoModelAndReadsNoIndex`, `DocumentSearchCompositionTest#aConfiguredProviderIsNeverCalled` |
| recherche-semantique › Un fichier au nom de secret est toujours refusé | les trois scénarios | D4, activité | 1.1, 1.2, 3.1 | `DocumentAdmissionTest`, `DocumentSearchServiceTest#aSecretNameIsNeverOpenedAndIsCounted`, `#theRefusalOfANameDoesNotDependOnTheLanguage` |
| recherche-semantique › Un fichier ignoré n'est jamais lu par la recherche dans les documents | les neuf scénarios | D3, D9, séquence | 2.1, 2.2, 3.1 | `GitProjectFileListingTest`, `DocumentSearchServiceTest#anIgnoreFileThatIsNotUtf8RefusesTheSearch`, `GitProjectFileListingTest#aRuleOfMinosThatNamesADirectorySetsItsContentAside`, `DocumentSearchCompositionTest`, `DocumentSearchServiceTest#aRefusedRepositoryRefusesTheSearchBeforeAnyFileIsOpened` ; le lien symbolique attend la CI Linux |
| recherche-semantique › La recherche dans les documents déclare une configuration Git non lue | Inclusion conditionnelle | D3 | 2.2, 3.1 | `GitProjectFileListingTest#aConditionalConfigurationIsDeclared`, `DocumentSearchServiceTest#aProjectOutsideGitSaysSo` |
| recherche-semantique › Un résultat de recherche dans les documents est situé et déclaré | les quatre scénarios | D5, classes | 3.1, 3.3 | `DocumentSectionsTest`, `DocumentSearchServiceTest#theFirstResultIsTheSectionThatAnswers`, `#aChangedFileIsReadAgainAndAnUnchangedOneIsNot`, `#aTextThatLooksLikeAnInstructionStaysInTheExcerpt` |
| recherche-semantique › La recherche dans les documents est bornée | les trois scénarios | D6 | 3.1 à 3.3 | `DocumentSearchServiceTest#tooManyDocumentsAreAnErrorAndNeverAPartialAnswer`, `#aFileThatIsNotUtf8IsCountedAndNeverShown`, `#theTwoSearchesShareOneCeilingAndAnswerTheSame`, `DocumentSearchCompositionTest#theDocumentsShareTheCacheOfTheHybridSearch`, `#theWeightOfACorpusBoundsTheHeapItRetains` |
| surfaces-publiques › Une recherche dans la documentation et la configuration est offerte sur demande | les quatre scénarios | D7, cas d'utilisation | 4.1, 4.2 | `DocumentSearchSurfacesTest#theThreeSurfacesReturnTheSameSections`, `MinosMcpSearchDocumentsTest#aMissingOrUnknownScopeIsAnArgumentErrorThatNamesBoth`, `#noOtherSearchReturnsAPage`, `#nothingIsWrittenInTheHomeNorInTheProject`, `IdeIntelligenceCommandTest#theScopeOfADocumentSearchIsRequiredAndNamed` |
| surfaces-publiques › Le MCP ne lit que les fichiers connus du snapshot actif | les scénarios repris, et Page trouvée par la recherche dans la documentation | D5 | 4.1 | tests existants de `minos_source`, et `MinosMcpSearchDocumentsTest#aPageFoundHereIsStillRefusedByTheSourceTool` |

## Questions ouvertes

Aucune.
