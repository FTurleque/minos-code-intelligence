## ADDED Requirements

### Requirement: Le document CHUNK d'une déclaration couvre son étendue quand elle est connue
Pour un symbole dont l'étendue est connue, le document `CHUNK` SHALL contenir les lignes de cette étendue, coupées au budget de tokens d'un `CHUNK`, et porter les lignes de début et de fin réellement rendues. La version des documents sémantiques SHALL valoir 2, de sorte qu'un index construit en version 1 soit reconstruit.

#### Scenario: Corps d'une méthode indexé
- **GIVEN** un snapshot où une méthode de 12 lignes a une étendue connue et dont le corps contient le mot `retryPolicy`, absent de sa signature
- **WHEN** les documents sémantiques sont construits
- **THEN** le `CHUNK` de cette méthode contient `retryPolicy` et ses lignes de début et de fin sont celles de l'étendue

#### Scenario: Étendue plus longue que le budget
- **GIVEN** une classe dont l'étendue dépasse le budget de tokens d'un `CHUNK`
- **WHEN** son document est construit
- **THEN** le contenu est coupé au budget et sa ligne de fin est la dernière ligne rendue, pas la fin de l'étendue

#### Scenario: Index de version 1 reconstruit
- **GIVEN** un index sémantique construit avec des documents de version 1
- **WHEN** l'état de l'index est lu par cette version
- **THEN** il n'est pas `READY` et la synchronisation suivante le reconstruit en version 2

### Requirement: L'absence d'étendue garde l'extrait actuel et se déclare
Pour un symbole sans étendue, le document `CHUNK` SHALL rester l'extrait de l'emplacement à deux lignes de contexte. Quand le snapshot actif ne porte aucune étendue, l'état de l'index sémantique SHALL déclarer la limitation `DECLARATION_EXTENTS_NOT_PROVIDED_CHUNKS_COVER_NAME_LINES_ONLY`.

#### Scenario: Symbole sans étendue
- **GIVEN** un snapshot où un symbole n'a pas d'étendue
- **WHEN** son `CHUNK` est construit
- **THEN** son contenu est identique à celui d'avant ce changement

#### Scenario: Snapshot sans aucune étendue
- **GIVEN** un snapshot de format 3, ou produit par un provider qui n'émet pas d'étendue
- **WHEN** l'état de l'index sémantique est lu
- **THEN** ses limitations contiennent `DECLARATION_EXTENTS_NOT_PROVIDED_CHUNKS_COVER_NAME_LINES_ONLY`

#### Scenario: Snapshot avec étendues
- **GIVEN** un snapshot où au moins un symbole a une étendue
- **WHEN** l'état de l'index sémantique est lu
- **THEN** cette limitation est absente
