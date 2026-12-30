## 1. Gardes

- [x] 1.1 `check-maven-inventory.py` et son auto-test : refuser un inventaire sans rien à juger.
- [x] 1.2 `check-ci-wiring.py`, règle 6 : tests rouges, puis la règle.

## 2. Workflow

- [ ] 2.1 **(manuelle)** Poser les blocs de `.github/workflows/pr-ci.yml` (fichier protégé), puis rejouer
  `test_check_ci_wiring.py`, `check-workflow-pins.py` et `check-single-execution.py`.
- [ ] 2.2 Constater sur la pull request que l'inventaire est écrit et analysé, et corriger les avis signalés.

## 3. Clôture

- [x] 3.1 Documentation et dossier de capacité.
- [x] 3.2 `openspec validate --all --strict` et `check-capability-dossiers.py`.
