# Tasks

Toutes les tâches portent AUD-DEP-23 et couvrent `audit-qualite-code` › Une dérogation OSV ne couvre qu'un avis, avec sa raison et son échéance.

## 1. Dérogations

- [x] 1.1 Rouge : relire les deux avis sur l'API OSV et la dernière version d'`undertow-core` sur Maven Central, puis lancer OSV-Scanner v2.7.0 (Docker, `scan-args` de `.github/workflows/pr-ci.yml`) sur une copie sans aucun `osv-scanner.toml` ; constater que GHSA-3x3v-w654-m28m est le seul avis signalé. Si `glob` ou un autre avis apparaît, ou si une version corrigée d'`undertow-core` est publiée, corriger d'abord le design
- [x] 1.2 Correction selon D1 : supprimer `minos-provider-scip/src/main/resources/com/minos/adapter/scip/runtime/osv-scanner.toml`, sans toucher au verrou ni à `minos-provider-scip/pom.xml` ; vérifier par `git diff --stat` que le verrou est inchangé
- [x] 1.3 Correction selon D2 à D4 dans `minos-intellij/osv-scanner.toml` et `minos-intellij/gradle/osv-scanner.toml`, en-tête compris ; vérifier que les deux fichiers sont identiques et que le scan local passe, puis qu'il échoue en nommant l'avis sur une copie dont la dérogation nomme un autre avis et sur une copie dont l'échéance est la date du jour
- [x] 1.4 Documentation : aligner `docs/developer/supply-chain.md` (paragraphe des dérogations et puce « OSV ») et les commentaires de `.github/workflows/pr-ci.yml` et de `minos-intellij/build.gradle.kts`, avec l'échéance restante ; reporter les deux vues dans `docs/architecture/diagrams/capacites/audit-qualite-code.md` et leur nombre dans l'index des dossiers ; vérifier par `python scripts/docs/check-capability-dossiers.py`, `python scripts/docs/check-current-docs.py` et `python scripts/quality/check-workflow-pins.py`
- [x] 1.5 Preuve : relever dans la sortie du scan local de 1.3 les sources lues (les deux verrous npm compris) et l'avis ignoré avec sa raison ; la consigner, datée, dans design.md

## 2. Clôture

- [x] 2.1 Remplir la matrice de traçabilité du design avec les sorties obtenues, datées
- [x] 2.2 Rejouer `python .claude/scripts/run_gates.py --fast` (série complète : le pilote, sur le résultat intégré) et `openspec validate --all --strict` ; vérifier qu'ils passent
- [x] 2.3 Relire les documents nommés par le design et dire lesquels restent à mettre à jour avant archivage

## À vérifier après la fusion

Hors des tâches : aucune de ces preuves n'existe avant le push.

- `osv-scan` de la PR, en v2.7.1 : mêmes sources lues et même avis ignoré qu'en local, où les essais sont en v2.7.0.
- Suivi de l'audit : statut d'AUD-DEP-23, écrit une fois en fin de campagne.

## Workflow follow-up

- Changement ultérieur : passer d'`ignoreUntil`, déprécié en v2.7.1, à `effectiveUntil`, prouvé avec cette version (design, D7).
- La campagne fusionne avant le 2027-01-14 ; archiver avant de commencer `signaler-une-derogation-osv-avant-son-echeance`.
- Dans le commit d'archivage, déplacer sous « Traçabilité » la ligne de « Exigences à rattacher à l'archivage » du dossier `audit-qualite-code`, retirer cette section et la mention « à rattacher à l'archivage » de V5 et V6, et vérifier que la spec garde sa section `## Documentation liée`.
