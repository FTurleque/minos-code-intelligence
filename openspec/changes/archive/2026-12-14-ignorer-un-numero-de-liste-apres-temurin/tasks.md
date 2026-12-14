# Tasks

## 1. Numéro de liste après Temurin (AUD-QUA-24)

- [x] 1.1 Rouge : ajouter à `TemurinMentionTest` les numéros de liste à un et deux chiffres (liste, citation, indentation, énumération) et le majeur en fin de phrase ; constater l'échec — preuve (2026-12-13) : 75 sous-cas en échec, tous sur un numéro de liste ; le majeur en fin de phrase passe déjà
- [x] 1.2 Correction : `ITEM_NUMBER` et `BLANKS` de `scripts/quality/check-toolchain-baseline.py` (D1, D2), docstring (D3) ; vérifier par l'auto-test et par le gate sur le dépôt — preuve (2026-12-13) : 120 tests verts, gate au code 0 (50 emplacements) ; entrées répétées 10 000 à 20 000 fois lues en moins de 0,3 s
- [x] 1.3 Documentation : règle 15 dans `docs/developer/quality-gates.md` ; vérifier par `check-current-docs.py` — preuve (2026-12-13) : gate vert

## 2. Clôture

- [x] 2.1 Rejouer `openspec validate --all --strict`, `check-capability-dossiers.py` et `run_gates.py`
- [x] 2.2 Après fusion : archiver le changement, ajouter les tests nouveaux à la ligne de traçabilité de `docs/architecture/diagrams/capacites/socle-d-execution.md` et mettre à jour `SUIVI.md` — fait le 2026-12-14
