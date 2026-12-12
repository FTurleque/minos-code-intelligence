# Tasks

## 1. Liens des changements archivés (AUD-QUA-20)

- [x] 1.1 Rouge : écrire `scripts/docs/test_check_archived_change_links.py` (cas refusé et accepté par scénario de controles-de-fusion › « Les liens relatifs des changements archivés mènent à un fichier du dépôt » et › « Un lien archivé sans cible n'est toléré que par une liste nominative ») ; constater l'échec faute de gate — preuve (2026-12-12) : auto-test en erreur `FileNotFoundError: … check-archived-change-links.py` avant l'écriture du gate
- [x] 1.2 Correction : écrire `scripts/docs/check-archived-change-links.py` (`gate_cli.py`, racine en paramètre) ; constater que les cas sur arbres temporaires passent et que le gate rend 1 sur les quinze liens du dépôt — preuve (2026-12-12) : gate au code 1 sur les quinze liens de la mesure (et sur son câblage absent) ; 22 cas d'auto-test ; seize mutations du gate, chacune refusée par un cas sur arbre temporaire ; après relecture indépendante, 28 cas : barre oblique inverse, bloc de code d'une liste numérotée, code en ligne à trois accents graves, `design.md:42`, note de bas de page
- [x] 1.3 Corriger la cible des quinze liens, sans toucher la prose ni les libellés ; vérifier par le gate (code 0) et par `git diff --word-diff` — preuve (2026-12-12) : gate au code 0, 18 liens relatifs dans 879 fichiers ; `git diff --word-diff` ne montre que des cibles de liens
- [x] 1.4 Câbler le gate et son auto-test au job `invariants` de `.github/workflows/pr-ci.yml` ; vérifier par `check-ci-wiring.py`, `check-single-execution.py`, `check-workflow-pins.py` et `check-audit-remediation-v2.py` — preuve (2026-12-12) : `check-ci-wiring.py`, `test_check_ci_wiring.py`, `check-single-execution.py`, `check-workflow-pins.py` et `check-audit-remediation-v2.py` verts ; exécution par le job `invariants` non constatée avant la PR
- [x] 1.5 Documentation : section du gate dans `docs/developer/quality-gates.md` ; règle de recalcul dans `.claude/rules/openspec.md`, `openspec/config.yaml` (opération `archive`), `docs/developer/openspec-detailed-uml.md`, `.claude/commands/minos/audit-archive.md` et règle 4 de `docs/project/audits/README.md` ; vérifier par relecture et `openspec validate --all --strict` — preuve (2026-12-12) : pages et règles modifiées ; `openspec validate --all --strict` sans échec

## 2. Versions recopiées dans arc42 (AUD-QUA-19)

- [x] 2.1 Constater les lignes rendues par la commande de controles-de-fusion › « Les vues arc42 n'écrivent aucune version de pilote ni de bibliothèque Java », retirer ces versions de `04-strategie-solution.md`, `05-vue-blocs.md` et `08-concepts-transverses.md` avec un renvoi aux POM ; vérifier par la même commande (aucune ligne) et `check-module-boundaries.py` (règle A9) — preuve (2026-12-12) : sept lignes rendues avant correction (PostgreSQL et Jackson, JGit deux fois, liaisons SCIP, SDK MCP trois fois) ; aucune après ; `check-module-boundaries.py` vert

## 3. Suivi et index des audits (AUD-QUA-18)

- [x] 3.1 Réécrire la cellule « État » de l'audit en cours dans `docs/project/audits/README.md` ; vérifier contre `openspec/changes/` et `ETAT-2026-12-06.md` — preuve (2026-12-12) : `openspec/changes/` de `origin/main` ne contient que `archive/` ; nombres relus dans `ETAT-2026-12-06.md`
- [x] 3.2 `SUIVI.md` : phrase sur `java-api.md`, phrase sur l'interface à méthode `default`, paragraphe « État au 2026-12-12 », section « Sprint 15 » et décisions du propriétaire ; vérifier contre `docs/user/java-api.md` et `quality-gates.md` — preuve (2026-12-12) : `docs/user/java-api.md:402-428` ; `git grep` au tag `v1.3.0` : `KnowledgeExportUseCase.of` présent, `knowledgeExport()` absent

## 4. Clôture

- [x] 4.1 Mettre à jour la matrice de traçabilité du design avec les noms réels des cas d'auto-test — preuve (2026-12-12) : matrice complétée
- [x] 4.2 `openspec validate --all --strict`, `python scripts/docs/check-capability-dossiers.py`, `python .claude/scripts/run_gates.py --fast` — preuve (2026-12-12) : 24 éléments sur 24, 23 dossiers, 32 gates sur 32 ; `archgate check` : 11 règles sur 11
- [ ] 4.3 Après fusion : archiver le changement, recalculer ses liens relatifs, ajouter les trois lignes de traçabilité au dossier `docs/architecture/diagrams/capacites/controles-de-fusion.md` et mettre à jour `SUIVI.md`

## Workflow follow-up

- Archiver après revue et fusion ; `check-capability-dossiers.py` et `check-archived-change-links.py` verts dans le même commit.
