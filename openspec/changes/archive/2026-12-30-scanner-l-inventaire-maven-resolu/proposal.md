## Why

Le contrôle OSV des pull requests lit les `pom.xml` sans résoudre les dépendances : il ne juge ni les dépendances
transitives de 13 modules Maven ni les dépendances directes dont il n'établit pas la version. [Décision] Le
propriétaire demande de scanner en plus l'inventaire résolu par Maven.

## What Changes

- Le job `verify` (Ubuntu) écrit l'inventaire CycloneDX du reactor avec le plugin épinglé des releases, portée de
  test comprise, puis le fait analyser par OSV-Scanner.
- Un garde refuse un inventaire absent, illisible ou sans composant tiers versionné avant l'analyse.
- `check-ci-wiring.py` refuse un workflow qui ne fait plus ces étapes.
- `--experimental-exclude`, déprécié, devient `--x-exclude`.

**Hors périmètre** : ajouter un check exigé ; remplacer l'analyse des `pom.xml` ; les images de conteneur ; le
plugin IntelliJ.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `audit-qualite-code` : analyse de l'inventaire Maven résolu à chaque pull request.

## Impact

Aucun module du reactor ni surface publique. Gates : `check-maven-inventory.py` (nouveau), `check-ci-wiring.py`,
`check-workflow-pins.py`, `check-single-execution.py`. Plateforme : Ubuntu seulement, l'inventaire ne dépend pas du
système. Aucun ADR. Documentation : `docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, dossier
`audit-qualite-code`.
