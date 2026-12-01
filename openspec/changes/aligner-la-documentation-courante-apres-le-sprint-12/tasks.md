# Tasks

## 1. Fabrique retirée (AUD-QUA-13)

- [x] 1.1 Rouge : exécuter la commande du scénario (frontieres-de-modules › La documentation courante ne présente aucune fabrique retirée des cas d'usage) ; constater les lignes `java-indexing-via-wsl.md:19` et `indexation-java-via-wsl.md:46,95,140`
- [x] 1.2 Correction : désigner `MinosApplication.projectIndexingViaWsl(distribution)` dans la page développeur, le texte, la vue de composants et la séquence du dossier (D3) ; vérifier que la commande se termine avec le code 1 et que les deux blocs Mermaid se rendent
- [x] 1.3 Références : relire chaque `chemin:ligne` d'`indexation-java-via-wsl.md`, corriger les six du design et tout autre écart (D2) ; vérifier chaque référence en affichant les lignes citées
- [x] 1.4 Preuve : sur une copie de travail qui réintroduit `ProjectIndexingUseCase.viaWsl`, constater que la commande rend la ligne ; `check-capability-dossiers.py`, `check-current-docs.py`, `product-facts.py --check`

## 2. Suivi du sprint 12 (AUD-QUA-14)

- [x] 2.1 Rouge : comparer les dossiers d'`openspec/changes/archive/` datés depuis le 2026-11-15 au texte de `SUIVI.md` ; constater que seul `viser-le-bon-auto-test-dans-les-scenarios-de-frontieres` manque
- [x] 2.2 Correction dans `SUIVI.md` : ligne du changement omis (PR #844, archivé par la PR #848, exigences `MODIFIED` de `frontieres-de-modules`) ; « Une seule exigence `MODIFIED` » limitée aux cinq changements des constats ; PR hors constat #839 à #852 avec leur objet (#839 et #841 : archivages) ; vérifier chaque numéro par `gh pr view`
- [x] 2.3 Compléter la section « Sprint 13 » de `SUIVI.md` : statut, PR et restes des trois changements ; vérifier que chacun y est nommé par son nom exact
- [x] 2.4 Preuve : rejouer la comparaison de 2.1, sans résultat

## 3. Dossier d'audit

- [x] 3.1 **(manuelle)** Confirmer que les fichiers du vérificateur non commités (`ETAT-2026-11-29.md`, `README.md`, `findings.json`, `findings.md`, `sprints.md`, `sprints-meta.json`) entrent dans la PR ; ne pas les éditer
- [x] 3.2 Mettre à jour la ligne « Audit en cours » de `docs/project/audits/README.md` (vérification du 29/11, « le sprint 13 traite les quatre constats ouverts, non revérifié ») ; vérifier que `ETAT-2026-11-29.md` est suivi et que les liens se résolvent

## 4. Clôture

- [x] 4.1 Mettre à jour la matrice de traçabilité du design
- [x] 4.2 `openspec validate --all --strict` et `python .claude/scripts/run_gates.py --fast`
- [x] 4.3 Lister les documents à mettre à jour avant archivage ; vérifier que chacun est fait ou nommé comme reste

## Workflow follow-up

- Archiver le changement après revue (`openspec archive aligner-la-documentation-courante-apres-le-sprint-12 -y`) puis, dans le même commit, ajouter la ligne de traçabilité de l'exigence dans `frontieres-de-modules.md` (sans décompte en chiffres) et nommer le changement archivé dans `SUIVI.md` ; vérifier `check-capability-dossiers.py` et `test_check_module_boundaries_documents.py`.
