## MODIFIED Requirements

### Requirement: Le remote rendu ne contient ni identifiant ni chemin local
L'activité Git rendue par la CLI, l'API Java et le MCP SHALL rendre `originRemote` seulement pour une URL `https`, `http`, `ssh` ou `git` à hôte et chemin, ou une forme SCP, sans identifiants, requête ni fragment. SHALL donner `null` et `ORIGIN_REMOTE_NOT_DISCLOSED` : un caractère non admis, un hôte SCP d'une liste fermée de noms, plus de 2 048 caractères, ou un hôte de boucle locale hors `http(s)`. L'identité du dépôt SHALL NOT dépendre de cette règle.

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
- **GIVEN** des remotes hors grammaire, un par famille : schéma sans `//`, requête ou fragment sur une forme SCP, assistant de transport, séparateur d'identifiants dans un chemin, caractère de contrôle, valeur de plus de 2 048 caractères
- **WHEN** l'activité Git de chacun est demandée par la CLI, l'API Java et le MCP
- **THEN** `originRemote` est `null`, la limitation est présente et la sortie ne contient aucun fragment de l'adresse

#### Scenario: Boucle locale
- **GIVEN** les remotes `ssh://git@localhost/srv/repo.git`, `127.0.0.1:/srv/repo.git` et `http://localhost:3000/org/repo.git`
- **WHEN** l'activité Git de chacun est demandée par la CLI, l'API Java et le MCP
- **THEN** les deux premiers donnent `null` et la limitation, et le troisième `http://localhost:3000/org/repo`

#### Scenario: Formes courantes conservées
- **GIVEN** des remotes `ssh://git@example.com:2222/org/repo.git`, `https://example.com/groupe/sous-groupe/mon.projet_x.git` et `example.com:~equipe/repo.git`
- **WHEN** l'activité Git de chacun est demandée
- **THEN** chacun est rendu sans identifiant ni suffixe `.git`
