## ADDED Requirements

### Requirement: L'explorateur décrit le score hybride du profil servi
L'API de l'explorateur SHALL nommer le score du profil `rank-fusion` par la valeur `HYBRID_RANK_FUSION_SCORE` de `scoreKind`, et garder `HYBRID_SCORE` pour le profil `linear`. La page SHALL décrire le score hybride d'après cette valeur, et SHALL NOT afficher les parts du profil `linear` pour un autre profil, ni avant d'avoir reçu un résultat.

#### Scenario: Profil par rang
- **GIVEN** une recherche hybride servie sous `rank-fusion`
- **WHEN** la page affiche les résultats
- **THEN** chaque résultat porte `scoreKind` à `HYBRID_RANK_FUSION_SCORE`, et la note dit que le score vient des rangs structuré et sémantique, sans pourcentage

#### Scenario: Profil linéaire
- **GIVEN** une recherche hybride servie sous `linear`
- **WHEN** la page affiche les résultats
- **THEN** chaque résultat porte `scoreKind` à `HYBRID_SCORE`, et la note donne les parts sémantique 50 %, lexical 35 % et graphe 15 %

#### Scenario: Avant toute recherche
- **GIVEN** la page ouverte, sans recherche lancée
- **WHEN** le choix du mode est lu
- **THEN** le mode hybride y est nommé sans pourcentage
