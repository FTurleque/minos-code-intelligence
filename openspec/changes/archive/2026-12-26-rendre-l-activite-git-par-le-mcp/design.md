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
| `message` est `RevCommit.getShortMessage()` : le premier paragraphe, ses lignes jointes par une espace ; le corps n'est pas lu | `minos-integration-git/src/main/java/com/minos/integration/git/GitIntelligenceService.java:164` |
| Le remote est déjà rendu sans identifiants, ou `null` | même fichier, `:445-464` |
| Avant ce changement, le contrôle du propriétaire crée un fichier témoin sous `MINOS_HOME`, une fois par processus, et refuse si la création échoue | `minos-integration-git/src/main/java/com/minos/integration/git/TrustedRepositoryOpening.java:167-198` |
| `minos-mcp` monte `MINOS_HOME` en lecture seule en Docker | `docker/compose-mcp.prod.yaml:28-56` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Le commentaire du garde affirme l'absence d'outil Git | `McpAuthorEmailGuardTest.java:25-26` | cible : un outil Git sans identité | Commentaire réécrit dans ce changement ; le garde reste et couvre l'outil |
| Une ligne d'identité sans ligne vide avant elle est repliée dans le sujet, donc dans `message` | `GitIntelligenceService.java:164` ; rouge : `"message":"fix the lexer Signed-off-by: Grace Test <grace@example.invalid>"` | exigence : aucune identité d'auteur | D5 |
| Un projet hors de tout dépôt suivrait la voie opaque | conception initiale, « Erreurs et reprise » | `surfaces-publiques` › « Tout outil MCP répond sur un répertoire de données qu'il ne peut pas écrire » : aucun outil n'y échoue en interne, projet sans dépôt compris (`MinosMcpWriteProtectedHomeTest`) | D6 |
| Sur un `MINOS_HOME` en lecture seule, l'outil refuse de répondre | `TrustedRepositoryOpening.java:167-198` | même exigence : « la même réponse que sur un répertoire inscriptible » | D7 |

## Exigences couvertes

- analyse-git › Le MCP rend l'activité Git sans identité d'auteur : D1, D2, D3.
- analyse-git › Le MCP retire du sujet d'un commit les adresses et les lignes d'identité : D5.
- analyse-git › Un dépôt que le MCP ne peut pas lire reçoit un refus sans cause : D6.
- analyse-git › Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible : D7.
- analyse-git › L'outil Git du MCP a les bornes de la commande et aucune option d'e-mail : D4.
- analyse-git › Le rendu partagé de l'activité Git laisse la sortie de la CLI inchangée : D1.

## Objectifs et non-objectifs

Objectif : donner à un agent l'activité récente d'un dépôt sans rien divulguer des personnes ni du poste. Non-objectif : un outil d'historique général (diff, blame, recherche de commit).

## Responsabilités et frontières des composants

- `minos-application` (package `output`) reçoit le rendu de l'activité Git (`GitActivityRenderer`), avec deux entrées :
  `render`, complet, et `renderWithoutIdentity`, sans identité ni chemin du dépôt ; `IdentityMask` nettoie les textes libres.
  `GitActivityLimits` porte les bornes et les défauts.
- `minos-cli` : `GitActivityCommand` garde l'analyse des options et délègue le rendu.
- `minos-mcp` : `MinosMcpBackend` gagne `gitActivity`, `MinosApplicationMcpBackend` appelle `ProjectGitQuery` et le rendu
  sans identité ; `McpToolSchemas` porte le schéma.
- `minos-integration-git` : `NewFileOwner` porte le fichier témoin, sorti de `TrustedRepositoryOpening`, et la voie sans
  écriture ; `ProcessAccount` demande le compte du processus au système. La comparaison reste dans
  `TrustedRepositoryOpening`.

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
existants), dépôt non lu (texte fixe avec référence, D6), échec imprévu (voie opaque avec référence). Compatibilité : additive.

## Persistance et intégrité

Non applicable.

## Transactions, concurrence et idempotence

Lecture seule du dépôt ; aucun verrou pris, aucun état gardé entre deux appels.

## Sécurité et isolation

- Le dépôt analysé n'est pas de confiance : l'ouverture passe par `TrustedRepositoryOpening`, comme pour la CLI (règle 5
  de `.claude/rules/securite.md`) ; aucun nouvel appel JGit n'est ajouté.
- Les messages de commit et les chemins sont des données hostiles : rendus en chaînes JSON échappées.
- Ni nom, ni e-mail, ni chemin absolu : retirés au rendu, pas masqués ; l'outil n'a aucune option pour les rétablir.
- Un texte libre reçoit `IdentityMask` (D5). Chaque motif lit une seule fois un texte sans borne de longueur : pas de
  relecture quadratique ni de récursion.
- Limite assumée : un nom écrit dans une phrase, un pseudonyme, une adresse déguisée ou un secret restent dans le sujet ;
  les chemins de fichiers ne sont pas filtrés, parce qu'ils désignent un fichier pour les autres outils.

## Erreurs et reprise

Projet sans dépôt Git, racine absente ou dépôt refusé par le contrôle du propriétaire : un texte fixe, commun à ces causes, et la référence de trace (D6). Tout autre échec suit la voie opaque existante.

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
| Composants | flowchart (composants) | Où vit le rendu, et qui l'appelle ? | Surfaces et contrats, Analyse Git | les six exigences | `docs/architecture/diagrams/capacites/analyse-git.md` |
| Séquence nominale et refus | sequenceDiagram (UML) | Qu'est-ce qui est retiré avant la réponse ? | Surfaces et contrats | analyse-git › Le MCP rend l'activité Git sans identité d'auteur | même dossier |
| Activité ou décision | flowchart (activité) | Non applicable : aucune décision à l'exécution hors le contrôle des bornes, montré par la séquence |  |  |  |
| Domaine | classDiagram (UML) | Non applicable : aucun type de domaine nouveau |  |  |  |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie |  |  |  |
| Persistance | erDiagram (entité-relation) | Non applicable : aucune écriture ni format |  |  |  |
| Packages | flowchart (packages) | Non applicable : aucune dépendance de module ajoutée |  |  |  |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : un seul cas, montré par la séquence |  |  |  |
| Déploiement | flowchart (déploiement) | Non applicable : même processus ; le montage en lecture seule de Docker est traité par D7 |  |  |  |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau |  |  |  |

### Où vit le rendu, et qui l'appelle ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : les six exigences du delta

```mermaid
flowchart TB
  subgraph surfaces["Surfaces et contrats"]
    cli["minos-cli : GitActivityCommand"]
    mcp["minos-mcp : minos_git_activity (cible)"]
  end
  subgraph application["minos-application"]
    render["output : GitActivityRenderer, IdentityMask (cible)"]
    query["ProjectGitQuery"]
  end
  subgraph git["Analyse Git : minos-integration-git"]
    service["GitIntelligenceService"]
    trust["TrustedRepositoryOpening"]
    owner["NewFileOwner, ProcessAccount (cible)"]
  end
  cli --> query
  cli -.->|"cible : délègue"| render
  mcp -.->|"cible"| query
  mcp -.->|"cible : sans identité"| render
  query --> service
  service --> trust
  trust -.->|"cible : propriétaire attendu"| owner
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
    B->>G: analyze (sans demander les adresses)
    alt pas de dépôt, propriétaire non confirmé ou lecture en échec
      G-->>B: IOException ou IllegalArgumentException
      B-->>T: GitActivityUnreadable
      T-->>A: refus au texte fixe et référence
    else rapport
      G-->>B: dépôt, commits, fichiers, zones
      B->>R: rendre sans identité ni chemin
      R-->>B: JSON sans authorName, authorEmail, workTree, textes libres masqués
      B-->>T: JSON
      T-->>A: résultat d'outil
    end
  end
```

La requête au port ne demande jamais les e-mails : le rendu retire en plus le nom et le chemin.

## Décisions

### D1 — Le rendu passe dans `minos-application`

[Proposition] C'est le seul module commun aux deux surfaces. Écarté : recopier le rendu dans `minos-mcp`, que
l'exigence « La CLI ne recopie pas à l'identique un résumé applicatif » de `surfaces-publiques` interdit dans l'esprit.

### D2 — Ni nom ni e-mail

[Décision — confirmée par le propriétaire, `decisions` de la campagne] Le MCP envoie ses réponses à un modèle tiers ; le nom d'une personne n'aide
pas à comprendre le code. `uniqueAuthorCount` garde l'information utile.

### D3 — Retrait au rendu, pas masquage

[Décision de conception] Une clé absente ne peut pas être prise pour une valeur ; le garde vérifie l'absence des clés.

### D4 — Mêmes bornes que la commande, lues au même endroit

[Proposition] Les bornes deviennent des constantes partagées par la CLI et le schéma MCP, pour ne pas diverger.

### D5 — Une règle de forme pour les textes libres, dans le rendu du MCP seulement

[Décision de conception] Le sujet est coupé à la première étiquette d'identité, parce que Git a joint les lignes et que la
fin de la ligne d'identité n'est plus connue. Un mot qui contient une adresse est masqué ; une référence de version
(`nom@1.2.3`) ne l'est pas, une référence `nom@latest` l'est : le doute masque. Le marqueur est celui de la CLI,
`[masked]`. Écarté : ne plus rendre `message`, qui ôte à l'outil l'essentiel de son intérêt ; comparer aux auteurs
connus, qui demanderait les adresses au port et laisserait passer les co-auteurs ; chercher les noms propres, sans critère
sûr.

### D6 — Un refus nommé, sans sa cause

[Décision de conception] `IOException` et `IllegalArgumentException` sont les deux types par lesquels l'adaptateur refuse
un dépôt. Leurs messages nomment un répertoire ou deux comptes du poste : le client reçoit un texte fixe et la référence,
comme pour un registre illisible. La CLI donne la cause.

### D7 — Le compte du processus remplace le fichier témoin quand il est impossible

[Décision — demandée par le pilote de la campagne] ARCH-0017 veut un serveur qui répond sur un répertoire de données monté
en lecture seule. Le fichier témoin reste la première voie et garde sa décision. Si sa création échoue, et dans ce cas
seulement, le compte est demandé au système : propriétaire de `/proc/self` sous Linux, utilisateur du jeton
(`com.sun.security.auth.module.NTSystem`) sous Windows. Rien n'est écrit, aucun processus n'est lancé, `user.name` n'est pas
lu. Le nom rendu par le jeton, qualifié par son domaine, est retraduit par le système en un principal, et la comparaison
porte sur les SID. Cette réponse n'est pas mémorisée : un échec passager ne devient pas une identité.

L'exigence de référence vise « celui que le système attribue aux fichiers que le processus MINOS crée ». Sous Windows, ce
n'est l'utilisateur du jeton que pour un processus non élevé : élevé, le système attribue d'ordinaire ses fichiers au groupe
Administrateurs. Java ne lit ni le propriétaire par défaut du jeton ni un principal à partir d'un SID. Un jeton qui porte ce
groupe avec un niveau d'intégrité élevé, absent ou illisible est donc refusé. Prendre l'utilisateur aurait accepté un dépôt
que le fichier témoin refuse. SEC-0083 (« refuse en cas de doute ») est respecté.

Le module `jdk.security.auth` entre dans le runtime Windows par `jdeps`, qui calcule la liste passée à `jpackage`. Sous Linux
la classe n'est pas chargée. Écarté : créer le témoin dans le répertoire temporaire, qui est partagé et que l'exigence
interdit ; lancer `whoami` ou `icacls` (ARCH-0017).

## Qualification des capacités

Qualifiée sur les deux systèmes pour un dépôt local dont l'utilisateur est propriétaire. Non supportée : dépôt d'un autre propriétaire (refusé par l'ouverture de confiance, comportement existant) ; processus Windows élevé dont le répertoire de données est en lecture seule (D7). En Docker, le répertoire en lecture seule n'empêche plus la réponse, mais un dépôt monté qui n'appartient pas au compte du conteneur (10001) reste refusé ; ce cas n'a pas été exécuté dans l'image.

## Risques et compromis

- [Risque] Un message de commit contient une donnée personnelle → limite écrite dans `docs/user/mcp.md`.
- [Risque] Le déplacement du rendu change un octet de la sortie CLI → golden comparé avant et après (tâche 1.1).

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-cli,minos-mcp,minos-app -am test` ; `python scripts/architecture/check-module-boundaries.py` ; `python .claude/scripts/run_gates.py`. `archgate check` n'est pas dans la CI : voir « Résultat des contrôles ».

### Résultat des contrôles

- Rouge : sept scénarios de `McpGitActivityTest` en échec, l'outil étant absent du catalogue ; puis, l'outil présent sans
  `IdentityMask`, deux échecs qui montrent « Grace Test » et `ada@example.invalid` dans la réponse.
- Rouge de D7 : `MinosMcpWriteProtectedHomeTest#theGitActivityIsReadOnAWriteProtectedHome` en échec, avec le refus
  « cannot be read » alors que le dépôt appartient au compte. `jdeps` sur les classes du module rend
  `java.base,jdk.security.auth`.
- `archgate check` : 14 règles sur 14, aucun avertissement de règle. La règle `mcp-exposes-no-author-email` de DATA-0019
  passe : `minos-mcp/src/main` ne nomme pas l'adresse d'auteur. Elle ne voit pas une adresse écrite dans un texte libre :
  ce cas est tenu par les tests.
- Revue de sécurité (dépôts analysés, sorties) : aucune ouverture JGit ni aucun processus ajouté ; le refus ne porte ni
  chemin ni compte ; motifs relus en une passe sur 2 millions de caractères hostiles (`IdentityMaskTest`). Restes assumés :
  `repositoryId` d'un dépôt sans remote est l'empreinte de son chemin absolu, comme en CLI ; l'historique porte sur le dépôt
  entier, même au-dessus de la racine du projet.

## Documentation durable à mettre à jour

`docs/user/mcp.md` (catalogue, limite assumée), `docs/user/cli.md` et `docs/user/README.md` (nombre de tools), `docs/developer/public-surfaces.md`, `docs/developer/multi-repo-git.md`, `docs/developer/generated/product-facts.md` (généré), dossier `analyse-git.md` et son index, vue V6 de `surfaces-publiques.md`, `docs/user/release-notes/unreleased.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| analyse-git › Le MCP rend l'activité Git sans identité d'auteur | Commit d'un auteur connu ; Nombre d'auteurs conservé ; Aucun chemin absolu | D2, D3, séquence | 2.1, 2.2 | `McpGitActivityTest#aCommitIsRenderedWithoutItsAuthorNorThePathOfTheWorkTree`, `McpGitActivityTest#theNumberOfDistinctAuthorsIsKept`, `MinosMcpGitActivityTest#theAnswerHasNoAuthorAndNoPathOfTheMachine`, `GitActivityRendererTest#theOtherFormHasNoIdentityKeyAndMasksTheFreeTexts` |
| idem | Remote local non divulgué ; Garde des e-mails toujours tenu | « Sécurité et isolation » | 2.1, 2.2, 2.3 | `McpGitActivityTest#theCredentialsOfARemoteAndALocalRemoteAreNotDisclosed`, `McpAuthorEmailGuardTest#noToolOfTheCatalogueRendersTheAuthorEmailOfAProject` |
| analyse-git › Le MCP retire du sujet d'un commit les adresses et les lignes d'identité | les cinq scénarios | D5 | 2.1, 2.2 | `McpGitActivityTest#anIdentityLineOrAnAddressOfAMessageIsNotRendered`, `McpGitActivityTest#anAddressInTheBranchNameIsNotRendered`, `McpGitActivityTest#theCredentialsOfARemoteAndALocalRemoteAreNotDisclosed`, `IdentityMaskTest` |
| analyse-git › Un dépôt que le MCP ne peut pas lire reçoit un refus sans cause | les trois scénarios | D6, séquence | 2.1, 2.2 | `McpGitActivityTest#aProjectOutsideAnyRepositoryIsRefusedWithoutItsPath`, `MinosMcpGitActivityTest#aRepositoryThatIsNotReadGetsOneAnswerWithoutTheReason`, `MinosMcpGitActivityTest#anUnexpectedFailureStaysOpaque` |
| analyse-git › Le propriétaire attendu d'un dépôt se lit sans écrire quand le fichier témoin est impossible | les quatre scénarios | D7 | 2.5, 2.6 | `MinosMcpWriteProtectedHomeTest#theGitActivityIsReadOnAWriteProtectedHome`, `NewFileOwnerTest`, `ProcessAccountTest` |
| analyse-git › L'outil Git du MCP a les bornes de la commande et aucune option d'e-mail | les trois scénarios | D4 | 2.1, 2.2 | `MinosMcpGitActivityTest#eachBoundIsInclusiveAndTheNextValueIsAnArgumentError`, `MinosMcpGitActivityTest#theSchemaPublishesTheBoundsAndNoArgumentAboutAuthors`, `MinosMcpGitActivityTest#askingForTheAddressesIsRefused`, `McpGitActivityTest#theDefaultsAreThoseOfTheCommand` |
| analyse-git › Le rendu partagé de l'activité Git laisse la sortie de la CLI inchangée | Sortie JSON caractérisée ; E-mail masqué par défaut en CLI | D1, composants | 1.1, 1.2 | `GitActivityCommandTest#theCompleteOutputIsRenderedAsItAlwaysWas`, `A2SurfaceCharacterizationTest#cliGitActivityOutputsAreUnchanged` et `cli-git.golden`, inchangés après le déplacement |

Les tests vivent dans `minos-integration-git` (`NewFileOwnerTest`, `ProcessAccountTest`), `minos-application` (`IdentityMaskTest`, `GitActivityRendererTest`), `minos-cli`
(`GitActivityCommandTest`), `minos-mcp` (`MinosMcpGitActivityTest`, `MinosMcpToolsTest`, `MinosMcpWriteProtectedHomeTest`)
et `minos-app` (`McpGitActivityTest`, `McpAuthorEmailGuardTest`, `cli-git.golden`, `mcp-all-tools.golden`).

## Questions ouvertes

Aucune.
