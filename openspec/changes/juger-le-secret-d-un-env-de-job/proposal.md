# Proposal

## Why

La règle qui interdit un secret dans l'`env:` d'un job ou d'un workflow juge le nom de la variable, pas le secret :
`DOCKERHUB_USERNAME: ${{ secrets.SONAR_TOKEN }}` passe, et une ligne que le gate ne lit pas hérite du nom autorisé de la
ligne précédente (**AUD-SEC-23**). Deux voies voisines échappent au même contrôle : l'`env:` du conteneur ou d'un service
d'un job n'est pas lu, et une étape n'est reconnue comme recevant un secret que pour la forme `secrets.NOM`.

## What Changes

Changement d'outillage, partie « Qualité et gouvernance ».

- `check-workflow-pins.py` n'accepte à ces niveaux que `secrets.DOCKERHUB_USERNAME`, sous la variable du même nom.
- Une ligne d'un tel `env:` qui n'est pas une entrée lisible est refusée.
- L'`env:` de `container:` et de chaque service de `services:` suit la même règle ; leurs `credentials:` restent admis.
- Toute référence au contexte `secrets` dans une étape compte comme un secret reçu, quelle que soit son écriture.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : trois exigences ajoutées, sur la référence de secret d'un `env:` de job ou de workflow, sur
  l'`env:` d'un conteneur ou d'un service, et sur les formes d'une référence dans une étape

## Hors périmètre

- Toute modification d'un workflow : les cinq usages actuels sont conformes.
- La règle qui s'applique à un job dont une étape reçoit un secret, régie par l'exigence « Un secret n'accompagne pas la
  compilation du code d'une pull request » : seule la reconnaissance du secret change.
- Les secrets qu'un job passe à un workflow réutilisable (`secrets:` de job) : aucun workflow du dépôt n'en passe.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le gate compare le nom de l'entrée à la liste autorisée | [Existant vérifié] | `scripts/quality/check-workflow-pins.py:632` |
| Une ligne non lue garde le nom de l'entrée précédente | [Existant vérifié] | `scripts/quality/check-workflow-pins.py:575-579` |
| Aucun workflow n'utilise `container:`, `services:` ni `credentials:` | [Existant vérifié] | recherche dans `.github/workflows/` au commit `ebc951f4a` |
| Refuser une forme illisible plutôt que la deviner | [Décision] | action du constat AUD-SEC-23 |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `check-workflow-pins.py` et son auto-test, `check-ci-wiring.py`
- **Plateformes** : Windows et Linux, gate Python sans comportement propre à l'une
- **Documentation durable et diagrammes** : `docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, dossier `controles-de-fusion`

## Questions ouvertes

Aucune.
