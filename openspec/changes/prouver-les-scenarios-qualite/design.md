# Design

**Profil :** complet, parce que `scripts/docs/check-capability-dossiers.py` gagne deux règles.

## Contexte

Motivation : `proposal.md` (Why). Le gate lit déjà les preuves `chemin#membre` des dossiers de capacité ; il applique la même
lecture à deux pages de plus. Aucun module Java n'est modifié.

## État vérifié au HEAD

Commit relu : 010973bbd.

| Fait | Preuve |
|---|---|
| Vérification d'un scénario : ligne « Méthode de vérification » d'un tableau par section `### QS-n` | `docs/architecture/arc42/10-exigences-qualite.md:24-35` |
| Vérification condensée : dernière colonne du tableau « Synthèse » | `docs/architecture/quality/scenarios.md:11-19` |
| Lecture d'un membre et de son existence | `scripts/docs/check-capability-dossiers.py:239-246`, `:500-512` |
| L'auto-test construit un arbre temporaire et appelle `check(root)` | `scripts/docs/test_check_capability_dossiers.py` : `run_gate` |
| Gate et auto-test câblés dans `invariants` | `.github/workflows/pr-ci.yml:203-207` |
| Preuves réelles, chacune définition unique selon `member_problem` | tableau suivant |

| Scénario | Disposition retenue |
|---|---|
| QS-1 | `minos-provider-scip/src/test/java/com/minos/adapter/scip/ingestion/ScipIngestionAdapterTest.java#normalizesEveryScipRelationshipFlagAsASeparateFactualRelation` et `minos-domain/src/test/java/com/minos/domain/CoreDomainInvariantTest.java#nonFactualRelationshipRequiresConfidenceAndEvidence`. Le premier test éprouve les drapeaux de relation d'un document SCIP, pas une relation `CALLS` : le stimulus devient « un document SCIP porte une relation entre deux symboles » |
| QS-2 | Non automatisé : aucune capture réseau n'est faite |
| QS-3 | Non automatisé : se relit sur le diff de l'ajout d'un provider |
| QS-4 | `minos-app/src/test/java/com/minos/characterization/A2SurfaceCharacterizationTest.java#cliJsonOutputsAreUnchanged` ; le « replay M14 sur M29 » n'existe pas |
| QS-5 | Non automatisé : mesure ponctuelle, non rejouée ; aucun rapport versionné ne porte les 3,88 ms (recherche dans `docs/` et `scripts/`). Le banc `e1-in-memory-repeat` est décrit dans `docs/project/history/milestones/m0/RAPPORT_BACKEND_MEMOIRE_E1.md`, alors que la page dit « M15 » : l'origine ne s'affirme pas |
| QS-6 | `minos-storage/src/test/java/com/minos/storage/local/store/FileSymbolSnapshotStoreIntegrityTest.java#aTruncatedSnapshotIsAChecksumMismatch` ; le code de sortie de `minos mcp` est écrit comme non prouvé |
| QS-7 | `minos-app/src/test/java/com/minos/app/architecture/ModuleArchitectureTest.java#everyModuleOnlyUsesItsAllowedModules` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Type de preuve `SCIP_INDEX` | 10:31 | valeurs posées : `DIRECT_REFERENCE`, `TYPE_RELATIONSHIP`, `PROVIDER_FACT` | corriger |
| « 100 % des relations ont une `Evidence` » | 10:32 | `Relationship.java` ne l'exige que d'une relation non factuelle | dire où elle est exigée et où elle est posée |
| Banc dans `.minos-m0/`, « Java 24 » | 10:90, 10:94 | dossier non versionné ; baseline Java 21 | dater la mesure et la dire non rejouée |
| `find-symbol … --name` | `06-vue-execution.md:71`, 10:44, `seq-indexation-nominale.md:65` | le symbole est un argument, l'option est `--qualified-name` | corriger |
| `loadActiveQueryView` | `06-vue-execution.md:83`, `:208`, `seq-indexation-nominale.md:77`, `seq-mcp-startup.md:46` | déprécié : `minos-engine/src/main/java/com/minos/store/CodeKnowledgeSnapshotStore.java:36` ; appelé : `ProjectQueryService.java:103`, `:133`, `:160` | écrire `loadActiveReadView` |

`BackendRouter`, cité par `deployment-native.md:4` et `seq-mcp-startup.md:4`, n'est pas un défaut : ces phrases disent que ce
nom n'existe pas.

## Exigences couvertes

- `controles-de-fusion` › Un scénario qualité cite une preuve qui existe ou se dit non automatisé : D1, D2.
- `controles-de-fusion` › Les deux relevés des scénarios qualité listent les mêmes scénarios : D3.

## Objectifs et non-objectifs

Objectif : aucune preuve inventée dans ces deux pages. Non-objectif : prouver qu'un test cité démontre le scénario ; le gate
le déclare déjà comme limite.

## Responsabilités et frontières des composants

La règle rejoint `check-capability-dossiers.py`, qui possède le lecteur de membres. Elle ne lit que les cellules de
vérification, pas les pages entières. ARCH-0068 n'est pas concerné.

## Modèle de domaine et invariants

Un scénario lu est un triplet (page, identifiant, cellule de vérification). Invariants : ensemble non vide, identifiants
uniques, mêmes identifiants dans les deux pages.

## Traitements et interactions

Voir la vue d'activité.

## États et transitions

Non applicable : aucun cycle de vie.

## Contrats d'interface

Aucune option nouvelle ; code 0 ou 1, préfixe `CAPABILITY DOSSIERS FAILED:`. Formes lues :

- `### QS-<n>` puis la première ligne de tableau dont la première cellule est « Méthode de vérification » ;
- ligne du tableau à colonnes « Réf » et « Vérification » dont la première cellule est `QS-<n>` ;
- « Non automatisé : <raison> » en début de cellule. Un chemin cité ensuite est contrôlé aussi.

Un texte entre accents graves qui finit par `Test` ou `IT`, sans chemin, est refusé même à côté d'une preuve valide.

## Persistance et intégrité

Non applicable : rien n'est écrit.

## Transactions, concurrence et idempotence

Non applicable : lecture seule.

## Sécurité et isolation

Un chemin à segment `..` reste refusé, comme dans les dossiers (règle 8 du gate).

## Erreurs et reprise

Une page absente ou sans scénario lisible échoue ; toutes les erreurs sont listées en une exécution.

## Observabilité

Chaque message nomme la page, le scénario et la citation. La ligne de succès ne change pas : un autre script peut la lire.

## Performance et mesure

Non applicable : deux petites pages de plus.

## Compatibilité, migration et retour arrière

Annuler le changement retire la règle ; aucun effet sur le produit.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Que lit le contrôle des preuves ? | Qualité et gouvernance, documentation | `controles-de-fusion` › les deux exigences | vue existante « Que lit le contrôle des dossiers dans un dossier ? » du dossier `controles-de-fusion`, complétée |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : un gate, la vue d'activité la remplace ; les deux séquences durables corrigées gardent leur forme | — | — | — |
| Activité ou décision | flowchart (activité) | Quand un scénario qualité est-il refusé ? | Qualité et gouvernance | `controles-de-fusion` › les deux exigences | nouvelle vue du dossier `controles-de-fusion` |
| Domaine | classDiagram (UML) | Non applicable : aucun type public | — | — | — |
| États | stateDiagram-v2 (UML) | Non applicable : aucun statut | — | — | — |
| Persistance | erDiagram (entité-relation) | Non applicable : rien n'est écrit | — | — | — |
| Packages | flowchart (packages) | Non applicable : aucun module Java | — | — | — |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande | — | — | — |
| Déploiement | flowchart (déploiement) | Non applicable : aucun processus | — | — | — |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe | — | — | — |

### Que lit le contrôle des preuves ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : `controles-de-fusion` › Un
scénario qualité cite une preuve qui existe ou se dit non automatisé ; Les deux relevés des scénarios qualité listent les
mêmes scénarios

```mermaid
flowchart LR
  subgraph QG["Qualité et gouvernance"]
    G["check-capability-dossiers.py"]
    T["test_check_capability_dossiers.py"]
  end
  subgraph DOC["Documentation"]
    DOS["Dossiers de capacité"]
    S10["arc42 10, Méthode de vérification"]
    SC["quality/scenarios.md, Vérification"]
  end
  SRC["Fichiers cités du dépôt"]
  T -->|"arbres temporaires"| G
  G -->|"traçabilité, vues, membres"| DOS
  G -.->|"scénarios et preuves"| S10
  G -.->|"scénarios et preuves"| SC
  G -->|"existence, définitions"| SRC
```

Les traits pointillés sont la cible. Les scripts sont déjà câblés dans `invariants`.

### Quand un scénario qualité est-il refusé ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : les deux mêmes

```mermaid
flowchart TD
  P(["Les deux pages"]) --> A{"Présentes, avec au moins un QS-n ?"}
  A -->|"non"| KO(["Refus : page, scénario, citation"])
  A -->|"oui"| B{"Mêmes identifiants, chacun une fois ?"}
  B -->|"non"| KO
  B -->|"oui"| V{"Cellule de vérification non vide ?"}
  V -->|"non"| KO
  V -->|"oui"| N{"Nom de test sans chemin ?"}
  N -->|"oui"| KO
  N -->|"non"| C{"Chaque preuve citée existe, membre compris ?"}
  C -->|"non"| KO
  C -->|"oui"| L{"Une preuve citée, ou Non automatisé avec raison ?"}
  L -->|"non"| KO
  L -->|"oui"| OK(["Accepté"])
```

L'ordre des questions n'arrête pas la lecture : le gate cumule ses refus, comme aujourd'hui.

## Décisions

### D1 — Étendre le gate existant

[Proposition], retenue. Le lecteur de définitions Java, Kotlin, Python et JavaScript y est déjà. Écarté : un nouveau script,
qui l'importerait tout entier pour deux pages.

### D2 — « Non automatisé » est une réponse admise

[Proposition], retenue. Exiger un test pour chaque scénario pousserait à citer un test voisin. La raison écrite rend le
manque visible.

### D3 — Garder les deux relevés et contrôler leur accord

[Proposition], retenue et réversible. Écarté : supprimer `scenarios.md`, que son en-tête destine aux revues.

## Qualification des capacités

Aucune capacité du produit ne change. QS-2, QS-3 et QS-5 sont déclarés non automatisés.

## Risques et compromis

- Une raison creuse passe le gate → relecture ; le gate ne juge pas une phrase.
- Un test renommé fait échouer le gate → c'est le but ; le message nomme la page à corriger.

## Vérification

`python scripts/docs/test_check_capability_dossiers.py -v`, `python scripts/docs/check-capability-dossiers.py`,
`python .claude/scripts/run_gates.py`. Les tests cités existent mais n'ont pas été exécutés pour cette spécification.

## Documentation durable à mettre à jour

Les cinq pages d'architecture de la proposition, `docs/developer/quality-gates.md`, le dossier `controles-de-fusion` et le
nombre de diagrammes de `docs/architecture/diagrams/capacites/README.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › Un scénario qualité cite une preuve qui existe ou se dit non automatisé | Test cité par son seul nom | Contrats, activité | 1.1, 1.2 | à écrire |
| idem | Fichier ou membre absent | activité | 1.1, 1.2 | à écrire |
| idem | Vérification vide, absente ou sans raison | D2, activité | 1.1, 1.2 | à écrire |
| idem | Limite déclarée | D2 | 1.1, 1.2 | à écrire |
| idem | Dépôt conforme | composants | 2.1, 2.2 | commande, à exécuter |
| `controles-de-fusion` › Les deux relevés des scénarios qualité listent les mêmes scénarios | Scénario présent d'un seul côté | D3, activité | 1.1, 1.2 | à écrire |
| idem | Identifiant en double | D3 | 1.1, 1.2 | à écrire |
| idem | Page absente ou sans scénario | Erreurs et reprise | 1.1, 1.2 | à écrire |

## Questions ouvertes

Aucune.
