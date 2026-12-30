# Spec Delta

## ADDED Requirements

### Requirement: L'aide générale nomme chaque commande publique acceptée
`minos --help` SHALL porter une ligne pour chaque commande publique que la CLI accepte, y compris celles que le lanceur traite avant la table des commandes et la projection sémantique. Un nom contenu dans un autre nom ou dans une description SHALL NOT compter comme sa ligne. Une commande interne SHALL NOT y figurer.

#### Scenario: Commandes traitées par le lanceur
- **GIVEN** une installation de MINOS
- **WHEN** `minos --help` est exécuté
- **THEN** la sortie porte une ligne `mcp`, une ligne `explorer serve` et une ligne `semantic projection`, et le code est 0
- **AND** `MINOS_HOME` n'est pas ouvert

#### Scenario: Commande acceptée sans ligne propre
- **GIVEN** une aide de test où la ligne `index` est retirée alors que `index-status` reste
- **WHEN** la vérification de l'aide lit cette copie
- **THEN** elle nomme `index` comme commande absente

#### Scenario: Ligne sans commande
- **GIVEN** une aide de test qui annonce une commande que la CLI n'accepte pas
- **WHEN** la même vérification lit cette copie
- **THEN** elle nomme cette ligne

#### Scenario: Commande interne
- **GIVEN** la commande interne du worker WSL2, acceptée par le lanceur
- **WHEN** `minos --help` est exécuté
- **THEN** la sortie ne la nomme pas
