## ADDED Requirements

### Requirement: Le contexte hybride annonce la taille de sa réponse entière
La réponse de `minos_hybrid_context` et de `minos ide hybrid-context` SHALL porter `estimatedResponseTokens`, l'estimation en tokens de la forme JSON canonique de la réponse, sans ce champ. `usedTokens` et `maxTokens` SHALL garder leur sens dans la vue complète.

#### Scenario: Vue complète
- **GIVEN** un projet indexé
- **WHEN** le contexte est demandé sans argument `view`
- **THEN** la réponse est celle d'avant ce changement, plus `estimatedResponseTokens`
- **AND** cette valeur est égale à l'estimation du JSON canonique dont ce champ est retiré

#### Scenario: Même valeur sur deux surfaces
- **GIVEN** la même requête et les mêmes budgets
- **WHEN** elle passe par le MCP, puis par la CLI en JSON
- **THEN** `estimatedResponseTokens` a la même valeur

### Requirement: La vue compacte du contexte hybride s'obtient sur demande
Le MCP SHALL accepter `view` avec `full` ou `compact`, et la CLI `--view` avec les mêmes valeurs ; l'absence SHALL valoir `full`. Une autre valeur SHALL être refusée comme erreur d'usage. L'API Java SHALL offrir la vue compacte par une interface distincte, sans ajouter de composant aux records publiés ni de méthode aux interfaces existantes.

#### Scenario: Vue demandée
- **GIVEN** un projet indexé
- **WHEN** `minos_hybrid_context` est appelé avec `view` à `compact`
- **THEN** la réponse porte `view` à `compact` et les éléments compacts

#### Scenario: Valeur inconnue
- **GIVEN** un appel avec `view` à `short`
- **WHEN** l'outil est exécuté
- **THEN** il est refusé avec les deux valeurs admises, sans requête exécutée

#### Scenario: Client Java existant
- **GIVEN** une implémentation de `SemanticCodeIntelligenceApi` et un appel du constructeur de `HybridContextDto` écrits avant ce changement
- **WHEN** ils sont recompilés
- **THEN** ils compilent sans modification

#### Scenario: Mêmes éléments sur trois surfaces
- **GIVEN** la même requête et les mêmes budgets
- **WHEN** la vue compacte est demandée au MCP, à la CLI et à l'API Java
- **THEN** les éléments, leur ordre et les limitations sont identiques
