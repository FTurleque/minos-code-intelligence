## MODIFIED Requirements

### Requirement: Le MCP retire du sujet d'un commit les adresses et les lignes d'identité
`minos_git_activity` SHALL rendre dans `message` le seul sujet du commit. Il SHALL couper ce sujet à sa première ligne d'identité (étiquette finissant par `-by`, ou `By`, `Cc`, `From`, `Author`, `Co-author`, `Committer`) et remplacer par `[masked]` chaque mot du sujet, de la branche et du remote qui contient une adresse e-mail. Un nom écrit sans l'une de ces formes et les chemins de fichiers restent rendus ; la documentation SHALL le dire.

#### Scenario: Ligne d'identité dans le corps du message
- **GIVEN** un commit dont le message finit, après une ligne vide, par `Co-authored-by: Grace Test <grace@example.invalid>`
- **WHEN** `minos_git_activity` est appelé
- **THEN** `message` est le sujet seul, et la réponse ne contient ni « Grace Test » ni `example.invalid`

#### Scenario: Ligne d'identité repliée dans le sujet
- **GIVEN** un commit dont le message est `fix the lexer`, suivi sans ligne vide de `Signed-off-by: Grace Test <grace@example.invalid>`
- **WHEN** `minos_git_activity` est appelé
- **THEN** `message` vaut `fix the lexer [masked]`

#### Scenario: Adresse dans le sujet ou dans la branche
- **GIVEN** un sujet qui contient `ada@example.invalid` et une branche nommée `ada@example.invalid/fix`
- **WHEN** `minos_git_activity` est appelé
- **THEN** l'adresse est remplacée par `[masked]` dans le sujet, et `branch` vaut `[masked]`

#### Scenario: Identifiants dans l'adresse du remote
- **GIVEN** un remote `origin` dont l'URL porte un utilisateur, un mot de passe et un jeton
- **WHEN** `minos_git_activity` est appelé
- **THEN** `originRemote` est rendu sans aucune de ces valeurs

#### Scenario: Référence de version conservée
- **GIVEN** le sujet `bump lodash@4.17.21`
- **WHEN** le sujet est rendu pour le MCP
- **THEN** il est inchangé

#### Scenario: Chaque étiquette d'identité, sans adresse
- **GIVEN** les sujets `fix By: Ada Test`, `fix Cc: Ada Test`, `fix From: Ada Test`, `fix Author: Ada Test`, `fix Co-author: Ada Test` et `fix Committer: Ada Test`
- **WHEN** chaque sujet est rendu pour le MCP
- **THEN** chacun vaut `fix [masked]`

#### Scenario: Mot d'étiquette sans deux-points
- **GIVEN** le sujet `restore the author from the backup`
- **WHEN** le sujet est rendu pour le MCP
- **THEN** il est inchangé
