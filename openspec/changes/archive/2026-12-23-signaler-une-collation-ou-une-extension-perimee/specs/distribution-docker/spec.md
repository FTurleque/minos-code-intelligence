## ADDED Requirements

### Requirement: Un écart de collation ou d'extension du PostgreSQL géré est signalé
Les actions `Status` et `Start` du runtime Docker SHALL comparer, sur le PostgreSQL géré en marche, la version de collation enregistrée à celle de l'image et la version installée de `vector` à celle de l'image. Un écart SHALL afficher un avertissement qui nomme les deux versions et la section de reprise. La lecture SHALL NOT modifier la base, exposer un secret ni faire échouer l'action.

#### Scenario: Collation périmée
- **GIVEN** une doublure de `docker` dont la requête rend une collation 2.36 et une image 2.41
- **WHEN** le test du script exécute `Status`, puis `Start`
- **THEN** chaque sortie avertit, nomme 2.36 et 2.41 et renvoie à `docs/user/docker-runtime.md`

#### Scenario: Extension périmée
- **GIVEN** une doublure dont la requête rend `vector` 0.8.7 installée et 1.0.0 disponible
- **WHEN** le même test est exécuté
- **THEN** la sortie avertit et nomme 0.8.7 et 1.0.0

#### Scenario: Versions égales
- **GIVEN** une doublure dont toutes les versions sont égales
- **WHEN** le même test est exécuté
- **THEN** la sortie ne porte aucun avertissement de version

#### Scenario: Lecture impossible
- **GIVEN** une doublure dont la requête échoue avec un message qui contient un mot de passe
- **WHEN** le même test est exécuté
- **THEN** l'action se termine normalement, dit que la vérification n'a pas eu lieu et n'affiche pas ce message

#### Scenario: Aucun PostgreSQL géré
- **GIVEN** un runtime à stockage local, puis un runtime relié à un serveur externe
- **WHEN** le même test est exécuté
- **THEN** aucune requête n'est lancée
