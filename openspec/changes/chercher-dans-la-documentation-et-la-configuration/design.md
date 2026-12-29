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

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| « Ignoré par Git » demande plus que ce que MINOS lit | décision du propriétaire du 28 décembre 2026 | `ProjectIgnoreRules#load` | Les règles Git complètes, lues par JGit, pour cette recherche seulement |

## Exigences couvertes

- recherche-semantique › La recherche dans les documents ne lit qu'une liste fermée de formats : D1, D2.
- recherche-semantique › Un fichier ignoré n'est jamais lu par la recherche dans les documents : D3.
- recherche-semantique › Un fichier au nom de secret est toujours refusé : D4.
- recherche-semantique › Un résultat de recherche dans les documents est situé et déclaré : D5.
- recherche-semantique › La recherche dans les documents est bornée : D6.
- surfaces-publiques › Une recherche dans la documentation et la configuration est offerte sur demande : D7.
- surfaces-publiques › Le MCP ne lit que les fichiers connus du snapshot actif : D5.

## Objectifs et non-objectifs

Objectif : trouver la bonne page ou le bon réglage, sans exposer ce qui est privé. Non-objectif : comprendre la
configuration, ou la relier au code.

## Responsabilités et frontières des composants

- `ProjectFileListing` (nouveau port, `com.minos.git`, `minos-engine`) : fichiers d'un projet que Git n'ignore pas, ou « hors de Git ».
- `GitProjectFileListing` (`minos-integration-git`) : implémentation JGit, par `TrustedRepositoryOpening`.
- `DocumentAdmission` (`com.minos.source`, `minos-engine`) : formats par portée et noms de secrets ; fonction pure sur un chemin relatif.
- `DocumentSearchService` (`com.minos.application.semantic`) : parcours, admission, découpage, cache, classement. Il doit vivre à côté de `LexicalCorpus`, qui n'est pas public.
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
elle diffère, il est reconstruit. Le cache est celui du corpus hybride, extrait de son service ; la clé porte le projet et le genre de corpus. Une construction par projet et par portée à la fois, comme pour le corpus hybride. Une
modification qui garde taille et date n'est pas vue : limite acceptée, identique à celle d'un outil de construction.

## Sécurité et isolation

- **Dépôt hostile** : les règles Git viennent d'un dépôt non fiable. JGit les interprète après l'ouverture de confiance ; aucun filtre n'est exécuté, car aucun contenu ne passe par l'index Git.
- **Fermé par défaut** : un doute écarte le fichier ou refuse la recherche. Un `.gitignore` que JGit ne sait pas lire refuse la recherche.
- **Ordre** : règles de Git, règles de MINOS, format, nom de secret, puis ouverture confinée sans suivre de lien. Le nom suffit à refuser : aucun octet n'est lu.
- **Consentement** : un agent qui a accès au serveur peut lire tout fichier admis. C'est plus large que `minos_source`. Le guide utilisateur le dit, avec le moyen d'écarter un fichier : `.minosignore`.
- **Contenu non fiable** : le texte rendu est une donnée ; la description de l'outil le dit.
- **Sorties** : chemins relatifs seulement ; le compte des fichiers écartés, jamais leurs noms.

## Erreurs et reprise

Portée ou requête invalide : erreur d'usage. Racine absente, dépôt refusé, budget dépassé : erreur sans chemin absolu, sans
résultat partiel. Relancer suffit après correction.

## Observabilité

Compteurs et limitations dans la réponse ; `latencyMillis` n'est pas ajouté, pour garder une réponse déterministe.

## Performance et mesure

Chaque requête parcourt l'arbre pour relever tailles et dates, puis lit le corpus en mémoire. La durée est mesurée sur MINOS
par la tâche 5.1, à froid et à chaud, et consignée sans seuil : aucune source n'en fixe un. La pertinence n'est pas mesurée,
faute de corpus annoté pour ces fichiers ; elle reste nommée dans la feuille de route.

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
    lecteur["LocalSourceReader"]
  end
  subgraph moteur["minos-engine"]
    admission["DocumentAdmission (cible)"]
    regles["ProjectIgnoreRules"]
    port["ProjectFileListing (cible)"]
  end
  subgraph git["minos-integration-git"]
    adaptateur["GitProjectFileListing (cible)"]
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
  adaptateur -.->|"implémente"| port
  adaptateur -.-> confiance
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
  participant L as LocalSourceReader
  A->>S: projet, requête, portée
  S->>G: fichiers non ignorés par Git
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
    +list(Path projectRoot, SourceBudgetPolicy budget) FileListing
  }
  class FileListing {
    <<record>>
    +boolean gitRulesApplied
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
  class DocumentSearchService
  DocumentSearchService --> ProjectFileListing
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

### D4 — Liste des noms de secrets

[Décision] Les noms de secrets sont toujours refusés. [Proposition] La liste, comparée en `Locale.ROOT` à chaque composant du
chemin : commence par `.env` ; contient `secret`, `password`, `passwd`, `credential`, `token`, `apikey`, `api-key`,
`api_key`, `private-key`, `private_key` ; égale `.npmrc`, `.pypirc`, `settings.xml`, `settings-security.xml`. Elle refuse
trop plutôt que pas assez : une page nommée `stockage-prive-et-secrets.md` est écartée. Le compte rendu à l'appelant évite
que cette absence passe pour une réponse.

### D5 — Le résultat porte son extrait

[Proposition] `minos_source` ne lit pas ces fichiers, et son contrat ne s'élargit pas : ce serait ouvrir tout fichier admis,
au lieu des sections trouvées. Une section Markdown va d'un titre au suivant ; les autres formats se coupent par blocs de
lignes. Un extrait suit la borne des extraits de code, 768 tokens ; une section plus longue donne plusieurs blocs.

### D6 — Les budgets existants, aucun nouveau

[Existant vérifié] `SourceBudgetPolicy.DEFAULT` pour le parcours, `SemanticIndexBudget.DEFAULT` pour les documents et leur
contenu, la part `HYBRID_CORPUS` pour le cache. Les deux corpus partagent une seule instance de cache : deux caches de même part
doubleraient le plafond.

[Existant vérifié] `LocalSourceReader` décode avec remplacement des octets invalides. [Proposition] Cette recherche décode
strictement et compte le fichier refusé ; le lecteur existant garde son comportement pour `minos_source`.

### D7 — Un outil nouveau plutôt qu'un argument

[Proposition] Ajouter une portée à `minos_search_code` ou à `minos_hybrid_search` mêlerait des résultats sans symbole à des
contrats qui en promettent un.

### D8 — Recherche d'une solution existante

[Existant vérifié] JGit, déjà déclaré, évalue les règles d'exclusion ; `LexicalCorpus` classe des textes. Aucune dépendance
ajoutée : pas d'analyseur Markdown, un titre et un bloc de code se reconnaissent ligne par ligne.

## Qualification des capacités

Recherche dans la documentation et recherche dans la configuration : **partielles**, pertinence non mesurée. Aucune des deux n'a de signal sémantique, et la réponse le dit.

## Risques et compromis

- [Risque] Un secret dans un fichier au nom ordinaire est rendu à l'agent → limitation dans chaque réponse, guide, `.minosignore`.
- [Risque] Le parcours de chaque requête est lent sur un grand dépôt → mesuré ; la portée exclut les répertoires ignorés avant d'y entrer.
- [Compromis] Une question sans mot commun avec la page ne la trouve pas.

## Vérification

`./mvnw -B -ntp -pl minos-engine,minos-integration-git,minos-application,minos-bootstrap,minos-mcp,minos-cli,minos-api,minos-app -am test`
sous Windows, puis sous WSL si possible, et sous Linux par la CI après le push ; gates cités dans la proposition ; relecture par l'agent
`minos-security-reviewer`.

## Documentation durable à mettre à jour

Dossiers `recherche-semantique.md` et `surfaces-publiques.md` ; `docs/user/README.md`, `docs/user/mcp.md`, `docs/user/cli.md`,
`docs/user/java-api.md`, `docs/developer/public-surfaces.md`, `docs/developer/generated/product-facts.md` ; notes de
version ; ROADMAP.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| recherche-semantique › La recherche dans les documents ne lit qu'une liste fermée de formats | Formats admis | D2, activité | 1.1, 1.2, 3.1 | à écrire |
| idem | Modèle configuré | D1 | 3.1, 3.3 | à écrire |
| recherche-semantique › Un fichier au nom de secret est toujours refusé | les trois scénarios | D4, activité | 1.1, 1.2, 3.1 | à écrire |
| recherche-semantique › Un fichier ignoré n'est jamais lu par la recherche dans les documents | les sept scénarios | D3, séquence | 2.1, 2.2, 3.1 | à écrire |
| recherche-semantique › Un résultat de recherche dans les documents est situé et déclaré | les quatre scénarios | D5, classes | 3.1, 3.3 | à écrire |
| recherche-semantique › La recherche dans les documents est bornée | les trois scénarios | D6 | 3.1 à 3.3 | à écrire |
| surfaces-publiques › Une recherche dans la documentation et la configuration est offerte sur demande | les quatre scénarios | D7, cas d'utilisation | 4.1, 4.2 | à écrire |
| surfaces-publiques › Le MCP ne lit que les fichiers connus du snapshot actif | les scénarios repris, et Page trouvée par la recherche dans la documentation | D5 | 4.1 | tests existants de `minos_source`, et un à écrire |

## Questions ouvertes

Aucune.
