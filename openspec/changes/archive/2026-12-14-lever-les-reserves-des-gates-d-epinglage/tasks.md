# Tasks

## 1. SHA complet des marketplaces (AUD-SEC-17)

- [x] 1.1 Rouge : ajouter à `test_check_agent_plugins.py` les SHA de 39 et 41 caractères et le `ref` suivi d'un saut de ligne — preuve (2026-12-14) : le cas du saut de ligne échoue
- [x] 1.2 Correction : `fullmatch` dans `check-agent-plugins.py` — preuve (2026-12-14) : 29 cas verts ; les mutants `{39,40}`, `{40,41}` et `{40,}` font chacun échouer l'auto-test

## 2. Motif de shell et archive vérifiée (AUD-DEP-10)

- [x] 2.1 Rouge : cas de motif dans `test_check_tools_manifest.py`, dont `tar -xJf node-v*.tar.xz` sur le Dockerfile livré — preuve (2026-12-14) : 6 échecs
- [x] 2.2 Correction : refus dans `check-tools-manifest.py`, docstring et `docs/developer/quality-gates.md` — preuve (2026-12-14) : 78 cas verts, gate au code 0 avec 6 archives vérifiées

## 3. Sommes Gradle sans verrou (AUD-DEP-19)

- [x] 3.1 Retirer les sommes de `intellij-platform-gradle-plugin` 2.20.0 et de son marqueur (D3) — preuve (2026-12-14) : `check-toolchain-baseline.py` au code 0, fichier XML lisible
- [x] 3.2 À la PR : jobs du plugin IntelliJ verts sous Linux et Windows — preuve (2026-12-14) : PR #889, jobs du plugin IntelliJ verts

## 4. Frontières de modules (AUD-ARC-16)

- [x] 4.1 Delta de l'exigence des cycles de packages ; vérifier par `check-module-boundaries.py` — preuve (2026-12-14) : « A8 package cycles: 0 known cycles over 0 packages, none new »
- [x] 4.2 En-tête et E1 de `docs/architecture/diagrams/capacites/frontieres-de-modules.md`

## 5. Clôture

- [x] 5.1 Rejouer `openspec validate --all --strict`, `check-capability-dossiers.py` et `run_gates.py --fast`
- [x] 5.2 Après fusion : archiver le changement ; ajouter les lignes de traçabilité aux dossiers `garde-fous-d-agent.md` et `socle-d-execution.md`, clore E1 du dossier `frontieres-de-modules.md` — fait le 2026-12-14
