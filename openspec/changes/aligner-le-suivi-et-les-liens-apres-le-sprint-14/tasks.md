# Tasks

## 1. Liens des changements archivés (AUD-QUA-20)

- [ ] 1.1 Rouge : écrire `scripts/docs/test_check_archived_change_links.py` (cas refusé et accepté par scénario de controles-de-fusion › « Les liens relatifs des changements archivés mènent à un fichier du dépôt » et › « Un lien archivé sans cible n'est toléré que par une liste nominative ») ; constater l'échec faute de gate
- [ ] 1.2 Correction : écrire `scripts/docs/check-archived-change-links.py` (`gate_cli.py`, racine en paramètre) ; constater que les cas sur arbres temporaires passent et que le gate rend 1 sur les quinze liens du dépôt
- [ ] 1.3 Corriger la cible des quinze liens, sans toucher la prose ni les libellés ; vérifier par le gate (code 0) et par `git diff --word-diff`
- [ ] 1.4 Câbler le gate et son auto-test au job `invariants` de `.github/workflows/pr-ci.yml` ; vérifier par `check-ci-wiring.py`, `check-single-execution.py`, `check-workflow-pins.py` et `check-audit-remediation-v2.py`
- [ ] 1.5 Documentation : section du gate dans `docs/developer/quality-gates.md` ; règle de recalcul dans `.claude/rules/openspec.md`, `openspec/config.yaml` (opération `archive`), `docs/developer/openspec-detailed-uml.md`, `.claude/commands/minos/audit-archive.md` et règle 4 de `docs/project/audits/README.md` ; vérifier par relecture et `openspec validate --all --strict`

## 2. Versions recopiées dans arc42 (AUD-QUA-19)

- [ ] 2.1 Constater les lignes rendues par la commande de controles-de-fusion › « Les vues arc42 n'écrivent aucune version de pilote ni de bibliothèque Java », retirer ces versions de `04-strategie-solution.md`, `05-vue-blocs.md` et `08-concepts-transverses.md` avec un renvoi aux POM ; vérifier par la même commande (aucune ligne) et `check-module-boundaries.py` (règle A9)

## 3. Suivi et index des audits (AUD-QUA-18)

- [ ] 3.1 Réécrire la cellule « État » de l'audit en cours dans `docs/project/audits/README.md` ; vérifier contre `openspec/changes/` et `ETAT-2026-12-06.md`
- [ ] 3.2 `SUIVI.md` : phrase sur `java-api.md`, phrase sur l'interface à méthode `default`, paragraphe « État au 2026-12-12 », section « Sprint 15 » et décisions du propriétaire ; vérifier contre `docs/user/java-api.md` et `quality-gates.md`

## 4. Clôture

- [ ] 4.1 Mettre à jour la matrice de traçabilité du design avec les noms réels des cas d'auto-test
- [ ] 4.2 `openspec validate --all --strict`, `python scripts/docs/check-capability-dossiers.py`, `python .claude/scripts/run_gates.py --fast`
- [ ] 4.3 Après fusion : archiver le changement, recalculer ses liens relatifs, ajouter les trois lignes de traçabilité au dossier `docs/architecture/diagrams/capacites/controles-de-fusion.md` et mettre à jour `SUIVI.md`

## Workflow follow-up

- Archiver après revue et fusion ; `check-capability-dossiers.py` et `check-archived-change-links.py` verts dans le même commit.
