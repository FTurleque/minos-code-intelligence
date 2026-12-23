## ADDED Requirements

### Requirement: Une preuve de dossier désigne une définition unique
Dans un dossier de capacité, le membre d'une preuve `chemin#membre` SHALL être défini sous ce nom exact dans le fichier cité. Un nom défini par plusieurs classes SHALL être écrit `Classe.membre`. `check-capability-dossiers.py` SHALL échouer sinon, en nommant le dossier, l'exigence et le membre ; une sous-chaîne, un commentaire ou un littéral SHALL NOT valoir définition.

#### Scenario: Nom tronqué
- **GIVEN** un dossier qui cite `LeaseTest.java#same`, le fichier ne définissant que `sameOwnerRenews`
- **WHEN** `python scripts/docs/test_check_capability_dossiers.py` est exécuté
- **THEN** le cas constate un refus qui nomme l'exigence et `same`

#### Scenario: Nom présent dans un commentaire seulement
- **GIVEN** un dossier qui cite une méthode dont le nom n'apparaît que dans un commentaire et une chaîne du fichier
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus

#### Scenario: Homonyme non qualifié
- **GIVEN** un fichier où deux classes définissent la même méthode, citée sans classe
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus qui nomme les deux classes

#### Scenario: Homonyme qualifié
- **GIVEN** le même fichier et la citation `Classe.méthode`
- **WHEN** le même auto-test est exécuté, puis de nouveau après suppression de la méthode de cette classe
- **THEN** le premier cas est accepté et le second refusé

#### Scenario: Dépôt réel
- **GIVEN** le dépôt après correction des citations
- **WHEN** `python scripts/docs/check-capability-dossiers.py` est exécuté
- **THEN** il se termine avec le code 0
