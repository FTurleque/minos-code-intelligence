**Profil :** complet — un script et un harnais exécutables changent.

## Contexte

Motivation : `proposal.md` (Why). Partie touchée : « Sémantique et explorateur », par le banc `benchmarks/scalability/` et les sources de test de `minos-explorer`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| Le lanceur refuse une sortie dans le dépôt en comparant des chemins à barres inverses | `benchmarks/scalability/run-semantic-benchmark.ps1:37-41` |
| Il compile par `mvnw.cmd` et lit `minos-explorer\target\…` | même fichier, `:69`, `:80-82` |
| Il choisit `bin\java.exe` et décrit la machine par `Get-CimInstance` | même fichier, `:118`, `:125-127` |
| Les chemins littéraux à barres inverses sont passés à `Join-Path` | même fichier, `:6`, `:31` |
| Le harnais refuse tout réglage global de stockage, puis crée un `MINOS_HOME` par jeu | `minos-explorer/src/test/java/com/minos/explorer/SemanticExplorerBenchmark.java:133-145`, `:168-206` |
| La clé de document mesurée vient de la graine du jeu synthétique | même fichier, `:368`, `:500-504` |
| La raison d'un refus passe par `PublicErrorMessages.sanitize`, qui retire chemins et secrets, pas un nom de projet | même fichier, `:611-614`, `:725-728` |
| Un test du build exécute le harnais sur 300 documents et compare la liste des mesures | `SemanticExplorerBenchmarkSmokeTest.java`, `aTinyLocalIndexEmitsEveryExpectedMeasureWithAValue` |
| Une projection est un fichier du `MINOS_HOME`, pour les deux stockages | `docs/developer/semantic-explorer.md:18` |
| L'ouverture d'un `MINOS_HOME` d'une version antérieure migre ses fichiers | `minos-storage/src/main/java/com/minos/storage/local/orchestration/FileIndexStateStore.java:87-88` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Mesures et parcours sous Linux demandés, outil propre à Windows | E9 du dossier `exploration-semantique.md` | `run-semantic-benchmark.ps1` | Ce changement |
| Mesures sur un index réel demandées, jeux synthétiques seulement | E9 et E10 du même dossier | `SemanticExplorerBenchmark.java` | Ce changement |
| Plan annoncé comme non implémenté | plan de novembre, `:3` | `STATUS.md:222-223` | Tâche 4.1 |

## Exigences couvertes

- exploration-semantique › Le banc de scalabilité produit une référence pour la projection et les routes de l'explorateur : D1, D2.
- exploration-semantique › Le banc sémantique mesure un index existant sans le modifier : D3, D4.
- exploration-semantique › Le résultat d'un index existant ne nomme ni projet ni chemin : D5.

## Objectifs et non-objectifs

Objectif : rendre les relevés de l'étape 8 possibles et comparables. Non-objectif : fixer un seuil, ou corriger une lenteur constatée.

## Responsabilités et frontières des composants

- Le lanceur prépare le classpath, décrit la machine et lance la JVM. Tout ce qui dépend du système est réuni dans des fonctions en tête de script.
- Le harnais décide ce qui est mesuré, sur un jeu ou sur un index existant ; il reste une classe de test hors de Surefire.
- Le produit n'est pas modifié.

## Modèle de domaine et invariants

Le harnais distingue deux sources : `Dataset` (existant) et `ExistingIndex` (nouveau record : `home`, `project`, `prepare`). Invariant : une exécution a l'une ou l'autre, jamais les deux.

## Traitements et interactions

Pour un index existant : ouvrir l'application sur le `MINOS_HOME` donné, avec la configuration du produit (stockage, provider d'embeddings) ; résoudre le projet ; exiger l'état `READY` ; lire la dimension et le nombre de documents de l'index ; prendre comme document mesuré le premier de la première page ; mesurer les routes par le code existant. Sans projection, la route des points répond `200` avec zéro point (`SemanticProjectionService.points`) : sa latence n'a de sens qu'avec l'état et le nombre de points, émis dans la section `dataset`. Voir la vue d'activité.

## États et transitions

Non applicable : le harnais ne tient pas d'état.

## Contrats d'interface

- Harnais : `--existing-home=<dossier>`, `--existing-project=<référence>`, `--prepare-existing=true`. Les deux premiers vont ensemble ; `--dataset` est alors refusé.
- Lanceur : `-ExistingHome`, `-ExistingProject`, `-PrepareProjection`.
- Libellé de l'index : `existing-<stockage>-n<documents>-d<dimension>-<provider>`.
- Section `dataset` d'un index existant : `documents`, `dimensions`, `projectionPoints` et `projectionState` (rang de l'état dans l'énumération, 0 pour « absente » ; la correspondance est dans le README).
- Codes de sortie inchangés : 0, 1, 2.

## Persistance et intégrité

Aucun format produit ne change. Le harnais n'appelle aucun port d'écriture sur un index existant, sauf la préparation demandée. Limite déclarée dans le README : l'ouverture par MINOS migre un `MINOS_HOME` ou un schéma PostgreSQL d'une version antérieure ; mesurer avec la version qui a créé l'index, ou sur une copie.

## Transactions, concurrence et idempotence

Non applicable : les lectures passent par les services existants ; une préparation garde son verrou.

## Sécurité et isolation

Un index réel contient du code privé. Les trois fichiers à conserver ne portent que des nombres et le libellé (D5). `stderr.txt` peut citer un message du produit : le README dit de ne pas le publier. Le mot de passe PostgreSQL d'un index existant est lu par le produit dans son fichier restreint ; le lanceur ne le voit pas.

## Erreurs et reprise

Projet introuvable, index non prêt, ouverture impossible : une ligne `REFUSED` par section et un code 1. Arguments incompatibles : code 2.

## Observabilité

`environment.txt` garde ses clés sous les deux systèmes. Sous Linux, le processeur vient de `/proc/cpuinfo` et la mémoire de `/proc/meminfo` ; une valeur illisible s'écrit `unknown`.

## Performance et mesure

Aucun seuil. Les relevés donnent machine, système, commit, stockage, taille et dimension ; une exécution unique est annoncée comme telle.

## Compatibilité, migration et retour arrière

Les appels existants du lanceur gardent leur sens. Retour arrière : revenir au script précédent.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui lit l'index réel, et qui peut y écrire ? | Sémantique et explorateur | exploration-semantique › Le banc sémantique mesure un index existant sans le modifier | `docs/architecture/diagrams/capacites/exploration-semantique.md`, nouvelle vue |
| Séquence nominale et refus | sequenceDiagram (UML) | Non applicable : un script et un harnais ; la vue d'activité la remplace | | | |
| Activité ou décision | flowchart (activité) | Quand une mesure est-elle faite, refusée ou interdite ? | Sémantique et explorateur | les trois exigences de ce changement | même dossier, nouvelle vue |
| Domaine | classDiagram (UML) | Non applicable : aucun type du produit ne change | | | |
| États | stateDiagram-v2 (UML) | Non applicable : aucun état tenu | | | |
| Persistance | erDiagram (entité-relation) | Non applicable : aucun format persisté modifié | | | |
| Packages | flowchart (packages) | Non applicable : aucune dépendance nouvelle | | | |
| Cas d'utilisation | flowchart (cas d'utilisation) | Non applicable : aucune commande du produit | | | |
| Déploiement | flowchart (déploiement) | Non applicable : une JVM lancée à la main | | | |
| Contexte externe | flowchart (contexte) | Non applicable : aucun système externe nouveau | | | |

### Qui lit l'index réel, et qui peut y écrire ?

Type : flowchart (vue de composants, adaptation UML) · Portée : cible · Exigences : exploration-semantique › Le banc sémantique mesure un index existant sans le modifier

```mermaid
flowchart LR
  subgraph banc["Banc sémantique"]
    lanceur["run-semantic-benchmark.ps1"]
    harnais["SemanticExplorerBenchmark"]
  end
  subgraph produit["Sémantique et explorateur"]
    serveur["ExplorerServer, ExplorerApi"]
    corpus["SemanticCorpusQueryService"]
    projection["SemanticProjectionService"]
  end
  subgraph donnees["MINOS_HOME donné par l'opérateur"]
    index[("index : fichiers ou PostgreSQL")]
    cache[("semantic-projections")]
  end
  lanceur --> harnais
  harnais -->|"requêtes HTTP"| serveur
  serveur --> corpus
  corpus -->|"lit"| index
  serveur -->|"lit l'état et les points"| projection
  harnais -->|"prepare, sur demande explicite"| projection
  projection -->|"écrit sur prepare seulement"| cache
  harnais -->|"mesures sans nom ni chemin"| sortie["result.tsv, hors du dépôt"]
  lanceur --> resume["summary.json, environment.txt"]
```

### Quand une mesure est-elle faite, refusée ou interdite ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : exploration-semantique › Le banc sémantique mesure un index existant sans le modifier ; Le résultat d'un index existant ne nomme ni projet ni chemin ; Le banc de scalabilité produit une référence pour la projection et les routes de l'explorateur

```mermaid
flowchart TB
  a["lancement sous Windows ou Linux"] --> b{"sortie dans le dépôt ?"}
  b -->|"oui"| x1["arrêt, rien n'est écrit"]
  b -->|"non"| c{"index existant demandé ?"}
  c -->|"non"| d["jeux synthétiques de semantic.json"]
  c -->|"oui"| e{"jeu synthétique demandé aussi ?"}
  e -->|"oui"| x2["erreur d'usage, code 2"]
  e -->|"non"| f{"projet trouvé et index READY ?"}
  f -->|"non"| x3["REFUSED par section, code 1"]
  f -->|"oui"| g{"préparation demandée ?"}
  g -->|"non"| h["REFUSED pour la préparation, attendu"]
  g -->|"oui"| i["préparation mesurée"]
  h --> r["routes mesurées"]
  i --> r
  d --> r
```

## Décisions

### D1 — Un seul lanceur PowerShell, portable

[Décision de conception] Un script `.sh` jumeau divergerait. Sous Linux, PowerShell 7 est requis pour ce banc seulement. Le système est reconnu par `[System.Environment]::OSVersion.Platform`, présent en 5.1, et non par `$IsLinux`, qui n'y existe pas.

### D2 — Un test du lanceur sur une arborescence factice

[Décision de conception] `scripts/dev/test_run_semantic_benchmark.py`, sur le modèle de `scripts/dev/test_start_test_postgres.py`, copie le script dans un dépôt Git temporaire où `mvnw` et `java` enregistrent leurs arguments. Les fonctions qui dépendent du système reçoivent la plateforme en paramètre, pour que leurs cas Linux rougissent aussi sous Windows. Il tourne dans le job des invariants (Linux, `pwsh`) et dans le job Windows (5.1 et `pwsh`). Un interpréteur attendu et absent fait échouer le test en CI ; ailleurs, il est nommé sur la sortie d'erreur. La comparaison entre deux PowerShell est sautée quand l'hôte n'en a qu'un, ce qui est toujours le cas sous Linux.

### D3 — Lire l'index en place, sans copie automatique

[Décision de conception] Copier un `MINOS_HOME` coûterait des gigaoctets et ne vaudrait rien pour PostgreSQL. Le harnais n'écrit pas ; un test le prouve octet pour octet en stockage local. Pour PostgreSQL, rien ne le prouve ici, le test de fumée n'ayant pas de serveur : l'exigence se limite donc au stockage local. Le harnais suit la configuration du produit et ne refuse pas PostgreSQL ; le README dit cet usage « non éprouvé » jusqu'au relevé du propriétaire.

### D4 — La préparation demande une option

[Décision de conception] Elle remplacerait la projection de l'utilisateur. Sans l'option, le refus est attendu et ne change pas le code de sortie. Cela reste conforme à « Une mesure impossible est nommée dans le résultat ».

### D5 — Des motifs de refus fixes pour un index existant

[Décision de conception] La résolution d'un projet répète la référence reçue, et le nettoyage existant ne retire pas un nom. Pour un index existant, la raison est un texte fixe, ou le statut HTTP et le code d'erreur de la surface, sans le message du produit.

### D6 — Les parcours restent manuels

[Décision de conception] Un relevé daté par système suffit à qualifier. Un état non parcouru reste écrit comme tel.

### D7 — Un dossier qui n'est pas un MINOS_HOME n'est pas ouvert

[Décision de conception] Ouvrir un dossier le transforme en `MINOS_HOME` et en restreint les droits. Le harnais exige `config/minos.properties` ou `semantic-index` avant de l'ouvrir, et le lanceur garde le `user.home` de l'opérateur pour un index existant : la garde du produit contre l'ouverture du profil de l'utilisateur en dépend. Une sortie placée dans le `MINOS_HOME` mesuré est refusée.

Le lanceur (sortie, dépôt, `MINOS_HOME`) et le harnais (`--work`, `MINOS_HOME`) suivent les jonctions et les liens symboliques de ce qui existe avant de comparer : un lien ne masque pas où le banc écrit. Un dossier qui ne peut pas être lu fait échouer le contrôle.

Ouvrir un `MINOS_HOME` fait ce que fait toute commande de MINOS : ses droits sont restreints à l'utilisateur et ses dossiers manquants sont créés. Les tests comparent les fichiers d'un `MINOS_HOME` déjà ouvert par le produit.

## Qualification des capacités

Après ce changement, l'explorateur est « mesuré » sur les seules combinaisons relevées (système, stockage, taille). `STATUS.md` garde « qualification partielle » tant qu'un relevé manque. À l'archivage, le seul relevé des routes consigné par ce changement est réduit et provisoire, sous Windows et en stockage local ; des mesures partielles antérieures figurent en E11 et E13 du dossier. Aucun relevé complet, aucun sous Linux, aucun sur un index réel.

## Risques et compromis

| Risque | Mitigation |
|---|---|
| L'opérateur mesure un index d'une version antérieure, migré à l'ouverture | avertissement du README : même version, ou copie |
| Le provider d'embeddings de l'index n'est pas joignable : la recherche est refusée | ligne `REFUSED` et code 1 ; les autres routes sont mesurées |
| Un relevé unique et bruité passe pour une référence | machine et nombre d'exécutions écrits à côté des chiffres |

## Vérification

`./mvnw -B -ntp -pl minos-explorer -am test` ; `python scripts/dev/test_run_semantic_benchmark.py -v` ; relevé réduit 3.1. Les relevés complets et les parcours sont faits après la fusion (`tasks.md`).

Exécutions réelles de `-ExistingHome` par le lanceur (tâche 2.4), le 2026-12-30, au commit `41eef2674`, sous Windows, en stockage local, avec `-Warmup 1 -Iterations 3`. Le `MINOS_HOME` est jetable : il vient d'une exécution du banc, et la synchronisation du produit y a reconstruit l'index d'un projet d'essai (3 documents, dimension 384, provider `local-hash`). Ce n'est pas un index réel et aucune durée n'en est retenue. Ces exécutions sont manuelles : aucun test automatique ne lance le vrai harnais par le lanceur.

| Exécution | Résultat |
|---|---|
| PowerShell 7.6.11, sans `-PrepareProjection` | code 0 ; libellé `existing-local-n3-d384-minos-local-hash` ; ligne `REFUSED` attendue pour la projection ; projection antérieure de 25 000 points gardée, dite périmée (`projectionState` 2) ; SHA-256 de chaque fichier du `MINOS_HOME` identique avant et après |
| Windows PowerShell 5.1, avec `-PrepareProjection` | code 0 ; projection remplacée : 3 points, à jour (`projectionState` 1) |

Dans les deux cas, la recherche du nom du projet, du compte et du dossier dans `result.tsv`, `summary.json` et `environment.txt` ne trouve rien.

## Documentation durable à mettre à jour

- `benchmarks/scalability/README.md`, section 3 ; `docs/developer/semantic-explorer.md`.
- `docs/architecture/diagrams/capacites/exploration-semantique.md` : deux vues, traçabilité, écarts E5, E9, E10, E12 et E13 selon les relevés.
- `docs/project/governance/STATUS.md`, `docs/project/governance/ROADMAP.md` (étape 8), `docs/project/roadmap/explorateur-vectoriel-2026-11/README.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| exploration-semantique › Le banc de scalabilité produit une référence pour la projection et les routes de l'explorateur | Lancement sous Linux ; Lancement sous Windows ; Sortie dans le dépôt refusée | D1, D2, activité | 1.1, 1.2 | `scripts/dev/test_run_semantic_benchmark.py` : `test_the_wrapper_of_the_system_compiles_and_the_harness_receives_the_configuration`, `test_the_files_of_a_run_describe_the_host_and_the_results`, `test_every_powershell_passes_the_same_arguments`, `test_an_output_directory_inside_the_repository_is_refused_before_anything_is_written`, `test_a_link_that_leads_into_the_repository_is_refused_and_one_that_leads_out_is_accepted`, exécutés sous Windows avec 5.1 et 7. « Lancement sous Linux » : prouvé par la CI seulement, après le câblage et le push ; sous Windows, seules les fonctions à plateforme (`PlatformFunctionTest`) en jouent les cas |
| même exigence | Mesure sur le stockage local ; Deux exécutions comparables | D1 | 3.1, exécution réduite sur le stockage local | `releves-windows.md` (deux exécutions réduites) ; `SemanticExplorerBenchmarkSmokeTest#aTinyLocalIndexEmitsEveryExpectedMeasureWithAValue`, `#twoRunsWithTheSameSeedGiveTheSameDocumentsPassesAndVectorsRead` |
| même exigence | Banc absent du build | aucun changement | 2.2 | nom de la classe inchangé, hors des motifs d'inclusion de Surefire (aucun `includes` dans les POM) ; le rapport du `verify` complet, lancé par le pilote, le confirme |
| exploration-semantique › Le banc sémantique mesure un index existant sans le modifier | les scénarios du stockage local | D3, D4, composants, activité | 2.1, 2.2 | `SemanticExplorerBenchmarkSmokeTest` : `#anExistingIndexIsMeasuredOnEveryRouteAndItsHomeIsUnchangedByteForByte`, `#anExistingIndexWithoutProjectionSaysItIsAbsentAndCountsNoPoint`, `#aPreparationNotAskedForIsRefusedWithItsOptionAndDoesNotChangeTheExitCode`, `#aPreparationAskedForIsMeasuredAndPublishedThenServedAndLeftAloneByTheNextRun`, `#anExistingIndexThatIsNotReadyIsRefusedForEverySectionWithItsState`, `#contradictoryArgumentsOnAnExistingIndexAreAUsageErrorBeforeAnyMeasure`, `#aDirectoryThatIsNoMinosHomeIsRefusedAndLeftAsItIs` |
| exploration-semantique › Le résultat d'un index existant ne nomme ni projet ni chemin | Mesure réussie ; Projet introuvable | D5 | 2.1, 2.2, 2.3 | `SemanticExplorerBenchmarkSmokeTest#anExistingIndexIsMeasuredOnEveryRouteAndItsHomeIsUnchangedByteForByte` (`result.tsv`), `#anUnknownProjectIsRefusedWithoutItsReference`, `#aRouteRefusedOnAnExistingIndexGivesTheAnswerOfTheSurfaceOnly` ; `test_run_semantic_benchmark.py`, `test_no_result_file_names_the_project_or_a_path` (`summary.json`, `environment.txt`) |

## Questions ouvertes

Aucune.
