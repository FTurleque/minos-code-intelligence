# Tasks

## 1. Greffons Gradle, verrou et sommes (AUD-DEP-19)

- [x] 1.1 Rouge : ajouter à `scripts/quality/test_check_toolchain_baseline.py` un cas par scénario des deux exigences de `client-intellij` (refus et acceptation) ; constater l'échec ; rejouer les trois mutations de la fiche d'audit sur une copie et constater que le gate les accepte — preuve (2026-12-12) : classe `GradlePluginLockTest` en échec faute de `check_gradle_plugins` ; déclaration, verrou et sommes mutés sur une copie du HEAD : trois fois code 0
- [x] 1.2 Correction : étendre la règle 11 de `scripts/quality/check-toolchain-baseline.py` (D1 à D4) et sa docstring, limites comprises ; vérifier par l'auto-test, les trois mutations et `check-comment-language.py` — preuve : auto-test OK (116 tests) ; les trois mutations rendent le code 1 et nomment le greffon ou la coordonnée ; `check-comment-language.py` vert ; mutants du code nouveau des deux règles, 20 sur 20 tués
- [x] 1.3 Retirer de `minos-intellij/gradle/verification-metadata.xml` les quatre composants 6.5.12 et 6.5.13 du greffon SpotBugs (D5) ; vérifier que le diff ne contient que des retraits et que le gate passe — preuve : diff de 26 lignes retirées, aucune ajoutée ; aucune autre mention de ces versions dans `minos-intellij` ; gate SUCCESS ; aucun build Gradle lancé (voir 3.2)
- [x] 1.4 Documentation : section « Dépendances du plugin IntelliJ » et « Montée d'une dépendance du plugin » de `docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, « Compliance and Enforcement » de GEN-0077 (sans réécrire la décision) ; vérifier par `check-current-docs.py` — preuve : `check-current-docs.py` et `product-facts.py --check` verts

## 2. Formes du majeur de Temurin (AUD-QUA-21)

- [x] 2.1 Rouge : ajouter à `TemurinMentionTest` un cas refusé et un accepté par forme, les énumérations et les nombres sans rapport ; constater l'échec — preuve (2026-12-12) : sept méthodes de `TemurinMentionTest` en échec, dont les formes de la fiche d'audit ; ces formes ajoutées à `STATUS.md` sur une copie du HEAD : code 0
- [x] 2.2 Correction : étendre la règle 15 (D6) et sa docstring (D7) ; vérifier par l'auto-test et par le gate sur le dépôt — preuve : mêmes copies refusées avec la ligne du nombre ; gate SUCCESS sur le dépôt, aucun document de la liste modifié pour cela
- [x] 2.3 Documentation : description de la règle 15 dans `docs/developer/quality-gates.md` et dans GEN-0077 ; preuves de la ligne de traçabilité de `docs/architecture/diagrams/capacites/socle-d-execution.md` ; vérifier par `check-capability-dossiers.py` — preuve : `check-capability-dossiers.py` vert, 23 dossiers

## 3. Clôture

- [x] 3.1 Rejouer `openspec validate --all --strict`, `check-capability-dossiers.py`, `check-ci-wiring.py`, `check-single-execution.py`, `run_gates.py --fast` et `archgate check` — preuve : OpenSpec 24 sur 24, `run_gates.py --fast` 31 sur 31, `archgate check` 19 sur 19, les trois autres gates verts
- [ ] 3.2 Constater sur la PR que les jobs du plugin (`IntelliJ plugin (gate)`) passent sous Linux et Windows sans les sommes retirées
- [ ] 3.3 Archiver après revue ; ajouter dans le même commit les lignes de traçabilité des deux exigences nouvelles à `docs/architecture/diagrams/capacites/client-intellij.md` ; mettre à jour le suivi de l'audit (AUD-DEP-19, AUD-QUA-21) ; vérifier `check-capability-dossiers.py`
