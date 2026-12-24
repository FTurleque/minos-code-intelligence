## MODIFIED Requirements

### Requirement: pgAdmin est un service optionnel publié sur la seule boucle locale
Le runtime Docker SHALL fournir pgAdmin comme un service hors profil par défaut, publié uniquement sur la boucle locale de l'hôte. PostgreSQL SHALL rester non publié. Les mots de passe SHALL provenir de fichiers privés hors du dépôt.

#### Scenario: Installation sans pgAdmin
- **GIVEN** une installation Docker démarrée sans service optionnel qui publie un port
- **WHEN** les conteneurs et les ports publiés sont listés
- **THEN** aucun conteneur pgAdmin n'existe et aucun port n'est publié

#### Scenario: pgAdmin activé
- **GIVEN** le profil `pgadmin` activé sans le profil `explorer`
- **WHEN** les ports publiés sont listés
- **THEN** le seul port publié est celui de pgAdmin, lié à `127.0.0.1`
- **AND** `minos-postgres` ne publie aucun port

#### Scenario: pgAdmin et explorateur activés
- **GIVEN** les profils `pgadmin` et `explorer` activés
- **WHEN** les ports publiés sont listés
- **THEN** pgAdmin et l'explorateur publient chacun un port, lié à `127.0.0.1`
- **AND** aucun autre service ne publie de port

#### Scenario: Secret absent
- **GIVEN** le profil `pgadmin` activé sans fichier de mot de passe
- **WHEN** le service est démarré
- **THEN** le démarrage échoue en nommant la variable manquante
