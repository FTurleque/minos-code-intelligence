## 1. Dossiers datés (AUD-SEC-21)

- [x] 1.1 AUD-SEC-21 — Rouge : ajouter à `scripts/quality/test_claude_hooks_worktree.py` les cas des trois scénarios (garde-fous-d-agent › Un dossier daté d'audit est figé dès qu'il existe) ; vérifier que l'ajout dans un dossier existant et le dossier d'archive échouent
- [x] 1.2 AUD-SEC-21 — Correction de `.claude/hooks/guard_paths.py` selon D1 et D2 (l'outil d'édition demande la confirmation du propriétaire : ne pas passer par le shell) ; vérifier que l'auto-test passe
- [x] 1.3 AUD-SEC-21 — Accorder `docs/developer/ai-configuration.md` au comportement ; vérifier par `python scripts/docs/check-current-docs.py`

## 2. Clôture

- [x] 2.1 Remplir la matrice de traçabilité du design avec les preuves obtenues ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 2.2 Rejouer `python .claude/scripts/run_gates.py` et `python scripts/docs/check-capability-dossiers.py` ; vérifier qu'ils passent
- [x] 2.3 Valider les spécifications ; vérifier par `openspec validate --all --strict`
- [x] 2.4 Lister les documents à mettre à jour avant archivage (`SUIVI.md` de l'audit, dossier de capacité) ; vérifier que chacun est fait ou nommé comme reste (restes à l'archivage : `SUIVI.md`, ligne du dossier `garde-fous-d-agent`)

## Workflow follow-up

- Dans le commit d'archivage, ajouter au dossier de capacité la ligne de chaque exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
- Archiver le changement (`openspec archive geler-les-dossiers-dates-d-audit -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
