## MODIFIED Requirements

### Requirement: Chaque artefact publié d'une release a une provenance attestée
Le workflow de release SHALL émettre une attestation de provenance pour chaque artefact qu'il publie, hors fichiers de somme `.sha256`, vérifiables contre l'artefact attesté. Les permissions nécessaires SHALL être limitées au job de publication. La documentation SHALL donner la commande qui vérifie un artefact téléchargé.

#### Scenario: Workflow de release sans attestation
- **GIVEN** une copie du dépôt où le job de publication ne contient pas l'étape d'attestation
- **WHEN** le gate des workflows est exécuté sur cette copie
- **THEN** il échoue en nommant le job

#### Scenario: Permissions hors du job de publication
- **GIVEN** une copie du dépôt où `id-token: write` est déclaré au niveau du workflow
- **WHEN** le gate est exécuté sur cette copie
- **THEN** il échoue

#### Scenario: Vérification d'un artefact publié
- **GIVEN** un installateur téléchargé depuis une release produite par le workflow
- **WHEN** `gh attestation verify` est exécuté sur ce fichier avec le dépôt
- **THEN** la vérification réussit et nomme le workflow de release et le commit
