# Tasks

## 1. Supertypes de la façade comparés par nom désigné (réserve d'AUD-ARC-20)

- [x] 1.1 Rouge : écrire dans `test_check_module_boundaries_facade.py` les cas d'homonymes et d'écritures du JDK (frontieres-de-modules › Seul le type du JDK admis passe la liste fermée des supertypes) — Preuve : 24 échecs contre le garde de `0b8296793`, tous sur des cas de refus
- [x] 1.2 Correction : `module_boundary_facade.py` (liste qualifiée, `denoted_supertype`, types du paquet, docstrings) ; adapter les cas existants aux noms désignés — Preuve : 88 cas de la façade OK, `check-module-boundaries.py` à 0, dix mutations tuées, formes compilées par `javac`

## 2. Clôture

- [x] 2.1 Matrice de traçabilité du design relue avec les noms réels des tests
- [x] 2.2 Rejouer les six `test_check_module_boundaries*.py`, `check-module-boundaries.py`, `python scripts/docs/check-capability-dossiers.py`, `openspec validate --all --strict` et `python .claude/scripts/run_gates.py --fast`
- [x] 2.3 Compléter la mise en œuvre d'ARCH-0087 par la ligne proposée en D3 du design, sur confirmation du propriétaire — fait dans la PR #889
- [x] 2.4 Après revue : archiver le changement, mettre à jour la traçabilité du dossier `docs/architecture/diagrams/capacites/frontieres-de-modules.md` et la ligne d'AUD-ARC-20 de `docs/project/audits/2026-11-15/SUIVI.md` — fait le 2026-12-14
