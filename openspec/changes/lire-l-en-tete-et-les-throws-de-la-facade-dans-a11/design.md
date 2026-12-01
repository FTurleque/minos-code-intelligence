# Design

## Contexte

Motivation : voir `proposal.md`. La lecture A11 de la façade vit dans `scripts/architecture/module_boundary_facade.py`, importé par `check-module-boundaries.py` ; son auto-test est `test_check_module_boundaries_facade.py`.

## État vérifié au HEAD

Commit `b635b9bd`.

| Fait | Preuve |
|---|---|
| `HEADER_END` coupe l'en-tête d'un membre à la première `(`, `;`, `=`, `{` ou `}` | `scripts/architecture/module_boundary_facade.py:44` |
| `public_declarations` ne rend que les déclarations de profondeur 1 | `module_boundary_facade.py:98-113` |
| La façade se déclare `public final class MinosApplication implements AutoCloseable` | `minos-application/src/main/java/com/minos/application/MinosApplication.java:70` |
| `minos-engine` ne déclare aucun type d'annotation | recherche de `@interface` sous `minos-engine/src/main/java`, sans résultat |
| Tous les arbres de test écrivent `class MinosApplication` | `test_check_module_boundaries_facade.py:24,208,217,311,548` |

Rejeu sur arbres temporaires (`check_minos_application_accessors`) : **acceptés** à tort un paramètre de type borné, `extends`, `implements`, `permits` d'un type du moteur, la racine de composition dans `implements`, `throws` sur méthode d'instance, méthode statique, constructeur et méthode à crochets après les paramètres. **Refusés** déjà : `<X extends …> void m() throws X` (la borne est lue) et un retour statique typé moteur.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| L'audit cite quatre mutations ; `permits`, la racine de composition, les `throws` d'un constructeur et d'une méthode statique passent aussi | `findings.json`, AUD-ARC-19 | rejeu ci-dessus | Couverts par la même lecture (D1, D2) |
| L'action de l'audit offre d'écrire la limite au lieu de corriger | `findings.json`, AUD-ARC-19 | ARCH-0087 § 2.2 | Corriger : la lecture est courte et la façade du HEAD la passe |

## Exigences couvertes

`frontieres-de-modules` › « La déclaration de la façade et ses clauses `throws` ne contournent pas A11 » : D1 à D4.

## Objectifs et non-objectifs

Objectif : toute position de la signature écrite de la façade qui peut nommer un type est lue. Non-objectif : résoudre l'héritage (lecture de source, sans compilation).

## Responsabilités et frontières des composants

Non applicable : aucune dépendance entre modules du reactor ne change.

## Modèle de domaine et invariants

Non applicable : aucun type produit.

## Traitements et interactions

Non applicable : voir les décisions.

## États et transitions

Non applicable : lecture sans état.

## Contrats d'interface

Le garde garde ses options et ses codes de sortie. Le message d'échec A11 existant reçoit deux formes : la déclaration de la classe, et `MinosApplication.<membre> throws <type>`.

## Persistance et intégrité

Non applicable : aucune écriture.

## Transactions, concurrence et idempotence

Non applicable : lecture seule.

## Sécurité et isolation

Non applicable : garde de CI.

## Erreurs et reprise

Fail-closed : déclaration introuvable ou accolade absente, le garde échoue.

## Observabilité

Non applicable : sortie du garde.

## Performance et mesure

Non applicable : une expression de plus sur un seul fichier.

## Compatibilité, migration et retour arrière

La façade du HEAD passe ; retour arrière par annulation du commit.

## Diagrammes

Non applicable : changement d'outillage.

## Décisions

**D1 — La déclaration se lit en un bloc.** [Décision] Du nom `class MinosApplication` à la première `{` qui suit, annotations déjà retirées, points recollés. Aucune liste de clauses : une clause future est lue. Alternative écartée : une expression par clause.

**D2 — La fin de signature se lit de la parenthèse fermante au corps.** [Décision] Même équilibrage que `parameter_declarations`, puis texte jusqu'à la première `{` ou `;`. Couvre `throws` et les crochets écrits après les paramètres.

**D3 — Tenu à zéro, sans table d'exceptions.** [Décision] Comme les paramètres, les champs et les types imbriqués. Les types du JDK (`IOException`) passent.

**D4 — Pas de nouvelle fonction `check_*`.** [Décision] La lecture s'ajoute à `check_minos_application_accessors` : le câblage prouvé par « Le point d'entrée du garde exécute chacune de ses règles » ne change pas.

**D5 — Les annotations restent hors lecture.** [Décision] Elles sont retirées avant toute lecture A11 et `minos-engine` n'en déclare aucune. La limite est écrite avec les trois autres dans la docstring.

## Qualification des capacités

Qualifiée sur la lecture de source quand les tâches sont faites ; les limites de « Hors périmètre » restent non supportées.

## Risques et compromis

- [Le texte de déclaration contient le nom `MinosApplication`] → seuls les types résolus dans `minos-engine` et la racine de composition comptent.
- [Une `{` avant le corps, dans un argument d'annotation] → les annotations sont retirées avant la lecture.

## Vérification

`python scripts/architecture/test_check_module_boundaries_facade.py`, `check-module-boundaries.py`, `test_check_module_boundaries.py`, `test_check_module_boundaries_documents.py`, `run_gates.py --fast`. Rejeu en CRLF, LF et CR seul. Pas de build Maven : aucun fichier Java ne change.

## Documentation durable à mettre à jour

Dossier `docs/architecture/diagrams/capacites/frontieres-de-modules.md` (traçabilité), puce A11 de `docs/developer/quality-gates.md`, docstrings de `module_boundary_facade.py`, proposition ARCH-0087 dans `SUIVI.md`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| frontieres-de-modules › La déclaration de la façade… | Type du moteur dans la déclaration de la classe | D1 | 1.1, 1.2 | `test_check_module_boundaries_facade.py` › `MinosApplicationDeclarationRuleTest.test_an_engine_type_in_the_declaration_of_the_class_is_refused`, `…_written_in_another_form_is_refused`, `test_a_declaration_cut_by_any_line_ending_is_read` |
| idem | Type du moteur dans une clause throws | D2 | 2.1, 2.2 | `test_check_module_boundaries_facade.py` › `MinosApplicationDeclarationRuleTest.test_a_throws_clause_naming_an_engine_type_is_refused`, `test_a_throws_clause_is_read_whatever_the_line_ending` ; rejeu en copie de la vraie façade, 9 formes, CRLF, LF et CR (2.3) |
| idem | Racine de composition dans la déclaration | D1, D3 | 1.1, 1.2 | `test_check_module_boundaries_facade.py` › `MinosApplicationDeclarationRuleTest.test_the_composition_root_in_the_declaration_is_refused` |
| idem | Déclaration et clauses sans type du moteur | D3 | 2.1 | `test_check_module_boundaries_facade.py` › `MinosApplicationDeclarationRuleTest.test_a_declaration_without_an_engine_type_is_accepted`, `test_the_jdk_the_builder_and_package_private_members_are_accepted` |
| idem | Déclaration de classe introuvable | D1 | 1.1, 1.2 | `test_check_module_boundaries_facade.py` › `MinosApplicationDeclarationRuleTest.test_a_class_declaration_that_cannot_be_found_fails_closed` |
| idem | Façade au HEAD | D3 | 2.3 | `check-module-boundaries.py` (code 0) ; `test_check_module_boundaries_facade.py` › `MinosApplicationDeclarationRuleTest.test_the_real_application_names_no_engine_type_in_its_declaration_or_throws_clauses` |

## Questions ouvertes

Aucune.
