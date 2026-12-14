# Tasks

## 1. Mémoire d'agent (AUD-QUA-23)

- [x] 1.1 Rouge : écrire `scripts/quality/test_check_agent_memory.py` (un cas refusé et un accepté par règle) puis lancer le gate sur le dépôt — preuve (2026-12-13) : les cinq fichiers `project_*` sont nommés, code 1
- [x] 1.2 Correction : écrire `scripts/quality/check-agent-memory.py` (`gate_cli.py`, racine en paramètre) et câbler le gate et son auto-test au job `invariants` de `.github/workflows/pr-ci.yml` ; vérifier par `check-ci-wiring.py` et `check-single-execution.py` — preuve (2026-12-13) : 20 tests verts, dont les cas ajoutés après la relecture indépendante (liens hors entrée, extension, dossier, en-tête que YAML lit autrement, index illisible), les deux gates verts
- [x] 1.3 Réduire la mémoire aux leçons durables et réécrire `MEMORY.md` (D1) — preuve (2026-12-13) : huit leçons indexées, gate au code 0
- [x] 1.4 Documentation : `docs/developer/ai-configuration.md` et section du gate dans `docs/developer/quality-gates.md` ; vérifier par `check-current-docs.py` — preuve (2026-12-13) : gate vert

## 2. Suivi et index des audits (AUD-QUA-22)

- [x] 2.1 `SUIVI.md` : « État au 2026-12-13 », statuts d'AUD-SEC-01 et d'AUD-SEC-11, reste du sprint 12, section « Sprint 16 » ; vérifier contre les PR #874, #883 et #884 — preuve (2026-12-13) : dates de fusion relues par `gh pr view`
- [x] 2.2 `docs/project/audits/README.md` : dernière vérification et renvoi au suivi (D3)
- [x] 2.3 Verser au dépôt les fichiers de la vérification du 13/12, sans les modifier

## 3. Clôture

- [x] 3.1 Rejouer `openspec validate --all --strict`, `check-capability-dossiers.py` et `run_gates.py`
- [x] 3.2 Après fusion : archiver le changement, ajouter les deux lignes de traçabilité à `docs/architecture/diagrams/capacites/garde-fous-d-agent.md` et mettre à jour `SUIVI.md` — fait le 2026-12-14
