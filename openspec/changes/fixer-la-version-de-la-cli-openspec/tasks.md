## 1. Version fixée et documentée (AUD-SEC-20)

- [ ] 1.1 AUD-SEC-20 — Rouge : ajouter à `scripts/quality/test_check_agent_plugins.py` les cas « Deux versions différentes », « Version non exacte » et « Section, règle ou version absente » (garde-fous-d-agent › La version de la CLI OpenSpec est fixée et documentée), et la section aux arbres de test existants ; vérifier que les cas de refus échouent parce que le gate rend 0
- [ ] 1.2 AUD-SEC-20 — Correction : ajouter la règle 6 à `check-agent-plugins.py` (D2) ; vérifier par l'auto-test, puis que le gate échoue sur le dépôt non corrigé
- [ ] 1.3 AUD-SEC-20 — Écrire la section « CLI OpenSpec » de `docs/developer/supply-chain.md` (D4), la version exacte dans `.claude/rules/openspec.md`, la règle 6 dans la section du gate de `docs/developer/quality-gates.md` et le renvoi dans `docs/developer/ai-configuration.md` ; vérifier que le gate, `check-current-docs.py` et `product-facts.py --check` passent et que chaque commande écrite existe (`openspec <commande> --help`)

## 2. Signal de début de session (AUD-SEC-20)

- [ ] 2.1 AUD-SEC-20 — Rouge : ajouter à `scripts/quality/test_claude_hooks_worktree.py` les cas « Version différente », « Même version » et « CLI absente, en échec ou illisible » ; la doublure actuelle ignore ses arguments (elle doit répondre à `--version`) et le cas « absente » exige un `PATH` dont les dossiers portant `openspec` sont retirés (garde-fous-d-agent › Un poste à une autre version de la CLI OpenSpec est signalé au début de session) ; vérifier que « Version différente » échoue
- [ ] 2.2 AUD-SEC-20 — Correction : compléter `.claude/hooks/session_start.py` (D3) et sa ligne dans `docs/developer/ai-configuration.md` ; vérifier par l'auto-test. La modification d'un hook demande la confirmation de l'utilisateur **(manuelle)**

## 3. Base du schéma comparé (AUD-SEC-20)

- [ ] 3.1 AUD-SEC-20 — Rejouer « Comparer au schéma officiel » à la version 2.4.1 : reporter dans `openspec/schemas/detailed-uml/` les évolutions de format de `schema.yaml` amont, ou écrire pourquoi aucune n'est à reporter, puis mettre à jour la version et les empreintes du tableau ; vérifier par `openspec schema validate detailed-uml`, `openspec validate --all --strict` et le test d'archivage du guide sur une copie isolée

## 4. Clôture

- [ ] 4.1 Mettre à jour la matrice de traçabilité du design en nommant les preuves manquantes ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [ ] 4.2 Rejouer `python .claude/scripts/run_gates.py`, `check-ci-wiring.py` et `check-single-execution.py` ; vérifier qu'ils passent
- [ ] 4.3 Valider les spécifications et les dossiers : `openspec validate --all --strict` et `python scripts/docs/check-capability-dossiers.py`
- [ ] 4.4 Lister les documents à mettre à jour avant archivage (`SUIVI.md`, `supply-chain.md`, `quality-gates.md`, `ai-configuration.md`, `openspec-detailed-uml.md`) et le reste d'archivage (dossier `garde-fous-d-agent`) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Dans le commit d'archivage, ajouter les lignes des deux nouvelles exigences au dossier `garde-fous-d-agent` (le gate refuse une exigence absente de la spec de référence), puis `check-capability-dossiers.py`.
- Archiver le changement après revue (`openspec archive fixer-la-version-de-la-cli-openspec -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
