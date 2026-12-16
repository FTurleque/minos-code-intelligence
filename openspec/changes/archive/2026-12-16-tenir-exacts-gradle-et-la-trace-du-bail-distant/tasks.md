## 1. Versions de Gradle (AUD-QUA-25)

- [x] 1.1 AUD-QUA-25 — Rouge : ajouter à `scripts/quality/test_check_toolchain_baseline.py` les cas des scénarios « Version périmée dans l'état du produit », « Autres écritures de la version » et « Version d'un autre outil » (socle-d-execution › Les versions de Gradle écrites dans la documentation courante sont celles du wrapper) ; vérifier que les cas de refus échouent parce que le gate rend 0
- [x] 1.2 AUD-QUA-25 — Correction : étendre la règle 2 de `check-toolchain-baseline.py` selon D1, avec la limite écrite dans son docstring ; vérifier par l'auto-test ; sur le dépôt non corrigé le gate rend encore 0, la mention périmée de `code-audit.md` étant hors motif (limite de D1)
- [x] 1.3 AUD-QUA-25 — Documents : rétablir « Docker 29.9.3 » dans `docs/project/governance/STATUS.md` (D4), retirer la version recopiée de `docs/developer/quality/code-audit.md` (D2) et de `.claude/skills/minos-dependency-update/SKILL.md` (D3) ; vérifier par `check-toolchain-baseline.py`, `check-current-docs.py`, `product-facts.py --check` et `git grep -nE "9\.9\.[0-9]" -- docs/developer .claude/skills`
- [x] 1.4 AUD-QUA-25 — Documentation : décrire la règle et sa limite dans `docs/developer/quality-gates.md`, compléter « Compliance and Enforcement » de GEN-0077 ; vérifier par `archgate check`

## 2. Trace des tests de bail (AUD-QUA-26)

- [x] 2.1 AUD-QUA-26 — Compléter la ligne « L'attente d'un verrou de mutation est prouvée par un signal observé » de `docs/architecture/diagrams/capacites/persistance-snapshots.md` avec les tests et plateformes de D5, statut « partielle » ; vérifier que chaque méthode citée existe (`git grep -n "void <méthode>"`) et que `check-capability-dossiers.py` passe

## 3. Clôture

- [x] 3.1 Mettre à jour la matrice de traçabilité du design en nommant les preuves manquantes ; vérifier qu'aucune ligne n'affirme une couverture sans preuve
- [x] 3.2 Rejouer `python .claude/scripts/run_gates.py --fast` ; vérifier qu'il passe
- [x] 3.3 Valider les spécifications et les dossiers : `openspec validate --all --strict` et `python scripts/docs/check-capability-dossiers.py`
- [x] 3.4 Lister les documents à mettre à jour avant archivage (`SUIVI.md`, dossier `persistance-snapshots`, `quality-gates.md`, GEN-0077) et le reste d'archivage (dossier `socle-d-execution`) ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Dans le commit d'archivage, ajouter la ligne de la nouvelle exigence au dossier `socle-d-execution` (le gate refuse une exigence absente de la spec de référence), puis `check-capability-dossiers.py`.
- Archiver le changement après revue (`openspec archive tenir-exacts-gradle-et-la-trace-du-bail-distant -y`), puis vérifier que la spec de référence garde sa section `## Documentation liée`.
