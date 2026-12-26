## ADDED Requirements

### Requirement: Le signal lexical hybride reconnaît les mots d'un identifiant composé
Le signal lexical d'une recherche hybride SHALL compter comme présent un terme de requête qui est un mot d'un identifiant composé du document. Les frontières lues sont `_`, le passage d'une minuscule ou d'un chiffre à une majuscule, et la fin d'une suite de majuscules suivie d'une minuscule. L'identifiant entier SHALL rester un terme, et la requête SHALL être segmentée comme le contenu. Le passage d'une lettre à un chiffre n'est pas lu.

#### Scenario: Identifiant en casse mixte
- **GIVEN** un corpus dont un seul document contient `GreetingService`
- **WHEN** la base lexicale est interrogée par « greeting service »
- **THEN** ce document est rendu avec un signal `LEXICAL` strictement positif

#### Scenario: Identifiant à soulignés
- **GIVEN** un corpus dont un seul document contient `greeting_service`
- **WHEN** la base lexicale est interrogée par « greeting service », puis par `GreetingService`
- **THEN** ce document est rendu les deux fois avec un signal `LEXICAL` strictement positif

#### Scenario: Suite de majuscules
- **GIVEN** un document qui contient `HTTPServerConfig`
- **WHEN** la base lexicale est interrogée par « http », par « server », puis par « config »
- **THEN** le document est rendu les trois fois

#### Scenario: Identifiant entier conservé
- **GIVEN** un document qui contient `GreetingService` et un autre qui ne contient que le mot `greeting`
- **WHEN** la base lexicale est interrogée par `GreetingService`
- **THEN** le premier a un signal lexical de 1.0 et précède le second

#### Scenario: Mot partiel refusé
- **GIVEN** un document qui contient `GreetingService`
- **WHEN** la base lexicale est interrogée par « greet », puis par « greeting »
- **THEN** la première requête ne compte aucun terme et garde le signal du calcul sans segmentation
- **AND** la seconde a un signal strictement supérieur

#### Scenario: Passage d'une lettre à un chiffre non lu
- **GIVEN** un document qui contient `sha256Hex`
- **WHEN** la base lexicale est interrogée par « 256 », puis par « sha256 », puis par « hex »
- **THEN** la première requête ne compte aucun terme et garde le signal du calcul sans segmentation
- **AND** les deux suivantes ont un signal strictement supérieur

### Requirement: La segmentation ne change pas le signal d'un texte sans identifiant composé
Pour un document et une requête qui ne contiennent aucun identifiant composé, le signal lexical SHALL être égal, au bit près, à celui que rend le calcul sans segmentation. Un mot d'un seul caractère issu de la segmentation SHALL NOT devenir un terme.

#### Scenario: Corpus sans identifiant composé
- **GIVEN** le corpus de classement des tests, réduit aux documents et requêtes sans `_` ni majuscule interne
- **WHEN** chaque requête est classée par le calcul de référence sans segmentation, gardé dans le test, puis par le calcul livré
- **THEN** les deux classements sont identiques octet pour octet, scores compris
- **AND** le corpus réduit n'est pas vide

#### Scenario: Mot d'un caractère
- **GIVEN** un document qui contient `xValue`
- **WHEN** la base lexicale est interrogée par « x », puis par « value »
- **THEN** la première requête est refusée ou ne rend rien, comme avant ce changement, et la seconde rend le document

#### Scenario: Accents et écritures sans casse
- **GIVEN** un document qui contient les mots « politique d'authentification » et un identifiant en écriture sans casse
- **WHEN** la base lexicale est interrogée par « authentification »
- **THEN** le document est rendu avec le même signal qu'avant ce changement
