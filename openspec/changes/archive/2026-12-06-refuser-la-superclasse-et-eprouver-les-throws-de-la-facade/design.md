# Design

## Contexte

Motivation : voir `proposal.md`. La lecture A11 de la façade vit dans `scripts/architecture/module_boundary_facade.py`, importé par `check-module-boundaries.py` ; son auto-test est `scripts/architecture/test_check_module_boundaries_facade.py` (job `invariants`, `pr-ci.yml:177`).

## État vérifié au HEAD

Commit `b64e8ff6` (`origin/main`).

| Fait | Preuve |
|---|---|
| `facade_declaration` rend le texte de la déclaration, du nom à l'accolade du corps | `scripts/architecture/module_boundary_facade.py:400-405` |
| `minos_application_engine_declaration` ne retient que les types du moteur et `MinosApplicationComposer` nommés dans ce texte | `module_boundary_facade.py:408-426` |
| Les membres lus sont ceux du fichier de la façade (`public_members(code, "MinosApplication")`) : une superclasse n'est jamais ouverte | `module_boundary_facade.py:441` |
| Les limites déclarées citent la méthode héritée d'une interface, pas d'une superclasse | `module_boundary_facade.py:471-473` ; `docs/project/audits/2026-11-15/SUIVI.md`, section « Sprint 12 », puce « Revue » de la proposition ARCH-0087 |
| La façade se déclare `public final class MinosApplication implements AutoCloseable` | `minos-application/src/main/java/com/minos/application/MinosApplication.java:70` |
| Aucune règle n'exige `final` ni n'interdit `extends` | `module_boundary_facade.py` : `final` n'apparaît que dans `PUBLIC_MODIFIERS` (`:42`) |
| `SIGNATURE_END` vaut `[;{]` ; `signature_tail` échoue sur une signature déséquilibrée ou sans `{` ni `;` | `module_boundary_facade.py:49`, `:189-205` |
| `minos_application_engine_throws` ajoute `MinosApplicationComposer` quand le texte lu le nomme | `module_boundary_facade.py:429-447` |
| `MinosApplicationDeclarationRuleTest` couvre déclaration, racine dans la déclaration, `throws` d'un type du moteur (une forme par cas), fins de ligne, déclaration introuvable, façade réelle | `test_check_module_boundaries_facade.py:559-687` |
| Les arbres temporaires de la suite déclarent `public final class MinosApplication {` sans `implements` ; une variante sans `implements` attend 0 | `test_check_module_boundaries_facade.py:24`, `:208`, `:217`, `:311`, `:548` ; `:627` |
| Le `setUp` de `MinosApplicationDeclarationRuleTest` n'écrit que `ProjectRegistry` et `IndexingFailure` dans le moteur temporaire ; `CommitUncertainException` existe dans le vrai moteur | `test_check_module_boundaries_facade.py:566-569` ; `minos-engine/src/main/java/com/minos/io/CommitUncertainException.java:13` |
| Les paramètres sont lus (`parameter_declarations`, même message `A11 unbalanced MinosApplication signature`) avant les `throws` | `module_boundary_facade.py:184`, `:382`, `:497` |
| Aucun cas ne met `MinosApplicationComposer` dans un `throws`, ni deux types du moteur dans une clause, ni une signature terminée par `;`, ni une signature déséquilibrée ou sans corps dans un `throws` | même fichier, relu en entier pour ces formes |

Non rejoué ici : la façade à superclasse (copie git du dépôt) et les six mutants ; établis par l'audit (`findings.json`, AUD-ARC-20 et AUD-TST-16). La lecture du code ci-dessus suffit à établir que la superclasse n'est pas ouverte et que les cas manquent.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| L'action se limite à la superclasse ; une interface du même module avec une méthode `default` qui rend un type du moteur passe aussi (limite déclarée « méthode héritée d'une interface ») | `findings.json`, AUD-ARC-20 | `module_boundary_facade.py:471-473` | Liste fermée des types de `implements` (D1) ; la limite se réduit aux interfaces du JDK |
| L'action propose « refuser `extends` ou exiger `final` » ; `final` n'empêche pas d'hériter d'une superclasse | `findings.json`, AUD-ARC-20 | sémantique Java | Refuser `extends` (D2) ; `final` hors règle (D3) |
| Le mutant 6 (arrêt au premier `)`) est équivalent tant que les annotations sont retirées avant lecture | `findings.json`, AUD-TST-16 | `module_boundary_facade.py:235` (`without_annotations`) | Pas de cas ; l'équivalence est écrite dans la docstring de `signature_tail` |
| L'action nomme `MinosApplicationDeclarationRuleTest` comme fichier ; c'est une classe de `test_check_module_boundaries_facade.py` | `findings.json`, AUD-TST-16 | `test_check_module_boundaries_facade.py:559` | Cas ajoutés à cette classe |

## Exigences couvertes

`frontieres-de-modules` › « La façade n'hérite d'aucune classe et n'implémente que des interfaces listées » (D1, D2) et « Les clauses `throws` de la façade sont lues en entier » (D4).

## Objectifs et non-objectifs

Objectif : aucun type du moteur ne rejoint la surface de la façade par héritage, et chaque chemin de lecture des clauses `throws` est tenu par un cas. Non-objectif : résoudre l'héritage par compilation.

## Responsabilités et frontières des composants

Non applicable : aucune dépendance entre modules du reactor ne change.

## Modèle de domaine et invariants

Invariant : la déclaration de `MinosApplication` n'a pas d'`extends`, et chaque type de son `implements` figure dans `FACADE_SUPERTYPES` ; chaque entrée de `FACADE_SUPERTYPES` est utilisée.

## Traitements et interactions

Le texte de `facade_declaration` est découpé en clauses (`extends`, `implements`, `permits`) après retrait des paramètres de type par `type_parameters_end` (`module_boundary_facade.py:75-90`), sans quoi `<T extends Comparable<T>>` serait lu comme une clause `extends` ; les types de `implements` sont lus par nom simple ou qualifié, arguments de type retirés. `permits` n'est pas refusé : il reste lu par la règle des types du moteur, et une classe `sealed … permits` sans `implements` déclenche le cliquet de la liste.

## États et transitions

Non applicable : lecture sans état.

## Contrats d'interface

Le garde garde ses options et ses codes de sortie. Deux messages A11 nouveaux : `MinosApplication extends <type>` et `MinosApplication implements <type>, absent de FACADE_SUPERTYPES` ; un message de cliquet pour une entrée inutilisée.

## Persistance et intégrité

Non applicable : aucune écriture.

## Transactions, concurrence et idempotence

Non applicable : lecture seule.

## Sécurité et isolation

Non applicable : garde de CI.

## Erreurs et reprise

Fail-closed : clause `implements` illisible (accolade, parenthèse ou chevron déséquilibré), le garde échoue.

## Observabilité

Non applicable : sortie du garde.

## Performance et mesure

Non applicable : une lecture de plus sur un seul fichier.

## Compatibilité, migration et retour arrière

La façade du HEAD passe (`implements AutoCloseable`, sans `extends`). Retour arrière par annulation du commit.

## Diagrammes

Non applicable : changement d'outillage.

## Décisions

**D1 — Liste fermée des types de `implements`.** [Décision] Recommandation : `FACADE_SUPERTYPES = {"AutoCloseable"}`, cliquet. Ajouter une interface demande de modifier la table et de relire ses méthodes `default`. Alternative : ne refuser que `extends` et garder la limite de l'interface écrite. **Décision du propriétaire attendue.**

**D2 — Toute clause `extends` est refusée.** [Décision] La façade n'a aucune raison d'hériter d'une classe ; un refus sans table est plus simple qu'une lecture de la superclasse, que le garde ne peut pas résoudre sans compilation.

**D3 — `final` hors règle.** [Décision] Une sous-classe de la façade est une autre classe, hors d'A11 ; l'exiger ne ferme aucune fuite de la surface de `MinosApplication`.

**D4 — Un cas par chemin de lecture.** [Décision] Cinq cas ajoutés à `MinosApplicationDeclarationRuleTest` : `throws MinosApplicationComposer` (refus) ; `throws IndexingFailure, CommitUncertainException` (deux problèmes, la seconde exception écrite dans le moteur temporaire) ; méthode `native … ;` qui lève un type du moteur, **dernier membre** du fichier (refus nommant la méthode) ; fin de signature aux parenthèses non refermées que `parameter_declarations` accepte (échec `unbalanced`) ; méthode `throws java.io.IOException` sans `{` ni `;` en fin de fichier (échec `unbalanced`). Mutants rejoués en copie : (1) `COMPOSITION_ROOT_TYPE.search(tail)` retiré de `minos_application_engine_throws` ; (2) `engine_types_in(tail)[:1]` ; (3) `SIGNATURE_END` réduit à `[{]` ; (4) `signature_tail` rend le reste du texte au lieu d'échouer quand la boucle s'achève sans que la profondeur revienne à 0 ; (5) `signature_tail` rend le reste du texte au lieu d'échouer quand ni `{` ni `;` ne suit. Une parenthèse non refermée dans la liste de paramètres ne convient pas au cas (4) : `parameter_declarations` échoue avant avec le même message. Un `throws` d'un type du moteur ne convient pas au cas (5) : le mutant rendrait un autre refus A11 ; d'où une exception du JDK et l'assertion sur `unbalanced`.

## Qualification des capacités

Qualifiée sur la lecture de source quand les tâches sont faites ; restent non supportés le type membre hérité nommé sans import, l'identificateur à caractère ignoré et le type nommé dans une annotation.

## Risques et compromis

- [Une interface du JDK ajoutée plus tard, `Closeable` par exemple] → une ligne dans `FACADE_SUPERTYPES`, relue en PR.
- [Un nom simple d'interface du même package homonyme d'une entrée de la liste] → impossible sans masquer `java.lang.AutoCloseable` dans le package, qui serait lui-même visible en revue ; écrit comme limite.

## Vérification

`python scripts/architecture/test_check_module_boundaries_facade.py`, `check-module-boundaries.py`, `test_check_module_boundaries.py`, `test_check_module_boundaries_documents.py`, `check-ci-wiring.py`, `check-single-execution.py`, `run_gates.py --fast`. Rejeu en copie des mutants 1 à 5 de D4 et d'une façade à superclasse, en CRLF, LF et CR seul. Pas de build Maven : aucun fichier Java ne change.

## Documentation durable à mettre à jour

Dossier `docs/architecture/diagrams/capacites/frontieres-de-modules.md` (traçabilité), puce A11 de `docs/developer/quality-gates.md`, docstrings de `module_boundary_facade.py` (limites), proposition ARCH-0087 dans `SUIVI.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| frontieres-de-modules › La façade n'hérite d'aucune classe et n'implémente que des interfaces listées | Superclasse de la façade | D2 | 1.1, 1.2 | `test_check_module_boundaries_facade.py` : `test_a_superclass_of_the_facade_is_refused`, `test_a_bounded_type_parameter_is_no_extends_clause` (CRLF, LF, CR seul) |
| idem | Interface hors de la liste | D1 | 1.1, 1.2 | idem : `test_an_interface_outside_the_facade_supertypes_is_refused` |
| idem | Entrée inutilisée de la liste | D1 | 1.1, 1.2 | idem : `test_an_unused_entry_of_the_facade_supertypes_is_refused` |
| idem | Façade au HEAD | D1, D2 | 1.3 | `check-module-boundaries.py` (code 0) ; copie du dépôt avec `extends BaseFacade` : code 1 en CRLF, LF et CR seul (code 0 avec le garde d'avant la correction) |
| frontieres-de-modules › Les clauses `throws` de la façade sont lues en entier | Racine de composition et types multiples | D4 | 2.1 | `test_check_module_boundaries_facade.py` : `test_the_composition_root_in_a_throws_clause_is_refused` (tue le mutant 1), `test_each_engine_type_of_a_throws_clause_is_reported` (tue le mutant 2) |
| idem | Signature sans corps | D4 | 2.1 | idem : `test_a_signature_ended_by_a_semicolon_as_last_member_is_read` (tue le mutant 3) |
| idem | Signature illisible | D4 | 2.1 | idem : `test_a_signature_end_with_unclosed_parentheses_fails_closed` (tue le mutant 4), `test_a_signature_without_body_or_semicolon_fails_closed` (tue le mutant 5) |

## Questions ouvertes

- D1 : liste fermée des types de `implements`.
