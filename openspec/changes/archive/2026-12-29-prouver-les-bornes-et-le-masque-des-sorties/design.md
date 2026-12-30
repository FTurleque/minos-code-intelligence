**Profil :** complet — le code de production ne change pas, mais des tests exécutables sont ajoutés.

## Contexte

Motivation : `proposal.md` (Why). Parties touchées : Surfaces et contrats, Git et indexation distante, Intelligence de code. Seuls des tests, trois specs et deux pages utilisateur changent.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`, par lecture. Les mutants de l'audit n'ont pas été rejoués.

| Fait | Preuve |
|---|---|
| La coupe à 1 000 chemins est déclarée par une seule condition | `minos-application/src/main/java/com/minos/application/SnapshotFreshnessService.java:196` |
| `ChangedFiles.complete()` compte les fichiers modifiés et supprimés | même fichier, `:130-131` |
| Un changement d'empreinte de build seul ne se déclare pas | même fichier, `:192-193` |
| Les tests s'arrêtent à 1 000 changements et ne dépassent la borne que par des ajouts | `minos-application/src/test/java/com/minos/application/SnapshotFreshnessServiceTest.java:117`, `:300`, `:332` |
| `ProjectChangeSet` refuse un `projectChanged` contraire aux empreintes | `minos-engine/src/main/java/com/minos/incremental/ProjectChangeSet.java:37-43` |
| Six étiquettes exactes, plus tout mot finissant par `-by` | `minos-application/src/main/java/com/minos/output/IdentityMask.java:21`, `:41` |
| Le test n'exerce que `-by`, `by`, `Cc` et `Author` | `minos-application/src/test/java/com/minos/output/IdentityMaskTest.java:16-22` |
| Une arête n'est comptée que si ses deux modules sont du même cycle ; cinq preuves au plus | `minos-application/src/main/java/com/minos/architecture/ArchitectureRuleChecker.java:82`, `:94` |
| Le cas des deux cycles reliés n'affirme que les modules | `minos-application/src/test/java/com/minos/architecture/ArchitectureRuleCheckerTest.java:104` |
| `fullFile` exige une lecture non coupée | `minos-application/src/main/java/com/minos/context/LocalSourceReader.java:153` |
| La ligne unique coupée est lue par un test qui n'affirme pas `fullFile` | `minos-mcp/src/test/java/com/minos/mcp/MinosMcpSourceTest.java:90` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| `Co-author` est masqué mais non exigé | `IdentityMask.java:21` | spec `analyse-git` et `docs/user/mcp.md:633` | L'ajouter aux deux |
| `fullFile`, décompte et borne de preuves rendus sans exigence | code et `docs/user/architecture-graph.md:234` | specs `surfaces-publiques` et `program-graph-et-architecture` | Les ajouter |
| L'exigence parle de « l'empreinte courante de l'arbre », empreinte de build comprise à la lecture | spec `surfaces-publiques` | `SnapshotFreshnessService.java:192-193` : une empreinte de build seule ne compte pas | Écrire « l'empreinte des fichiers de l'arbre » |
| L'audit annonce `truncated` faux dans `change-impact` après plus de 1 000 suppressions | constat AUD-TST-26 | `minos-application/src/main/java/com/minos/impact/ChangeImpactService.java:101` : au-delà de 500 fichiers, la coupe est déclarée de toute façon | Tenir la règle au niveau du service (D2), sans exigence nouvelle |

## Exigences couvertes

- surfaces-publiques › Le MCP dit si les sources ont changé depuis l'indexation : D1, D2.
- surfaces-publiques › Le MCP rend une plage bornée d'une source du snapshot actif : D1.
- analyse-git › Le MCP retire du sujet d'un commit les adresses et les lignes d'identité : D1, D3.
- program-graph-et-architecture › Un cycle entre modules est rapporté quand la règle le demande : D1.

## Objectifs et non-objectifs

Objectif : chaque règle citée a un test qui rougit quand on la retire. Non-objectif : changer une règle, ou viser un score de mutation.

## Responsabilités et frontières des composants

Les tests vivent dans le module de la classe qu'ils tiennent (`minos-application`) ; `minos-mcp` complète son cas existant sur la sortie de `minos_source`. Aucune dépendance ne change (ARCH-0068).

## Modèle de domaine et invariants

Non applicable : aucun type modifié.

## Traitements et interactions

Voir la séquence : où chaque règle agit entre l'appel et la réponse.

## États et transitions

Non applicable : aucun état ajouté.

## Contrats d'interface

Sorties inchangées, à l'octet. Les specs décrivent des champs déjà rendus : `fullFile`, `dependencyCount`, `sampleDependencyIds`.

## Persistance et intégrité

Non applicable : aucune écriture.

## Transactions, concurrence et idempotence

Non applicable : fonctions pures ou lectures.

## Sécurité et isolation

Le masque retire d'un texte non fiable le nom d'un contributeur. Le cas ajouté couvre un nom sans adresse, que le masque des adresses ne rattraperait pas.

## Erreurs et reprise

Non applicable : aucun refus ajouté.

## Observabilité

Non applicable : aucun journal.

## Performance et mesure

Arbres synthétiques de 1 001 entrées en mémoire, comme `treeOfLongPaths` ; aucun fichier créé sur le disque.

## Compatibilité, migration et retour arrière

Aucune.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quelle classe porte chaque règle, et quel test la tient ? | Surfaces et contrats, Git et indexation distante, Intelligence de code | les quatre exigences modifiées | aucune : vue propre au changement ; les preuves vont dans la traçabilité des trois dossiers |
| Séquence nominale et refus | sequenceDiagram (UML) | Où la coupe d'une liste de changements est-elle déclarée ? | Surfaces et contrats | surfaces-publiques › Le MCP dit si les sources ont changé depuis l'indexation | `docs/architecture/diagrams/capacites/surfaces-publiques.md`, vue « Quand l'arbre est-il lu, et quand le résultat est-il réutilisé ? » |
| Activité ou décision | flowchart (activité) | Quelle dépendance entre modules compte dans un cycle ? | Intelligence de code | program-graph-et-architecture › Un cycle entre modules est rapporté quand la règle le demande | `docs/architecture/diagrams/capacites/program-graph-et-architecture.md`, nouvelle vue |
| Domaine | classDiagram (UML) | Non applicable : aucun type public, port ni record n'est ajouté ou modifié | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun cycle de vie ne change | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format ni schéma n'est touché | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance entre modules ou packages ne change | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande, opération ni outil MCP n'est ajouté | | | |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus, conteneur ni port réseau | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | | | |

### Quelle classe porte chaque règle, et quel test la tient ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant (traits pleins) et cas ajoutés (pointillés) · Exigences : les quatre exigences modifiées

```mermaid
flowchart LR
  subgraph app["minos-application"]
    fresh["SnapshotFreshnessService"]
    mask["IdentityMask"]
    rules["ArchitectureRuleChecker"]
    reader["LocalSourceReader"]
  end
  mcp["MinosMcpTools (minos-mcp)"] --> fresh
  mcp --> mask
  mcp --> reader
  cli["ArchitectureCheckCommand (minos-cli)"] --> rules
  t1["SnapshotFreshnessServiceTest"] -.->|"coupe, suppressions, empreinte de build"| fresh
  t2["IdentityMaskTest"] -.->|"From, Co-author, Committer"| mask
  t3["ArchitectureRuleCheckerTest"] -.->|"décompte, cinq preuves"| rules
  t4["ProjectQueryServiceIndexedSourceTest"] -.->|"fullFile"| reader
  t5["MinosMcpSourceTest"] -.->|"fullFile"| mcp
```

Les flèches vers les classes sont simplifiées : les services intermédiaires (`ProjectQueryService`, `GitActivityRenderer`) ne portent aucune des règles visées.

### Où la coupe d'une liste de changements est-elle déclarée ?

Type : sequenceDiagram (UML, séquence) · Portée : existant · Exigences : surfaces-publiques › Le MCP dit si les sources ont changé depuis l'indexation

```mermaid
sequenceDiagram
  participant C as Client MCP
  participant S as SnapshotFreshnessService
  participant F as ProjectFingerprintService
  C->>S: freshness(projet, limit)
  alt snapshot, référence ou racine absents
    S-->>C: UNKNOWN et sa raison
  else comparaison possible
    S->>F: compare(référence, arbre courant)
    F-->>S: ProjectChangeSet
    S->>S: garder 1000 chemins, truncated si plus de 1000 changements
    S->>S: buildDefinitionChanged seulement si un fichier a changé
    opt plus de chemins gardés que limit
      S->>S: couper à limit, truncated à vrai
    end
    S-->>C: compteurs complets, chemins, truncated
  end
```

À `limit` égal à 1000, la seconde coupe ne joue pas : seule la première condition déclare la liste incomplète. C'est elle qu'aucun test ne tenait.

### Quelle dépendance entre modules compte dans un cycle ?

Type : flowchart (activité, adaptation UML) · Portée : existant · Exigences : program-graph-et-architecture › Un cycle entre modules est rapporté quand la règle le demande

```mermaid
flowchart TB
  e["dépendance de la source vers la cible"] --> s{"source dans un cycle ?"}
  s -->|"non"| n["non comptée"]
  s -->|"oui"| m{"cible dans le même cycle ?"}
  m -->|"non, autre cycle compris"| n
  m -->|"oui"| c["ajoutée à dependencyCount"]
  c --> p{"moins de cinq preuves gardées ?"}
  p -->|"oui"| g["un identifiant dans sampleDependencyIds"]
  p -->|"non"| f["comptée sans preuve"]
```

## Décisions

### D1 — Écrire dans les specs ce que les tests vont tenir

[Décision de conception] Une règle sans exigence peut disparaître sans contredire personne. Écarté : ajouter les tests seuls.

### D2 — Tenir les suppressions au niveau du service

[Décision de conception] Le cas de 1 001 fichiers supprimés affirme `ChangedFiles.complete()` dans `SnapshotFreshnessServiceTest`. La sortie de `change-impact` n'en dépend pas (borne de 500), donc aucune exigence n'est ajoutée à `tests-lies-et-impact`.

### D3 — Un cas par étiquette

[Décision de conception] Le test paramétré reçoit une ligne par étiquette, avec un nom sans adresse : une adresse serait masquée par l'autre règle et cacherait la perte de l'étiquette.

### D4 — Le rouge vient d'une mutation

[Décision de conception] Le code est juste : chaque cas est vu rouge sur sa mutation locale, jamais commitée. La mutation et la sortie rouge sont consignées ici.

## Qualification des capacités

Inchangée : capacités existantes, qualifiées sur les deux systèmes.

## Risques et compromis

Une mutation oubliée dans l'arbre : `git status -- '*/src/main/*'` doit être vide avant tout commit.

## Vérification

`./mvnw -B -ntp -pl minos-application,minos-mcp -am test`, puis les gates cités par la proposition.

### Mutations vues rouges

Relevé le 2026-12-29 sur la base `2ec445117`, Windows, Java 21 : chaque mutation est appliquée seule dans sa classe, les cinq
classes de test sont lancées, puis la source est restaurée. Une même exécution porte au plus une mutation par classe.

| Constat | Mutation locale | Test rouge | Sortie |
|---|---|---|---|
| AUD-TST-26 | `SnapshotFreshnessService` : `changedFileCount() > MAX_CHANGED_FILES` remplacé par `false` | `aListCutAtTheLargestLimitIsDeclared` | attendu `true`, obtenu `false` |
| AUD-TST-26 | même classe : `removedCount()` retiré de `complete` | `theRemovedFilesBeyondTheBoundAreDeclared` | attendu `false`, obtenu `true` |
| AUD-TST-26 | même classe : `projectChanged() &&` retiré | `anotherBuildHashWithoutAChangedFileIsFresh` | `buildDefinitionChanged` attendu `false`, obtenu `true` |
| AUD-TST-28 | `LocalSourceReader` : `&& !lines.truncated()` retiré | `aSingleLineIsTheFullFileOnlyWhenItIsNotCut` ; `MinosMcpSourceTest#theDefaultBudgetAndTheAcceptedBoundsApply` | attendu `false`, obtenu `true` ; `"fullFile":false` absent |
| AUD-TST-27 | `IdentityMask` : chacune des six étiquettes retirée tour à tour | `aSubjectIsCutAtItsFirstIdentityLine`, ligne de l'étiquette | attendu `fix [masked]`, obtenu le sujet inchangé, les six fois |
| AUD-TST-27 | même classe : deux-points rendu facultatif après l'étiquette | `aTextWithoutIdentityFormIsUnchanged` | attendu le sujet inchangé, obtenu `restore the [masked]` (rejoué à la relecture) |
| AUD-TST-28 | `ArchitectureRuleChecker` : cible acceptée dans un cycle quelconque | `eachStronglyConnectedComponentIsOneViolation` | décompte attendu 4, obtenu 5, avec la dépendance de `c` vers `x` |
| AUD-TST-28 | même classe : `.limit(CYCLE_SAMPLE_LIMIT)` retiré | `theProofsOfALongCycleAreBoundedAndItsCountIsNot` | 5 preuves attendues, 6 obtenues |

Statut proposé pour AUD-TST-26, AUD-TST-27 et AUD-TST-28 : corrigés par ce changement ; le suivi de l'audit n'est pas modifié ici.

### Résultat des modules

`./mvnw -B -ntp -pl minos-application,minos-mcp -am test`, le 2026-12-29 sous Windows : succès, 4 937 tests, aucun échec,
395 sautés. `minos-application` : 905 tests, 2 sautés ; `minos-mcp` : 151, aucun sauté. Aucun test sauté n'appartient aux cinq
classes modifiées ; les autres demandent surtout Linux ou un serveur PostgreSQL, et restent à la CI.

## Documentation durable à mettre à jour

`docs/user/mcp.md` (étiquettes), `docs/user/cli.md` (borne de cinq preuves), les trois dossiers de capacité et leur index
(`docs/architecture/diagrams/capacites/README.md`, nombre de diagrammes). Tous sont faits ; reste pour l'archivage : la
fusion des trois specs, dont la section « Documentation liée » doit être conservée.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| surfaces-publiques › Le MCP dit si les sources ont changé depuis l'indexation | Liste coupée au maximum de l'outil | D1, séquence | 1.1 | `SnapshotFreshnessServiceTest#aListCutAtTheLargestLimitIsDeclared` ; D2 : `#theRemovedFilesBeyondTheBoundAreDeclared` |
| même exigence | Empreinte de build différente sans fichier changé | D1, séquence | 1.1 | `SnapshotFreshnessServiceTest#anotherBuildHashWithoutAChangedFileIsFresh` |
| surfaces-publiques › Le MCP rend une plage bornée d'une source du snapshot actif | Ligne unique plus longue que le budget | D1 | 1.2 | `ProjectQueryServiceIndexedSourceTest#aSingleLineIsTheFullFileOnlyWhenItIsNotCut`, `MinosMcpSourceTest#theDefaultBudgetAndTheAcceptedBoundsApply` |
| analyse-git › Le MCP retire du sujet d'un commit les adresses et les lignes d'identité | Chaque étiquette d'identité, sans adresse ; Mot d'étiquette sans deux-points | D3 | 2.1 | `IdentityMaskTest#aSubjectIsCutAtItsFirstIdentityLine`, `#aTextWithoutIdentityFormIsUnchanged` |
| program-graph-et-architecture › Un cycle entre modules est rapporté quand la règle le demande | Deux cycles reliés ; Preuves d'un long cycle | D1, activité | 3.1 | `ArchitectureRuleCheckerTest#eachStronglyConnectedComponentIsOneViolation`, `#theProofsOfALongCycleAreBoundedAndItsCountIsNot` |

Les scénarios repris sans changement gardent leurs preuves dans les dossiers de capacité.

## Questions ouvertes

Aucune.
