# Tasks

Le rouge de ce changement est le mutant : le cas ajouté échoue sur la copie mutée et passe sur l'original.

## 1. Périmètre des documents courants (AUD-TST-25)

- [ ] 1.1 Ajouter à `scripts/docs/test_check_archived_change_links.py` les cas du scénario « Frontière du périmètre » ; vérifier que l'auto-test passe sur l'original
- [ ] 1.2 Preuve : chaque mutant de la section « Vérification » du design fait échouer l'auto-test sur une copie ; consigner le résultat dans le design

## 2. Clôture

- [ ] 2.1 Ajouter la preuve et la vue au dossier `controles-de-fusion` ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 2.2 Remplir la matrice de traçabilité, puis rejouer `python .claude/scripts/run_gates.py --fast` et `openspec validate --all --strict`

## Workflow follow-up

- Après archivage, vérifier que la spec garde sa section `## Documentation liée`.
