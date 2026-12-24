## MODIFIED Requirements

### Requirement: Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu
Le dépôt trouvé, directement ou en remontant, SHALL être analysé seulement si le propriétaire de son répertoire Git est celui que le système attribue aux fichiers que le processus MINOS crée. Sinon l'appel SHALL échouer par une erreur actionnable qui nomme le propriétaire attendu et celui trouvé, sans lire index ni objet, ni lancer de statut ; la configuration MAY être chargée avant. Si le propriétaire ne peut pas être lu, l'appel SHALL échouer (fail-closed) avec un message distinct.

#### Scenario: Dépôt parent d'un autre propriétaire
- **GIVEN** un dépôt parent dont le propriétaire diffère du propriétaire attendu (propriétaire injecté par le seam de test)
- **WHEN** `inspect` est appelé sur un sous-dossier
- **THEN** l'appel échoue avec un message contenant les deux propriétaires et aucun statut n'est calculé

#### Scenario: Propriétaire illisible
- **GIVEN** un système de fichiers dont la lecture du propriétaire lève une `IOException`
- **WHEN** `inspect` est appelé
- **THEN** l'appel échoue avec un message distinct de celui du propriétaire différent

#### Scenario: Dépôt appartenant à l'utilisateur
- **GIVEN** un dépôt créé par le processus de test à la racine du projet
- **WHEN** `inspect` est appelé
- **THEN** la vue du dépôt est renvoyée comme avant le changement
