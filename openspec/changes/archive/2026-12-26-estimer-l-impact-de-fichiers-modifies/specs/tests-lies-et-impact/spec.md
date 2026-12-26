## ADDED Requirements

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
