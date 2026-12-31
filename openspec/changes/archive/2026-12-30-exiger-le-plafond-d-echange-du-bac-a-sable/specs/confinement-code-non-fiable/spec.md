## ADDED Requirements

### Requirement: Le plafond d'échange d'un job Linux est tenu ou l'hôte est refusé
Le cgroup d'un provider SHALL recevoir `memory.swap.max` à `0`, relu depuis le noyau avant tout lancement. Quand le fichier manque, que l'écriture échoue ou que la valeur relue diffère, MINOS SHALL refuser la frontière et SHALL NOT lancer de provider.

#### Scenario: Plafond posé et relu
- **GIVEN** un cgroup qui expose `memory.swap.max`
- **WHEN** les limites du job sont appliquées
- **THEN** le fichier vaut `0`

#### Scenario: Hôte sans ce contrôle
- **GIVEN** un cgroup sans `memory.swap.max`
- **WHEN** les limites du job sont appliquées
- **THEN** la frontière est refusée en nommant le fichier

#### Scenario: Écriture impossible
- **GIVEN** un `memory.swap.max` qui refuse l'écriture
- **WHEN** les limites du job sont appliquées
- **THEN** la frontière est refusée
