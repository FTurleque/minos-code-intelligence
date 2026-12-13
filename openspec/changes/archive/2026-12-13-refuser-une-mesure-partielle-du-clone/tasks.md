# Tasks

## 1. Mesure du budget d'un clone (AUD-SEC-11)

- [x] 1.1 Rouge : `RemoteCloneBudgetTest` supprime la racine pendant un parcours réel et attend un refus ; puis relire la racine à la fin de son listage (D1) — Preuve : rouge au commit `6142537a4` sous Windows et sous WSL Ubuntu, vert après
- [x] 1.2 Rouge : une racine d'existence indécidable doit être refusée, une racine absente garde une mesure nulle ; puis n'accepter que l'absence signalée par le système (D2) — Preuve : idem ; le cas de la racine absente passe avant et après

## 2. Clôture

- [x] 2.1 Rejouer les tests du paquet `com.minos.integration.git` sous Windows et sous Linux — Preuve : 84 tests chacun, 0 échec (1 ignoré sous Windows)
- [x] 2.2 Rejouer `check-remote-distributed-consistency.py`, `check-post-mne.py`, `check-bounded-helpers.py`, `python .claude/scripts/run_gates.py`, `openspec validate --all --strict` et `archgate check`
- [x] 2.3 Archiver le changement, compléter la ligne de traçabilité du dossier `docs/architecture/diagrams/capacites/analyse-git.md` et l'état d'AUD-SEC-11 dans `docs/project/audits/2026-11-15/SUIVI.md`
