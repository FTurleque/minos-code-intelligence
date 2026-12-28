# Spec Delta

## ADDED Requirements

### Requirement: Le retour à une version antérieure est documenté avec ses conditions
Le guide d'installation SHALL porter une section de retour arrière qui nomme la sauvegarde PostgreSQL, le format des snapshots et l'index sémantique. La section arc42 08 SHALL y renvoyer et SHALL NOT affirmer que reprendre le JAR précédent suffit. `check-current-docs.py` SHALL échouer sinon, en nommant le fichier et l'élément en cause.

#### Scenario: Promesse sans condition
- **GIVEN** la section arc42 08 où la phrase « revenir au JAR précédent suffit » est remise
- **WHEN** l'auto-test de `check-current-docs.py` évalue cette copie
- **THEN** elle est refusée et l'erreur nomme la page

#### Scenario: Renvoi absent
- **GIVEN** la section arc42 08 sans le lien vers la section de retour arrière du guide
- **WHEN** le même auto-test évalue cette copie
- **THEN** elle est refusée

#### Scenario: Donnée oubliée dans la section
- **GIVEN** un guide dont la section de retour arrière ne nomme plus une des trois données, alors qu'une autre section la nomme encore
- **WHEN** le même auto-test évalue cette copie, une fois par donnée
- **THEN** chaque copie est refusée et l'erreur nomme la donnée absente

#### Scenario: Section absente ou en double
- **GIVEN** un guide sans la section de retour arrière, ou qui la porte deux fois
- **WHEN** le même auto-test évalue cette copie
- **THEN** elle est refusée ; l'absence n'est jamais lue comme une réussite

#### Scenario: Dépôt conforme
- **GIVEN** le guide et la page du dépôt
- **WHEN** `python scripts/docs/check-current-docs.py` est exécuté
- **THEN** il réussit

### Requirement: Les sections arc42 relues portent la date de leur relecture
Les sections arc42 01, 02, 03, 04, 07, 08 et 12 SHALL porter dans leur en-tête la date et le commit de leur dernière relecture contre le code. `check-current-docs.py` SHALL échouer quand cette ligne manque ou n'a pas la forme attendue, en nommant la page. Il SHALL NOT présenter cette date comme une preuve de l'exactitude de la page.

#### Scenario: Ligne absente
- **GIVEN** une des sept sections sans sa ligne de relecture
- **WHEN** l'auto-test de `check-current-docs.py` évalue cette copie, une fois par section
- **THEN** chaque copie est refusée et l'erreur nomme la page

#### Scenario: Date sans commit
- **GIVEN** une section dont la ligne de relecture ne cite aucun commit
- **WHEN** le même auto-test évalue cette copie
- **THEN** elle est refusée

#### Scenario: Limite écrite
- **GIVEN** `docs/developer/quality-gates.md`
- **WHEN** on lit la description du contrôle des documents courants
- **THEN** elle dit que la date ne prouve pas l'exactitude de la page
