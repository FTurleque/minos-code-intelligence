## ADDED Requirements

### Requirement: La vue compacte du contexte hybride ne rend que ce qui sert à lire le code
La vue compacte SHALL rendre, pour chaque élément, le genre, le fichier, les lignes de déclaration, les identifiants de symboles, le contenu et l'état tronqué, dans l'ordre du classement. L'enveloppe SHALL porter une seule fois les limitations et, si un élément est rendu, le mode de classement. La vue SHALL NOT rendre la requête, les clés stables, les scores ni les signaux.

#### Scenario: Champs d'un élément
- **GIVEN** un projet indexé et une requête qui rend au moins un extrait
- **WHEN** le contexte est demandé en vue compacte
- **THEN** l'élément porte `kind`, `fileId`, `startLine`, `endLine`, `symbolIds`, `content` et `truncated`, et aucun autre champ

#### Scenario: Aucun résultat
- **GIVEN** une requête sans aucun document classé
- **WHEN** le contexte est demandé en vue compacte
- **THEN** `items` est vide, `rankingMode` est absent, et les limitations sont rendues

#### Scenario: Symbole utilisable ensuite
- **GIVEN** un élément compact dont `symbolIds` n'est pas vide
- **WHEN** l'un de ces identifiants est passé à `minos_symbol_context`
- **THEN** l'outil reconnaît le symbole

#### Scenario: Limitations conservées
- **GIVEN** un projet sans index sémantique
- **WHEN** le contexte est demandé dans les deux vues
- **THEN** la vue compacte porte toutes les limitations de la vue complète

### Requirement: La vue compacte ne réunit que des extraits dont les lignes communes sont identiques
La vue compacte SHALL réunir deux extraits `CHUNK` du même fichier quand leurs lignes se recouvrent et que chaque ligne commune porte le même texte. L'élément réuni SHALL garder la place du mieux classé, tous les identifiants de symboles et l'étendue des deux déclarations. Elle SHALL NOT réunir des extraits tronqués, dont les lignes exactes sont inconnues, ou dont la réunion dépasse `maxTokensPerDocument`.

#### Scenario: Déclarations voisines
- **GIVEN** deux méthodes déclarées aux lignes 10 et 12 d'un même fichier, dont les extraits couvrent les lignes 8 à 12 et 10 à 14
- **WHEN** le contexte compact est construit
- **THEN** un seul élément est rendu, chaque ligne de 8 à 14 y figure une fois, `startLine` vaut 10, `endLine` 12, et `symbolIds` porte les deux symboles

#### Scenario: Lignes communes différentes
- **GIVEN** deux extraits du même fichier dont une ligne commune n'a pas le même texte
- **WHEN** le contexte compact est construit
- **THEN** deux éléments sont rendus, chacun avec son contenu

#### Scenario: Extraits qui se touchent sans se recouvrir
- **GIVEN** deux extraits qui couvrent les lignes 8 à 12 et 13 à 17 du même fichier
- **WHEN** le contexte compact est construit
- **THEN** deux éléments sont rendus

#### Scenario: Extrait en fin de fichier
- **GIVEN** un extrait dont le nombre de lignes ne correspond pas à sa déclaration et à ses lignes de contexte
- **WHEN** le contexte compact est construit
- **THEN** il est rendu seul, sans perte de contenu

#### Scenario: Réunion au-delà du budget d'un élément
- **GIVEN** deux extraits qui se recouvrent, dont la réunion dépasse `maxTokensPerDocument`
- **WHEN** le contexte compact est construit
- **THEN** deux éléments sont rendus

### Requirement: Le budget de la vue compacte borne toute la réponse
En vue compacte, l'estimation en tokens de la réponse JSON entière, hors son propre compteur, SHALL NOT dépasser `maxTokens`. Les derniers éléments du classement SHALL être retirés d'abord, puis le contenu du premier raccourci, et la réponse SHALL alors porter `truncated` à vrai. Un budget qui ne contient pas même l'enveloppe SHALL être refusé avec le minimum nécessaire.

#### Scenario: Budget serré
- **GIVEN** une requête dont la réponse compacte complète dépasse `maxTokens`
- **WHEN** le contexte est demandé en vue compacte
- **THEN** l'estimation du JSON rendu est au plus `maxTokens`, `truncated` vaut vrai, et les éléments rendus sont les premiers du classement

#### Scenario: Budget suffisant
- **GIVEN** une requête dont la vue complète n'est pas tronquée, et dont la réponse compacte entière tient dans `maxTokens`
- **WHEN** le contexte est demandé en vue compacte
- **THEN** aucun élément n'est retiré et `truncated` vaut faux

#### Scenario: Enveloppe trop grande
- **GIVEN** un `maxTokens` admis, mais inférieur à l'enveloppe sans élément
- **WHEN** le contexte est demandé en vue compacte
- **THEN** la demande est refusée comme erreur d'usage, avec le minimum nécessaire à cette requête

### Requirement: La vue compacte n'est livrée que sur un gain mesuré
La vue compacte SHALL NOT être publiée tant que le dépôt ne porte pas, pour chaque fournisseur de vecteurs de référence, un rapport sur la partition réservée du corpus gelé montrant une réduction médiane d'au moins 20 % de la réponse et une perte de rappel d'au plus 2 points face à la vue complète, à arguments égaux. Un contrôle de fusion SHALL refuser une vue publiée sans ces rapports.

#### Scenario: Bornes atteintes
- **GIVEN** des rapports à 20,0 % de réduction et 2,0 points de rappel perdus
- **WHEN** `python scripts/quality/check-retrieval-corpus.py` est exécuté avec la vue publiée
- **THEN** le code est 0

#### Scenario: Gain insuffisant
- **GIVEN** un rapport à 19,9 % de réduction
- **WHEN** le contrôle est exécuté avec la vue publiée
- **THEN** le code est non nul et la réduction mesurée est nommée

#### Scenario: Rappel trop dégradé
- **GIVEN** un rapport à 2,1 points de rappel perdus
- **WHEN** le contrôle est exécuté avec la vue publiée
- **THEN** le code est non nul et la perte mesurée est nommée

#### Scenario: Rapport absent
- **GIVEN** la vue publiée et un seul fournisseur mesuré
- **WHEN** le contrôle est exécuté
- **THEN** le code est non nul et le fournisseur manquant est nommé
