# Tasks

## 1. Supertypes de la façade (AUD-ARC-20)

- [x] 1.1 Rouge : dans `scripts/architecture/test_check_module_boundaries_facade.py`, classe `MinosApplicationDeclarationRuleTest`, écrire les cas des scénarios de frontieres-de-modules › La façade n'hérite d'aucune classe et n'implémente que des interfaces listées (superclasse, paramètre de type borné accepté, interface hors liste, entrée inutilisée), en CRLF, LF et CR seul ; constater que les refus attendus échouent parce que le garde accepte — Rouge constaté : 15 sous-cas en échec `AssertionError: RuntimeError not raised` (superclasse, interface hors liste, entrée inutilisée, chacun en CRLF, LF et CR seul) ; le cas du paramètre de type borné passe
- [x] 1.2 Correction : après décision D1 du propriétaire, lire les clauses `extends` et `implements` de `facade_declaration` dans `module_boundary_facade.py`, paramètres de type retirés par `type_parameters_end` (`:75-90`), et ajouter `FACADE_SUPERTYPES` (D1, D2). Les arbres temporaires qui déclarent `public final class MinosApplication {` sans `implements` (`test_check_module_boundaries_facade.py:24`, `:208`, `:217`, `:311`, `:548`) reçoivent `implements AutoCloseable` ; la variante sans `implements` de `:627`, qui attend 0, est retirée au profit du cas « Entrée inutilisée ». Vérifier que toute la suite passe (65 cas au HEAD, plus les nouveaux) — Fait : `FACADE_SUPERTYPES`, `top_level_clauses`, `minos_application_supertypes` ; suite : 69 cas OK
- [x] 1.3 Preuve : `python scripts/architecture/check-module-boundaries.py` rend 0 sur le dépôt ; rejouer en copie une façade `extends BaseFacade` (superclasse du même module qui rend un type du moteur) et constater le code 1 — Preuve : code 0 sur le dépôt ; copie avec `extends BaseFacade` : code 1 en CRLF, LF et CR seul (code 0 avec le garde d'avant la correction)

## 2. Clauses `throws` (AUD-TST-16)

- [x] 2.1 Cas : écrire `CommitUncertainException` dans l'arbre temporaire du moteur du `setUp` de la classe (`:566-569`, à côté de `ProjectRegistry` et `IndexingFailure`) et l'importer dans le cas concerné ; écrire les cas des scénarios de frontieres-de-modules › Les clauses `throws` de la façade sont lues en entier (D4). Ils passent au HEAD, car le comportement est déjà correct : le rouge est celui des mutants (2.2) — Fait : cinq cas, suite à 74 cas OK
- [x] 2.2 Preuve : rejouer en copie les mutants 1 à 5 de D4 ; constater qu'au moins un cas de 2.1 rougit pour chacun ; écrire l'équivalence du mutant 6 dans la docstring de `signature_tail` — Preuve : mutants 1 à 5 tués, chacun par le seul cas prévu de 2.1 ; équivalence du mutant 6 écrite

## 3. Documentation (AUD-ARC-20, AUD-TST-16)

- [x] 3.1 Docstrings de `check_minos_application_accessors` et du module (supertypes, limites restantes), puce A11 de `docs/developer/quality-gates.md` ; vérifier par `python scripts/architecture/test_check_module_boundaries_documents.py` — Preuve : `test_check_module_boundaries_documents.py` OK
- [x] 3.2 Compléter la proposition de texte pour ARCH-0087 dans `docs/project/audits/2026-11-15/SUIVI.md`, section « Sprint 12 » (supertypes de la façade ; puce « Revue » réduite aux interfaces du JDK), sans modifier l'ADR ; vérifier par relecture — Fait : puce « supertypes de la façade » ajoutée, puce « Revue » réduite ; ADR inchangé

## 4. Clôture

- [x] 4.1 Mettre à jour la matrice de traçabilité du design avec les noms réels des tests ; vérifier qu'aucune ligne n'affirme une couverture sans preuve — Fait
- [x] 4.2 `openspec validate --all --strict`, `python scripts/docs/check-capability-dossiers.py`, `check-ci-wiring.py`, `check-single-execution.py` et `python .claude/scripts/run_gates.py --fast` — Preuve : 29 éléments validés, 22 dossiers cohérents, `check-ci-wiring.py` et `check-single-execution.py` SUCCESS, 30/30 gates
- [x] 4.3 Lister les documents à mettre à jour avant archivage (dossier `frontieres-de-modules.md`, `quality-gates.md`, `SUIVI.md`) ; vérifier que chacun est fait ou nommé comme reste — `quality-gates.md` et `SUIVI.md` faits ; reste le dossier `frontieres-de-modules.md`, mis à jour à l'archivage (« Workflow follow-up »)

## Workflow follow-up

- Archiver après `lire-l-en-tete-et-les-throws-de-la-facade-dans-a11`, dont l'exigence et la ligne de traçabilité entrent d'abord dans la spécification et le dossier ; ajouter dans le même commit les lignes de traçabilité des deux exigences au dossier `docs/architecture/diagrams/capacites/frontieres-de-modules.md` (sans décompte en chiffres) ; vérifier `check-capability-dossiers.py` et `test_check_module_boundaries_documents.py`.
- **(manuelle)** Le propriétaire décide du texte d'ARCH-0087.
