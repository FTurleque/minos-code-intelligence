## MODIFIED Requirements

### Requirement: Le remote rendu ne contient ni identifiant ni chemin local
L'activité Git rendue par la CLI, l'API Java et le MCP SHALL rendre `originRemote` seulement pour une URL à schéma réseau connu et hôte, ou une forme SCP dont l'hôte n'est pas un nom de schéma, sans identifiants, requête ni fragment. Un hôte ou un chemin hors du jeu de caractères admis, dont `@` et `:` dans le chemin, SHALL faire taire l'adresse : `null` et `ORIGIN_REMOTE_NOT_DISCLOSED`. L'identité du dépôt SHALL NOT en dépendre.

#### Scenario: URL réseau à identifiants
- **GIVEN** un dépôt dont `remote.origin.url` vaut `https://user:secret@example.com/org/repo.git?token=x`
- **WHEN** l'activité Git est demandée
- **THEN** `originRemote` vaut `https://example.com/org/repo`

#### Scenario: URL non analysable à identifiants
- **GIVEN** un remote `https://user:p ss@example.com/org/repo.git`
- **WHEN** l'activité Git est demandée
- **THEN** `originRemote` est `null`, la limitation `ORIGIN_REMOTE_NOT_DISCLOSED` est présente et la sortie ne contient pas `p ss`

#### Scenario: Remote local
- **GIVEN** un remote `/srv/depots/repo.git`, `C:\depots\repo` ou `file:///srv/repo.git`
- **WHEN** l'activité Git est demandée
- **THEN** `originRemote` est `null` et la limitation `ORIGIN_REMOTE_NOT_DISCLOSED` est présente

#### Scenario: Forme SCP
- **GIVEN** un remote `git@github.com:org/repo.git`
- **WHEN** l'activité Git est demandée
- **THEN** `originRemote` vaut `github.com:org/repo`

#### Scenario: Identité inchangée
- **GIVEN** un dépôt à remote local connu avant ce changement
- **WHEN** son identité est recalculée
- **THEN** `repositoryId` est identique

#### Scenario: Valeur hors grammaire
- **GIVEN** des remotes hors grammaire, un par famille : schéma sans `//`, requête ou fragment sur une forme SCP, assistant de transport, séparateur d'identifiants dans un chemin, caractère de contrôle
- **WHEN** l'activité Git de chacun est demandée par la CLI, l'API Java et le MCP
- **THEN** `originRemote` est `null`, la limitation est présente et la sortie ne contient aucun fragment de l'adresse

#### Scenario: Formes courantes conservées
- **GIVEN** des remotes `ssh://git@example.com:2222/org/repo.git`, `https://example.com/groupe/sous-groupe/mon.projet_x.git` et `example.com:~equipe/repo.git`
- **WHEN** l'activité Git de chacun est demandée
- **THEN** chacun est rendu sans identifiant ni suffixe `.git`
