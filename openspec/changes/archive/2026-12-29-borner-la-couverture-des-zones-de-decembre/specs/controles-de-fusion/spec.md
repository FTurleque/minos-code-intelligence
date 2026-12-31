## MODIFIED Requirements

### Requirement: Les zones créées après la mesure de référence sont sous un scope nominatif
Le gate JaCoCo SHALL évaluer un scope nominatif pour le module de l'explorateur sémantique, pour la voie d'indexation WSL2, pour la projection 2D, pour la fraîcheur et l'impact, pour les règles d'architecture et pour l'activité Git, chacun avec un plancher de lignes et de branches tiré d'une mesure citée du rapport agrégé de la CI. Il SHALL échouer quand un préfixe de ces scopes ne désigne plus aucune classe du rapport, et SHALL NOT laisser le scope `global` seul juge de ces zones.

#### Scenario: Les trois scopes sont évalués
- **GIVEN** un rapport agrégé produit par `./mvnw -B -ntp verify`
- **WHEN** `python scripts/quality/check-jacoco.py` est exécuté
- **THEN** `jacoco-gate.json` contient `explorer-surface`, `wsl-lane` et `semantic-projection` avec leur mesure et leur plancher pour le système courant

#### Scenario: Les tests d'une zone disparaissent
- **GIVEN** un rapport où la couverture des classes de `com/minos/explorer/` est tombée sous le plancher du scope alors que `global` respecte le sien
- **WHEN** le gate est exécuté
- **THEN** il se termine avec le code 1 et nomme `explorer-surface`, la mesure et le plancher

#### Scenario: Une zone est renommée sans son scope
- **GIVEN** un rapport où aucune classe ne commence par `com/minos/runtime/local/wsl/`
- **WHEN** le gate est exécuté
- **THEN** il échoue en nommant le préfixe mort du scope `wsl-lane`

#### Scenario: Déclaration retirée du gate
- **GIVEN** une copie de la table des scopes privée de `semantic-projection`
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` l'évalue
- **THEN** le cas correspondant de l'auto-test échoue en nommant le scope manquant

#### Scenario: Les zones de décembre 2026 sont évaluées
- **GIVEN** un rapport agrégé produit par `./mvnw -B -ntp verify`
- **WHEN** `python scripts/quality/check-jacoco.py` est exécuté
- **THEN** `jacoco-gate.json` contient `snapshot-change-analysis`, `architecture-rules` et `git-activity-rendering` avec leur mesure et leur plancher pour le système courant

#### Scenario: Une zone de décembre perd son scope
- **GIVEN** trois copies de la table des scopes, chacune privée d'un de ces trois scopes
- **WHEN** l'auto-test du gate les évalue
- **THEN** chaque copie est refusée, message nommant le scope manquant

#### Scenario: Le lecteur de règles perd son plancher
- **GIVEN** une copie de la table où le lecteur du fichier de règles d'architecture n'a plus de plancher de classe
- **WHEN** l'auto-test du gate l'évalue
- **THEN** elle est refusée, message nommant `architecture-rules` et la classe

## ADDED Requirements

### Requirement: Les classes qui masquent une identité ou lisent le compte du processus gardent un plancher de couverture minimal
Le masque d'identité, la grammaire des remotes rendus, la lecture du propriétaire des fichiers neufs et celle du compte du processus SHALL chacun porter un plancher de classe, jugé sur chaque système où leur scope l'est et au moins égal au minimum que le gate déclare pour la classe. Un plancher absent ou inférieur à ce minimum, ou une classe retirée de son scope, MUST faire échouer l'auto-test du gate, message nommant le scope et la classe.

#### Scenario: Table réelle
- **GIVEN** la table des scopes du dépôt
- **WHEN** `python scripts/quality/check-jacoco.py --self-test` est exécuté
- **THEN** il réussit : les quatre classes sont déclarées, avec un plancher de lignes et de branches au moins égal à leur minimum

#### Scenario: Plancher retiré
- **GIVEN** quatre copies de la table, chacune privée du plancher d'une de ces classes
- **WHEN** l'auto-test les juge
- **THEN** chaque copie est refusée, message nommant le scope et la classe sans plancher

#### Scenario: Classe retirée du scope
- **GIVEN** quatre copies de la table, chacune sans l'une de ces classes, ni dans les préfixes ni dans les planchers
- **WHEN** l'auto-test les juge
- **THEN** chaque copie est refusée, message nommant la classe non déclarée

#### Scenario: Plancher abaissé
- **GIVEN** quatre copies de la table où le plancher d'une de ces classes vaut 0,10 en lignes et en branches
- **WHEN** l'auto-test les juge
- **THEN** chaque copie est refusée pour chacun des deux compteurs, message nommant le plancher et le minimum

#### Scenario: Érosion cachée par le scope
- **GIVEN** un rapport où le scope respecte son plancher et où le masque d'identité est sous le sien
- **WHEN** `python scripts/quality/check-jacoco.py` le juge
- **THEN** il se termine avec le code 1 et nomme la classe, sa mesure et son plancher
