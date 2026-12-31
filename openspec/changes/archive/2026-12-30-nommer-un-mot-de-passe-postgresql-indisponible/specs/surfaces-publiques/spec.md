## ADDED Requirements

### Requirement: Un refus de configuration PostgreSQL reste lisible en sortie publique
Un refus de la configuration PostgreSQL SHALL atteindre `minos doctor` et la ligne d'échec des autres commandes sous un code de cause ou un texte qui nomme le réglage en cause ou la règle non respectée, et SHALL NOT s'y réduire au nom d'une classe d'exception. Il SHALL NOT contenir la valeur du mot de passe, le chemin du fichier qui le porte ni l'URL. Le nom d'un paramètre d'URL refusé SHALL être retenu, sans masquer le reste, s'il ressemble à un secret ou n'est pas un nom simple suivi de `=`.

#### Scenario: Fichier de mot de passe absent, par doctor
- **GIVEN** un `MINOS_HOME` configuré pour PostgreSQL dont le fichier de mot de passe désigné n'existe pas
- **WHEN** `minos doctor` est exécuté en texte, puis en JSON
- **THEN** la cause rendue vaut `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE`, le verdict `ACTION_REQUIRED` et le code de sortie 1
- **AND** aucune sortie ne contient `IOException`, ni le chemin de ce fichier

#### Scenario: Autre commande
- **GIVEN** la même configuration, puis une configuration sans aucun mot de passe
- **WHEN** `minos project list` est exécuté sur chacune
- **THEN** la sortie d'erreur contient `MINOS bootstrap failed` et respectivement `POSTGRES_CREDENTIAL_FILE_UNAVAILABLE` et `POSTGRES_CREDENTIAL_MISSING`, et la sortie standard est vide

#### Scenario: URL sans le préfixe attendu
- **GIVEN** une URL PostgreSQL qui commence par `postgresql://`
- **WHEN** `minos doctor` est exécuté
- **THEN** la sortie d'erreur nomme `MINOS_POSTGRES_URL` et le défaut de préfixe, sans recopier l'URL

#### Scenario: Serveur externe sans vérification TLS
- **GIVEN** une URL PostgreSQL qui désigne un serveur externe sans `sslmode=verify-full`
- **WHEN** `minos doctor` est exécuté
- **THEN** la sortie d'erreur contient `sslmode=verify-full` et ne contient ni l'URL ni le nom du serveur

#### Scenario: Paramètre d'URL au nom sensible
- **GIVEN** une URL PostgreSQL qui porte un paramètre `password`, puis une autre qui porte le paramètre `inconnu`
- **WHEN** `minos doctor` est exécuté sur chacune
- **THEN** la sortie d'erreur nomme `MINOS_POSTGRES_URL` et un paramètre refusé dans les deux cas
- **AND** elle ne donne ni le nom ni la valeur du premier, et donne le nom du second

#### Scenario: Paramètre d'URL sans la forme d'un nom
- **GIVEN** des URL PostgreSQL dont la requête porte un segment sans `=`, puis un nom qui contient `%`, `-` ou `.`, ou qui commence par un chiffre
- **WHEN** la politique d'URL les examine
- **THEN** chaque refus nomme `MINOS_POSTGRES_URL` et un paramètre refusé, et porte `(name withheld)` à la place du segment
