# Tasks

Toutes les tâches couvrent `audit-qualite-code` › La veille planifiée signale une dérogation OSV avant son échéance ou devenue inutile.

## 1. Durée maximale

- [x] 1.1 Rouge : ajouter à `test_check_osv_waivers.py` les cas à 180 et 181 jours, veille, pull request et service injoignable ; constaté le 2026-12-30 : 5 échecs avant la correction
- [x] 1.2 Correction dans `check-osv-waivers.py` ; vérifier par `python scripts/quality/test_check_osv_waivers.py` (45 tests) et `python scripts/quality/check-osv-waivers.py`
- [x] 1.3 Documentation : `supply-chain.md`, `quality-gates.md` et la vue V7 du dossier `audit-qualite-code`

## 2. Clôture

- [x] 2.1 Valider par `openspec validate --all --strict` et `python scripts/docs/check-capability-dossiers.py`
- [ ] 2.2 (CI) Constater une exécution planifiée de la veille après la fusion

## Workflow follow-up

- Archiver le changement après revue, puis mettre à jour la ligne « Traçabilité » du dossier `audit-qualite-code`.
