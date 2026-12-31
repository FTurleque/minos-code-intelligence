# Spec Delta

## ADDED Requirements

### Requirement: Une dérogation OSV mal formée est refusée à chaque pull request
Un gate statique SHALL refuser un `osv-scanner.toml` versionné qui est illisible, qui n'a dans son dossier aucun verrou que le gate sait lire, ou qui contient autre chose que des entrées `[[IgnoredVulns]]` ayant chacune un avis non répété, une raison et une date d'échéance. Le refus SHALL nommer le fichier et l'entrée. Le gate SHALL NOT juger si l'échéance est proche ou passée.

#### Scenario: Dérogation incomplète ou trop large
- **GIVEN** une arborescence de test où une entrée n'a pas d'échéance, n'a pas de raison, répète un avis, ou prend la forme `[[PackageOverrides]]`
- **WHEN** `python scripts/quality/test_check_osv_waivers.py` est exécuté
- **THEN** chaque cas constate un refus, code 1, qui nomme le fichier et l'entrée

#### Scenario: Fichier illisible ou sans verrou
- **GIVEN** un `osv-scanner.toml` qui n'est pas du TOML, ou placé dans un dossier sans verrou npm ni verrou Gradle
- **WHEN** le même auto-test est exécuté
- **THEN** chaque cas constate un refus qui nomme le fichier

#### Scenario: Échéance passée sur une pull request
- **GIVEN** une dérogation bien formée dont l'échéance est passée
- **WHEN** le même auto-test lance le gate sans le mode veille
- **THEN** le gate réussit et n'interroge aucun service

#### Scenario: Dépôt conforme
- **GIVEN** le dépôt réel
- **WHEN** `python scripts/quality/check-osv-waivers.py` est exécuté
- **THEN** il réussit et affiche le nombre de fichiers et de dérogations lus

### Requirement: La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile
La veille hebdomadaire SHALL échouer quand une dérogation d'un `osv-scanner.toml` arrive à échéance dans 21 jours ou moins, ou quand OSV ne rend plus son avis pour aucune version des verrous de son dossier. Sa sortie SHALL nommer le fichier, l'avis et la cause. Un service injoignable SHALL être un échec distinct d'une alerte, jamais lu comme « avis disparu ».

#### Scenario: Échéance à la borne
- **GIVEN** une dérogation dont l'avis est toujours rendu et dont l'échéance est dans exactement 21 jours
- **WHEN** `python scripts/quality/test_check_osv_waivers.py` lance la veille avec des réponses simulées
- **THEN** la veille échoue avec le code 1 et nomme le fichier, l'avis et la date

#### Scenario: Échéance au-delà de la borne
- **GIVEN** la même dérogation, dont l'échéance est dans 22 jours
- **WHEN** le même auto-test est exécuté
- **THEN** la veille réussit et liste la dérogation avec sa date

#### Scenario: Avis qui ne vise plus rien
- **GIVEN** des réponses simulées où l'avis n'est rendu pour aucune version des verrous du dossier, mais l'est pour un verrou d'un autre dossier
- **WHEN** le même auto-test est exécuté
- **THEN** la veille échoue avec le code 1 et dit de retirer la dérogation

#### Scenario: Service injoignable
- **GIVEN** une interrogation qui échoue
- **WHEN** le même auto-test est exécuté
- **THEN** la veille se termine avec le code 2, dit qu'aucun verdict n'est rendu sur l'utilité des dérogations, affiche celles dont l'échéance est proche et ne demande d'en retirer aucune
