# tests-lies-et-impact Specification

## Purpose
Garantit que l'analyse d'impact conservatrice et la dérivation des tests liés disent ce qu'elles ne
couvrent pas : un résultat vide ou incomplet n'est jamais présenté comme une preuve d'absence de
chemin, et la classification des fichiers de test suit les conventions des langages qualifiés.

## Requirements

### Requirement: L'analyse d'impact déclare les références par occurrence non projetées
Quand le snapshot analysé contient au moins une occurrence résolue qui n'est pas une définition, le rapport d'impact MUST déclarer la limitation `OCCURRENCE_REFERENCES_NOT_PROJECTED`, car ces occurrences ne produisent aucune arête du graphe d'impact. La limitation MUST figurer même quand la liste d'impacts est vide.

#### Scenario: Snapshot issu d'un indexeur SCIP avec références résolues
- **WHEN** l'impact d'un symbole est calculé sur un snapshot qui contient une occurrence résolue non définitionnelle visant ce symbole, sans relation correspondante
- **THEN** le rapport contient `OCCURRENCE_REFERENCES_NOT_PROJECTED` en plus des limitations de base
- **AND** cette limitation est restituée à l'identique par la CLI (JSON et texte), par MCP et par l'API Java

#### Scenario: Résultat vide sans fausse assurance
- **WHEN** l'impact d'un symbole renvoie zéro impact sur un snapshot contenant des références par occurrence
- **THEN** le rapport déclare `OCCURRENCE_REFERENCES_NOT_PROJECTED`
- **AND** une absence d'impact n'est donc pas lisible comme une absence de chemin statique

#### Scenario: Snapshot sans référence par occurrence
- **WHEN** l'impact est calculé sur un snapshot qui ne contient aucune occurrence résolue non définitionnelle
- **THEN** la limitation `OCCURRENCE_REFERENCES_NOT_PROJECTED` est absente du rapport
- **AND** les limitations de base du rapport sont inchangées

#### Scenario: Limitations existantes conservées
- **WHEN** le rapport contient la nouvelle limitation
- **THEN** `DYNAMIC_DISPATCH_NOT_PROVEN`, `REFLECTION_NOT_PROVEN` et `RUNTIME_CONFIGURATION_NOT_PROVEN` y figurent toujours
- **AND** l'ordre des limitations est déterministe d'une exécution à l'autre, sous Windows comme sous Linux

### Requirement: L'impact avancé conserve la limite de l'impact de base
L'analyse d'impact avancée MUST inclure, sans les retirer ni les atténuer, les limitations de l'impact de base qu'elle prolonge. Un chemin ajouté par une analyse de programme ne dispense pas de déclarer les références par occurrence non projetées.

#### Scenario: Impact avancé sur snapshot avec références par occurrence
- **WHEN** l'impact avancé d'un symbole est calculé sur un snapshot contenant des références résolues non définitionnelles
- **THEN** le rapport de base embarqué déclare `OCCURRENCE_REFERENCES_NOT_PROJECTED`
- **AND** les limitations propres à l'analyse avancée restent présentes

### Requirement: Les sorties d'impact restent additives et reproductibles
L'ajout de la limitation MUST NOT retirer, renommer ni réordonner une clé ou une valeur existante des sorties d'impact, et MUST NOT dépendre de l'hôte, de l'outillage installé ou du système d'exploitation.

#### Scenario: Sortie de caractérisation inchangée hors ajout
- **WHEN** la sortie JSON d'impact d'un index de référence est comparée à sa version précédente
- **THEN** la seule différence est la présence de la nouvelle valeur dans la liste `limitations`
- **AND** la sortie est identique sous Windows et sous Linux

### Requirement: Les fichiers de test des conventions polyglottes sont classés comme tests
La classification d'un chemin comme fichier de test MUST reconnaître les conventions de nommage des langages qualifiés : fichier `_test.go`, fichiers Python `test_*.py` et `*_test.py`, répertoire de projet .NET terminé par `.Tests` ou `.Test`, fichiers C/C++ `*_test.c`, `*_test.cc` et `*_test.cpp`. Les conventions déjà reconnues restent reconnues.

#### Scenario: Chemins de test reconnus
- **WHEN** les chemins `pkg/foo_test.go`, `pkg/test_foo.py`, `pkg/foo_test.py`, `src/Foo.Tests/FooTests.cs` et `src/foo_test.cc` sont classés
- **THEN** chacun est un chemin de test

#### Scenario: Séparateurs Windows
- **WHEN** le chemin `pkg\foo_test.go` est classé
- **THEN** le résultat est identique à celui de `pkg/foo_test.go`

#### Scenario: Le mot nu n'est pas une convention
- **WHEN** les chemins `src/main/java/com/acme/protests/Vote.java`, `contest/Runner.py`, `latest/Widget.java`, `src/Test.java` et `pkg/contest.py` sont classés
- **THEN** aucun n'est un chemin de test

#### Scenario: Conventions existantes préservées
- **WHEN** les chemins `src/test/java/com/acme/FooTest.java`, `src/foo.test.ts`, `tests/test_foo.py` et `crates/foo/tests/integration.rs` sont classés
- **THEN** chacun reste un chemin de test

### Requirement: Un symbole de test polyglotte n'est pas un impact de production ordinaire
Quand un fichier d'un langage qualifié respecte une convention de test, ses symboles MUST être traités comme symboles de test par la dérivation des tests liés, qui MUST pouvoir produire une relation de test lié vers le symbole de production, au moins par convention de nommage.

#### Scenario: Test Go voisin du code
- **WHEN** un fichier `pkg/foo_test.go` contient un symbole `TestFoo` et que `pkg/foo.go` contient le symbole `Foo`
- **THEN** une relation de test lié heuristique est dérivée de `TestFoo` vers `Foo`
- **AND** `TestFoo` est présenté comme test potentiellement impacté, non comme symbole de production ordinaire

#### Scenario: Fichier de production homonyme
- **WHEN** un fichier `pkg/contest.go` contient un symbole `Contest`
- **THEN** aucune relation de test lié n'est dérivée depuis ce fichier

### Requirement: Les index d'impact sont construits une fois par vue ou par graphe en cache
L'analyse d'impact SHALL utiliser un index des arêtes entrantes construit une seule fois pour une vue de requête en cache, et l'impact avancé SHALL utiliser une adjacence construite une seule fois pour un graphe de programme en cache. Le contenu et l'ordre des rapports SHALL être identiques à ceux d'un index reconstruit à chaque appel.

#### Scenario: Deux analyses sur la même vue
- **GIVEN** une vue de requête en cache et un compteur de constructions d'index
- **WHEN** deux analyses d'impact sont exécutées sur des symboles différents
- **THEN** le compteur de constructions de l'index des arêtes entrantes vaut 1

#### Scenario: Deux impacts avancés sur le même graphe
- **GIVEN** un graphe de programme en cache et un compteur de constructions d'adjacence
- **WHEN** deux analyses d'impact avancé sont exécutées
- **THEN** le compteur vaut 1

#### Scenario: Rapports identiques
- **GIVEN** les fixtures et les goldens d'impact
- **WHEN** les rapports d'impact et d'impact avancé sont produits
- **THEN** ils sont identiques, ordre compris, à ceux d'avant ce changement

#### Scenario: Premières analyses simultanées
- **GIVEN** une vue dont l'index n'est pas encore construit
- **WHEN** plusieurs analyses démarrent en même temps
- **THEN** toutes rendent le rapport attendu

### Requirement: Les preuves d'une relation de test lié sont bornées et l'omission est déclarée
Une relation de test lié SHALL conserver au plus N emplacements par type de preuve, choisis dans un ordre déterministe indépendant de l'hôte. Quand des emplacements sont omis, la relation SHALL porter une preuve de synthèse qui en donne le nombre. L'ensemble des tests liés, leur confiance et leur ordre SHALL NOT dépendre du plafond.

#### Scenario: Test qui référence un symbole plus de N fois
- **GIVEN** un fichier de test qui référence le même symbole de production à N + 3 emplacements
- **WHEN** les tests liés sont dérivés
- **THEN** la relation porte N preuves de référence directe avec emplacement et une preuve de synthèse qui annonce 3 emplacements omis

#### Scenario: Score inchangé par le plafond
- **GIVEN** deux corpus de mêmes tests et symboles, l'un avec une seule occurrence par paire, l'autre avec plus d'occurrences que le plafond pour chaque paire
- **WHEN** les relations sont dérivées sur chacun
- **THEN** les paires test et symbole, leurs confiances et leur ordre sont identiques

#### Scenario: Ordre reproductible
- **GIVEN** le même corpus dérivé deux fois, les occurrences étant fournies dans un ordre différent
- **WHEN** les preuves conservées sont comparées
- **THEN** ce sont les mêmes emplacements, dans le même ordre

### Requirement: Sous le plafond, les sorties de tests liés sont inchangées
Une relation de test lié dont aucun type de preuve ne dépasse N emplacements SHALL être persistée et rendue à l'identique : aucune preuve retirée, ajoutée ni réordonnée, aucune preuve de synthèse. Le format de snapshot SHALL NOT changer, et un snapshot produit avant le plafond SHALL rester lisible.

#### Scenario: Goldens de caractérisation
- **GIVEN** les goldens de caractérisation de `minos-app`, dont aucune relation ne dépasse le plafond
- **WHEN** `./mvnw -B -ntp -pl minos-app -am verify` est exécuté
- **THEN** les sorties CLI et MCP sont identiques à l'octet

#### Scenario: Snapshot antérieur
- **GIVEN** un snapshot persisté avant le changement, dont une relation porte plus de N preuves
- **WHEN** il est relu
- **THEN** il est décodé sans erreur et toutes ses preuves sont rendues

#### Scenario: Relation exactement au plafond
- **GIVEN** un test qui référence un symbole à exactement N emplacements
- **WHEN** les tests liés sont dérivés
- **THEN** la relation porte N preuves et aucune preuve de synthèse

### Requirement: Les noms comparés par la dérivation des tests liés sont normalisés par une règle stable
Pour rapprocher un test de son code de production, la dérivation SHALL comparer des noms mis en minuscules sans dépendre de la langue de l'hôte, puis réduits aux lettres `a` à `z` et aux chiffres `0` à `9`. Un nom absent ou sans aucun de ces caractères SHALL donner un nom vide, qui MUST NOT rapprocher un test d'un symbole. Cette règle SHALL rester la même quelle que soit la façon dont elle est calculée.

#### Scenario: Nom mixte
- **GIVEN** un symbole de production `Order_Service` et un test `OrderServiceTest` du même projet
- **WHEN** les tests liés sont dérivés
- **THEN** le test est lié au symbole par la convention de nom

#### Scenario: Caractère non ASCII dont la minuscule est une lettre ASCII
- **GIVEN** un symbole de production dont le nom contient le signe kelvin `K` (U+212A) à la place de `K`, et un test nommé avec `k`
- **WHEN** les tests liés sont dérivés
- **THEN** le test est lié au symbole, comme avant le changement

#### Scenario: Langue de l'hôte turque
- **GIVEN** la langue par défaut de la JVM fixée à `tr-TR`, un symbole `INDEX` et un test `IndexTest`
- **WHEN** les tests liés sont dérivés
- **THEN** le test est lié au symbole

#### Scenario: Nom sans lettre ni chiffre ASCII
- **GIVEN** un test dont ni le nom ni le nom de fichier, une fois leur suffixe de test retiré, ne contiennent de lettre ASCII ou de chiffre
- **WHEN** les tests liés sont dérivés
- **THEN** aucun lien par convention de nom n'est créé pour ce test

#### Scenario: Sorties inchangées
- **GIVEN** les goldens de caractérisation des tests liés et de l'impact
- **WHEN** la suite de `minos-app` est exécutée après le changement
- **THEN** elle réussit sans qu'aucun golden soit régénéré

### Requirement: L'impact d'un ensemble de fichiers agrège leurs symboles
`minos change-impact` et `minos_change_impact` SHALL prendre pour racines les symboles non externes que le snapshot actif situe dans les fichiers donnés, et rendre `changedFiles`, `filesWithoutSymbols`, `rootSymbolCount`, les symboles potentiellement impactés, les tests liés aux racines sans doublon, et les limitations de l'analyse d'impact de base. Une racine SHALL NOT figurer parmi les impactés.

#### Scenario: Un fichier modifié
- **GIVEN** un projet indexé où `GreetingService` (fichier `src/greeting.ts`) est utilisé par `App` et couvert par `greeting.test.ts`
- **WHEN** `minos change-impact <projet> --files src/greeting.ts --format json` est exécuté
- **THEN** `rootSymbolCount` compte les symboles de ce fichier, les impactés contiennent `App` et les tests liés contiennent le test
- **AND** aucun symbole de `src/greeting.ts` ne figure parmi les impactés

#### Scenario: Deux fichiers au même test
- **GIVEN** deux fichiers dont les symboles sont couverts par le même test
- **WHEN** l'impact de ces deux fichiers est demandé
- **THEN** ce test figure une seule fois dans les tests liés

#### Scenario: Fichier sans symbole connu
- **GIVEN** un fichier créé après l'indexation, donc absent du snapshot
- **WHEN** son impact est demandé avec un fichier indexé
- **THEN** il est listé dans `filesWithoutSymbols` et l'analyse du fichier indexé est rendue

#### Scenario: Même résultat par les deux surfaces
- **GIVEN** le projet du premier scénario
- **WHEN** la commande JSON et l'outil MCP sont appelés avec les mêmes fichiers et les mêmes bornes
- **THEN** les deux sorties sont identiques, hors chemin absolu que la CLI ne rend pas non plus ici

#### Scenario: Limitations de l'impact conservées
- **GIVEN** un snapshot dont les références sont des occurrences
- **WHEN** l'impact d'un fichier est demandé
- **THEN** `limitations` contient `DYNAMIC_DISPATCH_NOT_PROVEN` et `OCCURRENCE_REFERENCES_NOT_PROJECTED`

### Requirement: Sans liste, l'impact porte sur les fichiers changés depuis l'indexation
Sans `--files` ni `files`, l'analyse SHALL porter sur les fichiers modifiés ou supprimés depuis l'indexation, d'après l'empreinte de référence, et lister les fichiers ajoutés dans `filesWithoutSymbols`. Sans référence d'empreinte lisible, elle SHALL échouer par une erreur d'exécution qui demande une liste de fichiers, sans rien analyser.

#### Scenario: Un fichier modifié sur le disque
- **GIVEN** un projet indexé dont `src/greeting.ts` a été modifié après l'indexation
- **WHEN** `minos change-impact <projet>` est exécuté sans `--files`
- **THEN** `changedFiles` vaut `["src/greeting.ts"]` et `source` vaut `CHANGED_SINCE_INDEX`

#### Scenario: Arbre inchangé
- **GIVEN** un projet indexé et inchangé
- **WHEN** la même commande est exécutée
- **THEN** `changedFiles` est vide, `rootSymbolCount` vaut 0 et le code de sortie vaut 0

#### Scenario: Référence d'empreinte absente
- **GIVEN** un projet dont le snapshot actif n'a pas de référence d'empreinte
- **WHEN** la commande est exécutée sans `--files`
- **THEN** elle sort avec le code 1 et un message qui demande `--files`
- **AND** la même commande avec `--files` réussit

### Requirement: L'impact d'un ensemble de fichiers est borné et déclare sa granularité
L'analyse SHALL accepter au plus 500 fichiers, prendre au plus 1000 symboles racines, et borner la profondeur (1 à 32, défaut 4) et le nombre d'impactés (1 à 10000, défaut 200) comme l'impact d'un symbole. Au-delà d'une borne, `truncated` SHALL valoir vrai. Toute réponse SHALL porter la limitation `ALL_SYMBOLS_OF_A_CHANGED_FILE_ARE_ROOTS_CHANGED_LINES_NOT_MAPPED`.

#### Scenario: Nombre de fichiers
- **WHEN** l'analyse est demandée avec 500 fichiers, puis avec 501
- **THEN** la première demande est acceptée et la seconde est une erreur d'usage, code 2 en CLI

#### Scenario: Racines au-delà de la borne
- **GIVEN** des fichiers qui portent ensemble 1001 symboles non externes
- **WHEN** leur impact est demandé
- **THEN** `rootSymbolCount` vaut 1000 et `truncated` vaut vrai

#### Scenario: Racines à la borne
- **GIVEN** des fichiers qui portent ensemble 1000 symboles non externes et aucun impacté au-delà de la limite
- **WHEN** leur impact est demandé
- **THEN** `rootSymbolCount` vaut 1000 et `truncated` vaut faux

#### Scenario: Granularité déclarée
- **GIVEN** un fichier indexé de trois symboles dont un seul a été modifié
- **WHEN** l'impact du fichier est demandé
- **THEN** `rootSymbolCount` vaut 3 et `limitations` contient `ALL_SYMBOLS_OF_A_CHANGED_FILE_ARE_ROOTS_CHANGED_LINES_NOT_MAPPED`

#### Scenario: Identifiant de fichier hors racine
- **WHEN** l'analyse est demandée avec `../ailleurs/x.ts` ou un chemin absolu
- **THEN** ce fichier est listé dans `filesWithoutSymbols` sans être ouvert, et aucune erreur ne recopie un chemin absolu

### Requirement: Le chemin d'un symbole impacté n'est construit que s'il est rendu
L'analyse d'impact, d'un symbole ou d'un ensemble de fichiers, SHALL construire le chemin détaillé des seuls symboles et tests qu'elle rend. Un candidat écarté pendant le parcours, ou coupé par la limite de résultats, SHALL NOT donner lieu à la construction d'un chemin. Les résultats, leur ordre, leurs chemins, leurs confiances et les limitations SHALL rester ceux d'un parcours qui construirait chaque chemin.

#### Scenario: Limite de résultats basse
- **GIVEN** un graphe en couches où chaque symbole est atteint par plusieurs relations, et un compteur de chemins construits fourni par le test
- **WHEN** l'impact de la racine est demandé à la profondeur 32 avec une limite de 1
- **THEN** le compteur est strictement positif et vaut au plus le nombre de symboles et de tests rendus
- **AND** `limitations` contient `MAX_RESULTS_REACHED`

#### Scenario: Tous les résultats rendus
- **GIVEN** le même graphe et une limite supérieure au nombre de symboles atteints
- **WHEN** l'impact est demandé
- **THEN** le compteur vaut au plus le nombre de symboles et de tests rendus, et reste inférieur au nombre de relations suivies

#### Scenario: Plusieurs racines
- **GIVEN** le même graphe et un fichier qui porte plusieurs symboles racines
- **WHEN** l'impact de ce fichier est demandé avec une limite de 1
- **THEN** le compteur est strictement positif et vaut au plus le nombre de symboles et de tests rendus

#### Scenario: Chemins de même profondeur et de même confiance
- **GIVEN** un symbole atteint par deux chemins de même longueur et de même confiance, dont un identifiant de relation est le préfixe de l'autre
- **WHEN** l'impact est demandé
- **THEN** le chemin rendu est celui que rendait l'analyse avant ce changement

#### Scenario: Rapports de référence
- **GIVEN** les rapports d'impact et d'impact avancé de référence du dépôt, non régénérés
- **WHEN** ils sont recalculés sous Windows et sous Linux
- **THEN** ils sont identiques, ordre compris

## Documentation liée

- Dossier durable (vues, traçabilité, écarts) : [tests-lies-et-impact](../../../docs/architecture/diagrams/capacites/tests-lies-et-impact.md)
