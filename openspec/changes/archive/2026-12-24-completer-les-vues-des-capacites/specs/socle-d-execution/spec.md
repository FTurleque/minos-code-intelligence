## MODIFIED Requirements

### Requirement: Le runtime Node livré est maintenu et de même majeur sur chaque plateforme
Le catalogue `embedded-tools.json` SHALL déclarer, pour chaque plateforme livrée, un runtime Node d'une ligne LTS maintenue et de même version majeure. Les `ARG` du Dockerfile de release SHALL correspondre au catalogue. La qualification de l'image contrôle la version de Node sans lancer de provider Node : cette exécution MUST être déclarée non qualifiée. Une limitation de compatibilité SHALL NOT figurer dans l'inventaire sans avoir été mesurée.

#### Scenario: Majeurs différents entre plateformes
- **GIVEN** une copie du catalogue où `linux-x64` déclare Node 20 et `windows-x64` Node 24
- **WHEN** `python scripts/quality/check-tools-manifest.py` est exécuté sur cette copie
- **THEN** le gate échoue en nommant les deux versions

#### Scenario: Dockerfile en retard sur le catalogue
- **GIVEN** une copie du dépôt où `NODE_VERSION` du Dockerfile diffère du catalogue
- **WHEN** le gate est exécuté sur cette copie
- **THEN** le gate échoue

#### Scenario: Providers Node qualifiés dans l'image
- **GIVEN** l'image de release construite avec le Node du catalogue
- **WHEN** `scripts/ci/qualify-docker-release.sh` est exécuté
- **THEN** la version de Node de l'image est celle du catalogue et l'artefact SCIP versionné de la fixture TypeScript est importé
- **AND** aucun provider Node n'est lancé
