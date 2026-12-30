## ADDED Requirements

### Requirement: minos compare rend les différences entre un snapshot conservé et l'actif
`minos compare <projet>` SHALL comparer le snapshot nommé par `--from`, ou à défaut l'historique le plus récent, au snapshot actif. Il SHALL rendre les deux identifiants, le nombre de symboles ajoutés, retirés, changés de fichier et à signature changée, et leur liste coupée à `--limit`, sans couper les nombres. Des différences SHALL NOT changer le code de sortie, qui vaut 0.

#### Scenario: Différences entre deux indexations
- **GIVEN** un projet réindexé après l'ajout d'une méthode, le retrait d'une classe et le changement des paramètres d'une autre méthode
- **WHEN** `minos compare <projet> --format json` est exécuté
- **THEN** la méthode ajoutée, la classe retirée et la signature changée figurent chacune dans leur liste, et la commande sort avec le code 0

#### Scenario: Symbole déplacé dans un autre fichier
- **GIVEN** une classe au même nom qualifié et à la même signature, dont le fichier a changé
- **WHEN** la comparaison est exécutée
- **THEN** elle figure parmi les symboles changés de fichier, avec les deux chemins relatifs, et ni parmi les ajoutés ni parmi les retirés

#### Scenario: Liste coupée
- **GIVEN** une comparaison de trois symboles ajoutés
- **WHEN** elle est exécutée avec `--limit 2`
- **THEN** deux entrées sont listées, le nombre d'ajouts vaut 3 et `truncated` vaut vrai

#### Scenario: Limite hors bornes
- **WHEN** `minos compare <projet> --limit 0` est exécuté
- **THEN** la commande sort avec le code 2, avant toute ouverture de `MINOS_HOME`

### Requirement: Un symbole déplacé de ligne n'est pas une différence
La comparaison SHALL apparier les symboles du projet par genre, nom qualifié, signature, fichier et nom, jamais par leur identifiant ni par leur position. Une clé portée par un nombre différent de symboles dans les deux snapshots SHALL être comptée comme ambiguë et SHALL NOT être appariée ni rendue comme ajout ou retrait.

#### Scenario: Toutes les lignes décalées
- **GIVEN** deux snapshots du même projet TypeScript, dont les positions du second sont toutes décalées d'une ligne et dont les identifiants de symbole diffèrent
- **WHEN** ils sont comparés
- **THEN** aucun symbole n'est ajouté, retiré, changé de fichier ni à signature changée
- **AND** le nombre de symboles comparés est supérieur à zéro

#### Scenario: Doublons en nombre différent
- **GIVEN** une clé portée par deux symboles dans le premier snapshot et par trois dans le second
- **WHEN** ils sont comparés
- **THEN** cette clé est comptée parmi les ambiguës et ne figure dans aucune liste de différences

### Requirement: Une comparaison de snapshots déclare ce qu'elle ne peut pas dire
Le rapport SHALL porter des limitations : corps modifié non détecté et relations non comparées, toujours ; symboles sans nom qualifié écartés, clés ambiguës, indexeur ou version différents, empreinte de fichiers absente, quand le cas se présente. Les symboles écartés SHALL être comptés. Sans les deux empreintes, la liste des fichiers changés SHALL être déclarée indisponible, jamais vide.

#### Scenario: Corps de méthode modifié
- **GIVEN** deux indexations autonomes entre lesquelles seul le corps d'une méthode a changé
- **WHEN** elles sont comparées
- **THEN** aucun symbole ne diffère, le fichier figure parmi les modifiés et les limitations disent que le corps n'est pas comparé

#### Scenario: Snapshot importé sans empreinte
- **GIVEN** un snapshot historique publié par `minos import-scip`, sans empreinte de fichiers
- **WHEN** il est comparé à l'actif
- **THEN** la partie des fichiers est rendue indisponible avec sa raison et la comparaison des symboles est rendue

#### Scenario: Variables locales
- **GIVEN** un snapshot qui contient des variables locales sans nom qualifié
- **WHEN** il est comparé
- **THEN** elles sont comptées comme non comparables et n'apparaissent dans aucune liste

### Requirement: Un snapshot qui n'est pas conservé est refusé explicitement
`minos compare` SHALL sortir avec le code 1 quand le snapshot demandé n'est pas conservé, a disparu pendant la lecture, est l'actif lui-même, ou quand aucun historique n'existe. Le message SHALL nommer la raison et les identifiants conservés, sans chemin absolu, et SHALL NOT rendre de comparaison partielle.

#### Scenario: Identifiant inconnu
- **GIVEN** un projet dont les snapshots conservés sont `s2` et `s3`
- **WHEN** `minos compare <projet> --from s1` est exécuté
- **THEN** la commande sort avec le code 1 et son message nomme `s2` et `s3`
- **AND** la sortie standard est vide

#### Scenario: Projet indexé une seule fois
- **GIVEN** un projet qui n'a que son snapshot actif
- **WHEN** `minos compare <projet>` est exécuté
- **THEN** la commande sort avec le code 1 et dit qu'aucun snapshot antérieur n'est conservé

#### Scenario: Snapshot effacé par la rétention pendant la lecture
- **GIVEN** un snapshot historique présent dans la liste puis effacé avant sa lecture
- **WHEN** la comparaison le lit
- **THEN** la commande sort avec le code 1 et le refus dit que le snapshot n'est plus conservé
