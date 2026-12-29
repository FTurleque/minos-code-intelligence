# Tasks

## 1. Contrôle des preuves (AUD-DOC-11)

- [ ] 1.1 Rouge : dans `scripts/docs/test_check_capability_dossiers.py`, ajouter deux pages conformes à l'arbre de `run_gate`, puis un cas par scénario des deux exigences de `controles-de-fusion`, chacun appelant `check(root)` ; vérifier que les cas de refus échouent parce que le gate accepte tout
- [ ] 1.2 Correction : ajouter la règle à `scripts/docs/check-capability-dossiers.py` (en-tête et limites compris), appelée par `check()`, en réutilisant `proof_paths`, `proof_members` et `member_problem` ; vérifier que l'auto-test passe et que retirer l'appel depuis `check()` le fait échouer
- [ ] 1.3 Constater le rouge réel : sur les pages non corrigées, le gate refuse `RelationshipNormalizerTest` et `SnapshotIntegrityServiceTest` dans les deux pages ; noter la sortie

## 2. Correction des pages (AUD-DOC-11)

- [ ] 2.1 Récrire QS-1 à QS-7 de `docs/architecture/arc42/10-exigences-qualite.md` selon les dispositions du design (stimulus, mesure, seuil et vérification cohérents entre eux ; stimulus de QS-1 et origine de QS-5 compris) ; relire chaque test cité pour confirmer qu'il prouve la phrase
- [ ] 2.2 Aligner `docs/architecture/quality/scenarios.md` ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [ ] 2.3 Corriger les commandes `find-symbol` et `loadActiveQueryView` dans `06-vue-execution.md`, `seq-indexation-nominale.md` et `seq-mcp-startup.md` ; vérifier que `git grep -nE "find-symbol.*--name|loadActiveQueryView" -- docs/architecture` ne rend plus que `adr/ARCH-0056` et la ligne « déprécié » de `capacites/persistance-snapshots.md`, justes toutes deux
- [ ] 2.4 Documentation : décrire la règle et sa limite dans `docs/developer/quality-gates.md` ; compléter la vue « Que lit le contrôle des dossiers dans un dossier ? » et ajouter la vue d'activité dans `docs/architecture/diagrams/capacites/controles-de-fusion.md`, puis le nombre de diagrammes de l'index

## 3. Clôture

- [ ] 3.1 Mettre à jour la matrice de traçabilité du design en nommant les preuves manquantes
- [ ] 3.2 Vérifier le dossier par `python scripts/docs/check-capability-dossiers.py`, les liens par `python scripts/docs/check-archived-change-links.py` et les specs par `openspec validate --all --strict`
- [ ] 3.3 Rejouer `python .claude/scripts/run_gates.py`
- [ ] 3.4 Lister les documents restants avant archivage (STATUS, ROADMAP) et dire pour chacun fait ou sans objet

## Workflow follow-up

- Archiver le changement sur la branche de campagne, avant le push (`openspec archive prouver-les-scenarios-qualite -y`), puis vérifier que la spec garde sa section `## Documentation liée`.
- À l'archivage, ajouter au dossier `controles-de-fusion` une ligne de traçabilité par exigence nouvelle, puis rejouer `check-capability-dossiers.py`.
