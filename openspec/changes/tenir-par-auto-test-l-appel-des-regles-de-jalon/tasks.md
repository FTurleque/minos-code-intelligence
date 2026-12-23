Le rouge de ce changement est le mutant : l'auto-test échoue sur la copie mutée et passe sur l'original.

## 1. Point d'entrée (AUD-TST-24)

- [x] 1.1 AUD-TST-24 — Ajouter à l'auto-test de `check-milestone-identifiers.py` les deux premiers scénarios (audit-qualite-code › Le point d'entrée du gate des jalons exécute chacune de ses règles) ; vérifier qu'il passe
- [x] 1.2 AUD-TST-24 — Retirer tour à tour chaque appel sur une copie ; vérifier que `--self-test` échoue à chaque fois et consigner le résultat dans le design

## 2. Clôture

- [x] 2.1 Remplir la matrice de traçabilité du design avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 2.2 Rejouer le gate et son `--self-test`, `check-ci-wiring.py`, `check-single-execution.py`, `check-comment-language.py`, `python .claude/scripts/run_gates.py --fast` et `python scripts/docs/check-capability-dossiers.py` ; vérifier qu'ils passent (la suite complète `run_gates.py` est rejouée après l'intégration du sprint)
- [x] 2.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 2.4 Lister les documents à mettre à jour avant archivage (`SUIVI.md` de l'audit, dossier de capacité) ; vérifier que chacun est fait ou nommé comme reste — restes du pilote : `docs/project/audits/2026-11-15/SUIVI.md` et le dossier de la capacité `audit-qualite-code`

## Workflow follow-up

- Dans le commit d'archivage, ajouter au dossier de capacité la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive tenir-par-auto-test-l-appel-des-regles-de-jalon -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
