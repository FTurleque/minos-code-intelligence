## ADDED Requirements

### Requirement: Le contexte hybride ne rend qu'un document par symbole
Quand plusieurs documents `SYMBOL` ou `CHUNK` classés portent le même `sourceId`, le contexte hybride SHALL ne garder que le mieux classé et ne compter que lui dans ses budgets de documents et de tokens. Les documents `FILE` SHALL NOT être écartés par cette règle. La recherche hybride et la recherche sémantique SHALL continuer de rendre chaque document classé.

#### Scenario: Déclaration rendue une fois
- **GIVEN** un corpus où le symbole `S` a un document `SYMBOL` et un document `CHUNK` qui répondent tous deux à la requête
- **WHEN** le contexte hybride est construit avec `maxDocuments` à 10
- **THEN** `items` contient exactement un élément dont `sourceId` est celui de `S`, et c'est le mieux classé des deux

#### Scenario: Budget rendu au document suivant
- **GIVEN** un classement dont les trois premiers résultats sont le `CHUNK` de `S`, le `SYMBOL` de `S` et le `CHUNK` de `T`
- **WHEN** le contexte hybride est construit avec `maxDocuments` à 2
- **THEN** `items` contient un élément pour `S` et un pour `T`
- **AND** `usedTokens` ne compte pas le document écarté

#### Scenario: Document de fichier conservé
- **GIVEN** un classement qui contient le document `FILE` d'un fichier et le `CHUNK` d'un symbole de ce fichier
- **WHEN** le contexte hybride est construit
- **THEN** les deux figurent dans `items`

#### Scenario: Recherche hybride inchangée
- **GIVEN** le corpus du premier scénario
- **WHEN** la recherche hybride est exécutée avec la même requête
- **THEN** ses résultats contiennent le document `SYMBOL` et le document `CHUNK` de `S`

#### Scenario: Ordre déterministe
- **GIVEN** le même corpus et la même requête
- **WHEN** le contexte hybride est construit deux fois
- **THEN** les deux réponses sont identiques, élément gardé compris

### Requirement: Une omission de doublon dans le contexte hybride est déclarée
Quand au moins un document est écarté parce qu'un document mieux classé décrit le même symbole, la réponse du contexte hybride SHALL porter la limitation `HYBRID_CONTEXT_DUPLICATE_SYMBOL_DOCUMENTS_OMITTED`. Sans document écarté, elle SHALL NOT la porter, et `items` SHALL être identique à celui d'avant ce changement.

#### Scenario: Doublon écarté
- **GIVEN** le corpus où `S` a deux documents classés
- **WHEN** le contexte hybride est construit
- **THEN** `limitations` contient `HYBRID_CONTEXT_DUPLICATE_SYMBOL_DOCUMENTS_OMITTED`

#### Scenario: Aucun doublon
- **GIVEN** un corpus où chaque symbole n'a qu'un document qui répond à la requête
- **WHEN** le contexte hybride est construit
- **THEN** `limitations` ne contient pas cette valeur
- **AND** `items` est égal, élément par élément, à celui que rend le calcul de référence sans déduplication, gardé dans le test

#### Scenario: Doublon au-delà du budget
- **GIVEN** un classement dont le doublon de `S` arrive après que `maxDocuments` éléments ont été gardés
- **WHEN** le contexte hybride est construit
- **THEN** `truncated` vaut vrai et la limitation de doublon n'est pas rendue, aucun document n'ayant été écarté pour ce motif
