## ADDED Requirements

### Requirement: Un dossier de capacité ne cite aucune ligne de fichier
Hors des blocs de code, un dossier de capacité SHALL NOT citer entre accents graves une ligne de fichier (`chemin:ligne`, `chemin:début-fin`, nom de fichier seul compris). Tout membre cité `chemin#membre`, dans la traçabilité ou ailleurs dans le dossier, SHALL désigner une définition unique. `check-capability-dossiers.py` SHALL échouer sinon en nommant le dossier, la ligne du dossier et la citation.

#### Scenario: Ligne citée dans la table des écarts
- **GIVEN** un dossier dont la table des écarts cite `scripts/x.py:12`, puis `scripts/x.py:12-14`, puis `X.java:12`
- **WHEN** `python scripts/docs/test_check_capability_dossiers.py` est exécuté
- **THEN** chaque cas est refusé, message nommant le dossier et la citation

#### Scenario: Membre absent hors de la traçabilité
- **GIVEN** un dossier dont une vue ou la table des écarts cite un membre que le fichier ne définit pas
- **WHEN** le même auto-test est exécuté
- **THEN** le cas constate un refus qui nomme le membre

#### Scenario: Citations admises
- **GIVEN** un dossier qui cite un chemin seul, `chemin#membre`, une adresse `127.0.0.1:55432` et une image `nom:1.2`
- **WHEN** le même auto-test est exécuté
- **THEN** aucune n'est refusée

#### Scenario: Dépôt réel
- **GIVEN** le dépôt après conversion des citations
- **WHEN** `python scripts/docs/check-capability-dossiers.py` est exécuté
- **THEN** il se termine avec le code 0
