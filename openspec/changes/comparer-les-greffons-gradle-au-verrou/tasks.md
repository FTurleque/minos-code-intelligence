# Tasks

## 1. Greffons Gradle, verrou et sommes (AUD-DEP-19)

- [ ] 1.1 Rouge : ajouter à `scripts/quality/test_check_toolchain_baseline.py` un cas par scénario des deux exigences de `client-intellij` (refus et acceptation) ; constater l'échec ; rejouer les trois mutations de la fiche d'audit sur une copie et constater que le gate les accepte
- [ ] 1.2 Correction : étendre la règle 11 de `scripts/quality/check-toolchain-baseline.py` (D1 à D4) et sa docstring, limites comprises ; vérifier par l'auto-test, les trois mutations et `check-comment-language.py`
- [ ] 1.3 Retirer de `minos-intellij/gradle/verification-metadata.xml` les quatre composants 6.5.12 et 6.5.13 du greffon SpotBugs (D5) ; vérifier que le diff ne contient que des retraits et que le gate passe
- [ ] 1.4 Documentation : section « Dépendances du plugin IntelliJ » et « Montée d'une dépendance du plugin » de `docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, « Compliance and Enforcement » de GEN-0077 (sans réécrire la décision) ; vérifier par `check-current-docs.py`

## 2. Formes du majeur de Temurin (AUD-QUA-21)

- [ ] 2.1 Rouge : ajouter à `TemurinMentionTest` un cas refusé et un accepté par forme, les énumérations et les nombres sans rapport ; constater l'échec
- [ ] 2.2 Correction : étendre la règle 15 (D6) et sa docstring (D7) ; vérifier par l'auto-test et par le gate sur le dépôt
- [ ] 2.3 Documentation : description de la règle 15 dans `docs/developer/quality-gates.md` et dans GEN-0077 ; preuves de la ligne de traçabilité de `docs/architecture/diagrams/capacites/socle-d-execution.md` ; vérifier par `check-capability-dossiers.py`

## 3. Clôture

- [ ] 3.1 Rejouer `openspec validate --all --strict`, `check-capability-dossiers.py`, `check-ci-wiring.py`, `check-single-execution.py`, `run_gates.py --fast` et `archgate check`
- [ ] 3.2 Constater sur la PR que les jobs du plugin (`IntelliJ plugin (gate)`) passent sous Linux et Windows sans les sommes retirées
- [ ] 3.3 Archiver après revue ; ajouter dans le même commit les lignes de traçabilité des deux exigences nouvelles à `docs/architecture/diagrams/capacites/client-intellij.md` ; mettre à jour le suivi de l'audit (AUD-DEP-19, AUD-QUA-21) ; vérifier `check-capability-dossiers.py`
