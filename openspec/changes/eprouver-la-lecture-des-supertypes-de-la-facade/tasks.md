# Tasks

## 1. Lecture des supertypes de la façade (AUD-TST-17, seconde moitié)

- [x] 1.1 Rouge : rejouer en copie les mutants (a) à (g) du design contre les auto-tests du HEAD et constater que chacun survit ; écrire dans `scripts/architecture/test_check_module_boundaries_facade.py`, classe `MinosApplicationDeclarationRuleTest`, un cas isolé par scénario de frontieres-de-modules › Les clauses de supertypes de la façade sont lues sans refus à tort — Fait : les sept mutants survivent aux 434 auto-tests du HEAD ; sept cas écrits
- [x] 1.2 Preuve : constater que les cas passent contre le garde du HEAD et que chacun des sept mutants, rejoué en copie, est tué par le cas prévu ; compiler chaque forme donnée pour valide avec `javac --release 21`. Si une forme valide était refusée, corriger `module_boundary_facade.py` au minimum (D4) — Preuve : 82 cas de la façade OK sans modifier le garde ; (a) à (g) tués, chacun par le cas prévu, (f) aussi par le cas du joker ; (h), trouvé à la relecture, tué par le cas de l'interface générique ; quinze formes valides compilées

## 2. Clôture

- [x] 2.1 Matrice de traçabilité du design relue avec les noms réels des tests ; vérifier qu'aucune ligne n'affirme une couverture sans preuve — Fait
- [x] 2.2 Rejouer les six `test_check_module_boundaries*.py`, `check-module-boundaries.py`, `check-ci-wiring.py`, `check-single-execution.py`, `python scripts/docs/check-capability-dossiers.py`, `openspec validate --all --strict` et `python .claude/scripts/run_gates.py --fast` — Preuve : 441 auto-tests OK, gates nommés à 0, 24 éléments validés, gates rapides tous verts
- [ ] 2.3 Archiver le changement et ajouter au dossier `docs/architecture/diagrams/capacites/frontieres-de-modules.md` la ligne de traçabilité de l'exigence, puis consigner l'état d'AUD-TST-17 dans `docs/project/audits/2026-11-15/SUIVI.md` ; vérifier par `check-capability-dossiers.py` et `test_check_module_boundaries_documents.py`

## Workflow follow-up

- Le constat AUD-TST-17 n'est clos qu'avec sa première moitié, portée par un autre changement du sprint 15.
