## ADDED Requirements

### Requirement: Le nom d'un projet n'agit pas sur le terminal
Une sortie texte de la CLI qui affiche le nom d'un projet SHALL remplacer par `_` tout caractère de contrôle, de formatage ou de séparation de ligne de ce nom. Un nom sans ces caractères SHALL être affiché à l'identique. La sortie JSON SHALL garder la valeur d'origine, échappée.

#### Scenario: Séquence de contrôle dans doctor
- **GIVEN** un projet nommé `demo\u001b[31m\nverdict: READY` avec une exécution à reprendre
- **WHEN** le rendu texte de `minos doctor` est produit par `DoctorCommandResumableRunsTest`
- **THEN** la sortie ne contient ni `\u001b` ni ligne commençant par `verdict: READY` issue du nom

#### Scenario: Autres sorties texte
- **GIVEN** le même nom
- **WHEN** les tests de `minos-cli` et `minos-application` rendent en texte chaque sortie listée par le design
- **THEN** aucune ne contient de caractère de contrôle issu du nom

#### Scenario: Nom ordinaire et sortie JSON
- **GIVEN** un projet nommé `Démo projet 1`, puis le nom à séquence de contrôle
- **WHEN** les mêmes tests rendent le premier en texte et le second en JSON
- **THEN** le premier est affiché à l'identique et le second garde sa valeur d'origine échappée
