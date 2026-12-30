## MODIFIED Requirements

### Requirement: Le masque reconnaît une adresse ponctuée, à domaine littéral ou versionné
Le texte rendu par `minos_git_activity` SHALL masquer aussi une adresse dont la partie avant `@` est suivie ou entourée de ponctuation (accolades, chevrons, parenthèses, crochets, virgule, point, guillemets) devant un domaine d'au moins deux labels sans `_`, ou dont le domaine est un littéral entre crochets. Une version suivie d'un nom de domaine SHALL être masquée ; une référence de paquet versionnée SHALL rester rendue.

#### Scenario: Partie locale entre signes
- **GIVEN** les sujets `cc {ada,grace}@example.invalid` et `thank <ada>@example.invalid`
- **WHEN** ils sont rendus pour le MCP
- **THEN** chaque adresse, partie locale comprise, vaut `[masked]`

#### Scenario: Domaine littéral ou versionné
- **GIVEN** les sujets `from ada@[192.168.10.20]` et `from ada@10.1.2-mail.example.invalid`
- **WHEN** ils sont rendus
- **THEN** chacun vaut `from [masked]`

#### Scenario: Références gardées
- **GIVEN** un sujet avec `kit@2.0.0-beta.1` et `@types/node@20`
- **WHEN** il est rendu
- **THEN** il est inchangé

#### Scenario: Annotation après deux-points ou point-virgule
- **GIVEN** un sujet `fix(core):@annotation.name`
- **WHEN** il est rendu
- **THEN** il est inchangé
