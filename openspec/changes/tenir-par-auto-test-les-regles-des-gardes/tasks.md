Le rouge de ce changement est le mutant : le cas ajouté doit échouer sur le garde muté (copie obtenue par
`git archive HEAD`, jamais le dépôt) et passer sur le garde d'origine.

## 1. Planchers de classe du gate de couverture (AUD-TST-21)

- [ ] 1.1 AUD-TST-21 — Ajouter à `scripts/quality/jacoco_gate_self_test.py` le cas « lignes seules » de D1, avec le nom de la classe vérifié dans le message, vérifier aussi ce nom au scénario 24 et mettre à jour le nombre de scénarios annoncé (controles-de-fusion › Le gate de couverture applique les deux planchers d'une classe) ; vérifier qu'il échoue avec J1 puis J2 et passe par `python scripts/quality/check-jacoco.py --self-test`

## 2. En-tête de mémoire d'agent (AUD-TST-21)

- [ ] 2.1 AUD-TST-21 — Ajouter à `scripts/quality/test_check_agent_memory.py` les cas de D2 (garde-fous-d-agent › La mémoire d'agent versionnée ne porte que des leçons durables) ; vérifier que M04, M08, M09, M22 et M23 font chacun échouer l'auto-test, puis qu'il passe avec `check-agent-memory.py`

## 3. Délimitation des valeurs du hook Git (AUD-TST-21)

- [ ] 3.1 AUD-TST-21 — Ajouter à `scripts/quality/test_guard_bash_hook.py` les quatre commandes de D3, en Bash et en PowerShell comme leurs voisines (garde-fous-d-agent › Une configuration git qui désactive la signature des commits est refusée) ; vérifier que G03, G04, G06 et G13 font chacun échouer l'auto-test, puis qu'il passe
- [ ] 3.2 AUD-TST-21 — Mettre à jour les preuves du dossier `garde-fous-d-agent` ; vérifier par `check-capability-dossiers.py`

## 4. Clôture

- [ ] 4.1 Mettre à jour la matrice de traçabilité du design, avec le résultat de chaque mutant rejoué ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 Rejouer `python .claude/scripts/run_gates.py`, `check-ci-wiring.py` et `check-single-execution.py` ; vérifier qu'ils passent
- [ ] 4.3 Valider les spécifications et les dossiers : `openspec validate --all --strict` et `python scripts/docs/check-capability-dossiers.py`
- [ ] 4.4 Lister les documents à mettre à jour avant archivage (`SUIVI.md`, dossier `garde-fous-d-agent`) et le reste d'archivage (dossier `controles-de-fusion`) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Dans le commit d'archivage, ajouter la ligne de la nouvelle exigence au dossier `controles-de-fusion` (le gate refuse une exigence absente de la spec de référence), puis `check-capability-dossiers.py`.
- Archiver le changement après revue (`openspec archive tenir-par-auto-test-les-regles-des-gardes -y`), puis vérifier que les specs de référence gardent leur section `## Documentation liée`.
