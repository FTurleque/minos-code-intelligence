## ADDED Requirements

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
