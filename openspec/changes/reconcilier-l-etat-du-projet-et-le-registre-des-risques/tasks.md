# Tasks

## 1. Contrôles (AUD-DOC-03, AUD-DOC-04, AUD-DOC-05)

- [ ] 1.1 Rouge : écrire dans `scripts/docs/check-current-docs.py` les trois validateurs de `controles-de-fusion`, appelés depuis `evaluate` ; constater que le gate refuse le dépôt sur R-23, sur le workflow absent, sur la date de `STATUS.md` et sur `SPR-22`, en corrigeant une cause à la fois
- [ ] 1.2 Déclarer dans `STRUCTURED_MUTATIONS` une mutation par branche : chaque statut transitoire, workflow absent par nom puis par fichier, tableau illisible, en-tête en retard sur un titre de chaque forme de date, en-tête sans date, section d'un sprint retirée puis remplacée par un numéro qui en est le préfixe ; vérifier par `python scripts/docs/check-current-docs.py --self-test`, puis constater son échec quand un appel est retiré de `evaluate`

## 2. Réconciliation

- [ ] 2.1 `STATUS.md` : dater l'en-tête, corriger les restes périmés des sections de l'audit, ajouter une section sur les sprints 22 à 32 (outils MCP, recherche, ouverture confinée sous Windows, adresse Git filtrée, modules importés) qui renvoie au suivi ; vérifier par `check-current-docs.py`, `product-facts.py --check` et `check-toolchain-baseline.py`
- [ ] 2.2 `ROADMAP.md` : date, « En bref », étape 6 (constats recomptés selon D7, PR #956 fusionnée, reste et dépendance), « Prochaines actions », étape 9 suspendue jusqu'au nouveau classement, étape 10 selon la décision du propriétaire si `refuser-un-depot-git-au-format-sha-256` ne l'a pas déjà écrite, décisions 1 et 2 retirées et leur renvoi dans le diagramme ; ne toucher ni à l'étape 7 ni à la ligne du pont avec l'IDE ; vérifier par `check-current-docs.py`, `check-post228-hardening.py` et par `git grep -n '#956' docs/project/governance`
- [ ] 2.3 `register.md` : passer R-23 et R-24 dans les risques résolus avec la PR #229, les deux SHA, les tests et la limite de R-24 ; corriger l'en-tête (R-23, R-24, R-25), la puce du workflow absent et la dernière phrase ; garder les repères #227 et #228 ; vérifier par `check-current-docs.py`, `check-post228-hardening.py` et `check-post-mne.py`
- [ ] 2.4 Suivi de l'audit `docs/project/audits/2026-11-15/SUIVI.md` et `docs/project/audits/README.md` : une section par sprint 22, 24, 25, 26, 28, 30, 31 et 32 (changements, constats, pull request, archivage), une phrase sur les sprints 27 et 29, la section 23 mise à jour ; relever chaque fusion par `git log --first-parent -m --diff-filter=A --format=%s -- docs/project/sprints/<sprint>/SUIVI.md` ; vérifier par `check-current-docs.py`
- [ ] 2.5 Plan de l'explorateur (AUD-DOC-14) : nommer les trois changements archivés le 14 novembre 2026 et ce qui reste à qualifier ; vérifier par `ls openspec/changes/archive` et `python scripts/docs/check-current-docs.py`
- [ ] 2.6 Décrire les trois règles et leurs limites dans `docs/developer/quality-gates.md` ; reporter les deux vues et les trois exigences dans `docs/architecture/diagrams/capacites/controles-de-fusion.md`, en-tête « Relevé au commit » et nombre de l'index compris ; vérifier par `python scripts/docs/check-capability-dossiers.py`

## 3. Clôture

- [ ] 3.1 Remplir la matrice de traçabilité avec les mutations écrites, preuves manquantes nommées
- [ ] 3.2 Rejouer `python .claude/scripts/run_gates.py` et `openspec validate --all --strict` ; vérifier qu'ils passent
- [ ] 3.3 Vérifier que le suivi de l'audit dit AUD-DOC-03, AUD-DOC-04, AUD-DOC-05 et AUD-DOC-14 corrigés, ou nommer le reste

## Workflow follow-up

- Archiver après fusion, puis vérifier que la spec garde sa section `## Documentation liée`.
- Faire vérifier par le prochain passage de l'audit AUD-SEC-25 et AUD-PERF-19, dont le correctif est sur `main`.
