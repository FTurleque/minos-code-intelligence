## ADDED Requirements

### Requirement: La négociation retient un provider qualifié pour chaque langage ou refuse l'indexation
Pour chaque langage découvert, la négociation SHALL retenir le provider compatible de plus haute priorité, à égalité par ordre d'identifiant. Elle SHALL écarter avec un motif distinct un provider expérimental non autorisé, un système de build non qualifié ou des capacités requises manquantes. Un langage non couvert SHALL faire refuser l'indexation avant tout run, en le nommant.

#### Scenario: Deux providers compatibles
- **GIVEN** un projet Java Maven et deux providers compatibles de priorités 10 et 20
- **WHEN** la négociation est exécutée (`IndexerRegistryTest`)
- **THEN** seul le provider de priorité 20 est retenu, l'autre est évalué `NOT_SELECTED_LOWER_PRIORITY`

#### Scenario: Système de build ou capacité non couverts
- **GIVEN** un projet Java Maven, un provider qualifié pour NPM seulement et un provider sans la capacité `REFERENCES`
- **WHEN** la négociation est exécutée
- **THEN** les motifs sont `REJECTED_BUILD_SYSTEM` et `REJECTED_MISSING_CAPABILITIES`, et `JAVA` est un langage non couvert

#### Scenario: Provider expérimental
- **GIVEN** un seul provider compatible, de qualification expérimentale
- **WHEN** la négociation est exécutée sans autorisation des providers expérimentaux, puis avec
- **THEN** il est écarté avec le motif `REJECTED_EXPERIMENTAL`, puis retenu

#### Scenario: Langage sans provider qualifié
- **GIVEN** un projet Java enregistré et aucun provider qualifié
- **WHEN** l'indexation est demandée (`ProjectIndexingUseCaseTest`)
- **THEN** elle échoue avec `no qualified provider covers languages: [JAVA]`
- **AND** aucun provider n'est lancé
