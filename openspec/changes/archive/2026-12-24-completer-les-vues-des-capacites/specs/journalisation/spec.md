## MODIFIED Requirements

### Requirement: Le journal privé reçoit la pile d'un échec interne sans chemin absolu ni secret
Journal activé, chaque échec interne SHALL, dans les bornes du journal, y ajouter une entrée : horodatage UTC, surface, opération, référence, classes de la chaîne de causes et trames (classe, méthode, fichier source, ligne). Un message d'exception SHALL n'y figurer que si la politique publique de redaction ne le juge pas sensible ; sinon il est remplacé par un texte fixe. L'entrée SHALL NOT contenir de valeur d'argument de l'appelant.

#### Scenario: Pile conservée sous la référence de la ligne stderr
- **GIVEN** le journal activé et un outil MCP qui échoue en interne
- **WHEN** l'outil est appelé
- **THEN** le journal contient une entrée dont la référence est celle de la ligne stderr, avec la chaîne des classes et les trames de la cause racine

#### Scenario: Message sensible retenu
- **GIVEN** le journal activé et une exception dont le message contient un chemin absolu, un mot de passe et une chaîne de connexion
- **WHEN** l'échec est journalisé
- **THEN** l'entrée ne contient aucune de ces valeurs et porte le texte fixe de retenue
- **AND** le contenu du fichier ne contient ni la racine du répertoire temporaire du test ni le nom de l'utilisateur

#### Scenario: Message non sensible conservé
- **GIVEN** le journal activé et une exception dont le message est `limit must be positive`
- **WHEN** l'échec est journalisé
- **THEN** l'entrée contient ce message

### Requirement: Le journal privé est borné en nombre d'entrées et en profondeur
Le journal privé SHALL garder un fichier par échec et un nombre maximal fixe d'entrées ; au-delà, les plus anciennes SHALL être supprimées. Il SHALL écrire au plus 60 entrées par minute et signaler une fois par fenêtre que les suivantes sont abandonnées (SEC-0084). Une entrée SHALL borner le nombre de causes et de trames écrites et dire ce qui a été omis.

#### Scenario: Purge à la borne
- **GIVEN** le journal activé avec un nombre maximal d'entrées réduit par le test
- **WHEN** plus d'échecs que cette borne sont journalisés
- **THEN** le dossier du journal ne contient pas plus d'entrées que la borne, et ce sont les plus récentes

#### Scenario: Rafale d'échecs
- **GIVEN** le journal activé et plus de 60 échecs internes dans la même minute
- **WHEN** ils sont journalisés
- **THEN** 60 entrées sont écrites, un avertissement signale l'abandon des suivantes, et l'écriture reprend à la fenêtre suivante

#### Scenario: Pile très profonde
- **GIVEN** une exception dont la pile dépasse la borne de trames
- **WHEN** l'échec est journalisé
- **THEN** l'entrée s'arrête à la borne et indique le nombre de trames omises
