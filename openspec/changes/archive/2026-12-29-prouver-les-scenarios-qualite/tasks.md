# Tasks

## 1. Contrôle des preuves (AUD-DOC-11)

- [x] 1.1 Rouge : dans `scripts/docs/test_check_capability_dossiers.py`, ajouter deux pages conformes à l'arbre de `run_gate`, puis un cas par scénario des deux exigences de `controles-de-fusion`, chacun appelant `check(root)` ; vérifier que les cas de refus échouent parce que le gate accepte tout
- [x] 1.2 Correction : ajouter la règle à `scripts/docs/check-capability-dossiers.py` (en-tête et limites compris), appelée par `check()`, en réutilisant `proof_paths`, `proof_members` et `member_problem` ; vérifier que l'auto-test passe et que retirer l'appel depuis `check()` le fait échouer
- [x] 1.3 Constater le rouge réel : sur les pages non corrigées, le gate refuse `RelationshipNormalizerTest` et `SnapshotIntegrityServiceTest` dans les deux pages ; noter la sortie

## 2. Correction des pages (AUD-DOC-11)

- [x] 2.1 Récrire QS-1 à QS-7 de `docs/architecture/arc42/10-exigences-qualite.md` selon les dispositions du design (stimulus, mesure, seuil et vérification cohérents entre eux ; stimulus de QS-1 et origine de QS-5 compris) ; relire chaque test cité pour confirmer qu'il prouve la phrase
- [x] 2.2 Aligner `docs/architecture/quality/scenarios.md` ; vérifier par `python scripts/docs/check-capability-dossiers.py`
- [x] 2.3 Corriger les commandes `find-symbol` et `loadActiveQueryView` dans `06-vue-execution.md`, `seq-indexation-nominale.md` et `seq-mcp-startup.md` ; vérifier que `git grep -nE "find-symbol.*--name|loadActiveQueryView" -- docs/architecture` ne rend plus que `adr/ARCH-0056` et la ligne « déprécié » de `capacites/persistance-snapshots.md`, justes toutes deux
- [x] 2.4 Documentation : décrire la règle et sa limite dans `docs/developer/quality-gates.md` ; compléter la vue « Que lit le contrôle des dossiers dans un dossier ? » et ajouter la vue d'activité dans `docs/architecture/diagrams/capacites/controles-de-fusion.md`, puis le nombre de diagrammes de l'index

## 3. Clôture

- [x] 3.1 Mettre à jour la matrice de traçabilité du design en nommant les preuves manquantes
- [x] 3.2 Vérifier le dossier par `python scripts/docs/check-capability-dossiers.py`, les liens par `python scripts/docs/check-archived-change-links.py` et les specs par `openspec validate --all --strict`
- [x] 3.3 Rejouer `python .claude/scripts/run_gates.py --fast`, `python scripts/docs/test_check_capability_dossiers.py` et `openspec validate --all --strict` ; la série complète est lancée par le pilote sur le résultat intégré
- [x] 3.4 Lister les documents restants avant archivage (STATUS, ROADMAP) et dire pour chacun fait ou sans objet : STATUS et ROADMAP sans objet, ils ne citent aucun scénario qualité ; reste le rattachement des deux exigences à la traçabilité du dossier, à l'archivage

## Workflow follow-up

- Archiver le changement sur la branche de campagne, avant le push (`openspec archive prouver-les-scenarios-qualite -y`), puis vérifier que la spec garde sa section `## Documentation liée`.
- À l'archivage, déplacer dans `## Traçabilité` les deux lignes de `## Exigences à rattacher à l'archivage` du dossier `controles-de-fusion`, retirer cette section, puis rejouer `check-capability-dossiers.py`.
