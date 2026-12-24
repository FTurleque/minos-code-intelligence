## MODIFIED Requirements

### Requirement: scip-java sous Windows n'est pas déclaré prêt sans exécution qualifiée sous le bac à sable
Tant qu'aucun test n'exécute la chaîne scip-java Windows sous le bac à sable AppContainer, la disponibilité de scip-java sous Windows SHALL être bloquée, avec un prérequis qui dit que l'exécution native sous le bac à sable n'est pas qualifiée et que l'indexation Java depuis Windows passe par `minos index --via-wsl` ; il MUST NOT renvoyer vers le runtime Docker, qui ne lance aucun provider. L'indexation Java native SHALL alors être refusée avant tout lancement de provider.

#### Scenario: Doctor sous Windows
- **GIVEN** sous Windows, scip-java installé avec tous ses fichiers
- **WHEN** `minos doctor` est lancé
- **THEN** scip-java n'est pas `READY`, son diagnostic nomme `minos index --via-wsl` et ne nomme pas le runtime Docker

#### Scenario: Indexation native refusée
- **GIVEN** sous Windows, un projet Maven Java enregistré
- **WHEN** `minos index <projet>` est lancé sans `--via-wsl`
- **THEN** l'indexation Java est refusée avant tout lancement de provider, et le diagnostic nomme `--via-wsl`

#### Scenario: Linux inchangé
- **GIVEN** sous Linux, scip-java installé avec tous ses fichiers et les prérequis de construction hors ligne réunis (JDK du projet, Maven 3.9.x, dépôt désigné valide)
- **WHEN** la disponibilité est calculée
- **THEN** elle reste `READY`
