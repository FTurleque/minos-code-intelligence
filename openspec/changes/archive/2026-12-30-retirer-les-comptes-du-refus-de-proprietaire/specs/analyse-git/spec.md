## MODIFIED Requirements

### Requirement: Le propriétaire du dépôt trouvé est contrôlé avant toute lecture de son contenu
Le dépôt trouvé SHALL être analysé seulement si le propriétaire de son répertoire Git est celui des fichiers que crée le processus. Sinon l'appel SHALL échouer par une erreur qui dit quoi faire et SHALL NOT nommer aucun compte, sans lire index ni objet, ni lancer de statut ; la configuration MAY être chargée avant. Un propriétaire illisible SHALL échouer avec un message distinct.

#### Scenario: Dépôt parent d'un autre propriétaire
- **GIVEN** un dépôt parent dont le propriétaire diffère du propriétaire attendu (propriétaire injecté par le seam de test)
- **WHEN** `inspect` est appelé sur un sous-dossier
- **THEN** l'appel échoue par un message qui demande de changer le propriétaire, sans aucun nom de compte, et aucun statut n'est calculé

#### Scenario: Propriétaire illisible
- **GIVEN** un système de fichiers dont la lecture du propriétaire lève une `IOException`
- **WHEN** `inspect` est appelé
- **THEN** l'appel échoue avec un message distinct de celui du propriétaire différent

#### Scenario: Dépôt appartenant à l'utilisateur
- **GIVEN** un dépôt créé par le processus de test à la racine du projet
- **WHEN** `inspect` est appelé
- **THEN** la vue du dépôt est renvoyée comme avant le changement
