# Design

## Contexte

Motivation : voir `proposal.md`. La lecture des supertypes vit dans `scripts/architecture/module_boundary_facade.py` ; son auto-test est `scripts/architecture/test_check_module_boundaries_facade.py` (job `invariants`, `.github/workflows/pr-ci.yml:178`).

## État vérifié au HEAD

Commit `ab708c62` (`origin/main`).

| Fait | Preuve |
|---|---|
| Une clause n'est reconnue qu'à profondeur de chevrons nulle | `module_boundary_facade.py:444` |
| Les paramètres de type sont cherchés au premier caractère non blanc de la déclaration | `module_boundary_facade.py:476-478` |
| Les mots-clés sont bornés des deux côtés par un caractère hors identificateur | `module_boundary_facade.py:428` |
| Un chevron fermant à profondeur nulle échoue | `module_boundary_facade.py:440-441` |
| Le nom implémenté est coupé au premier `<` avant d'en prendre la partie simple | `module_boundary_facade.py:481` |
| `permits` a sa propre clause, non comptée parmi les types implémentés | `module_boundary_facade.py:435-447`, `:482` |
| Les cas existants couvrent superclasse, borne de paramètre accolée au nom, interface hors liste, entrée inutilisée, clause illisible | `test_check_module_boundaries_facade.py:710-759` |
| Mutants (a) à (g) : 434 tests, 0 échec pour chacun | rejeu sur une copie, les six fichiers `test_check_module_boundaries*.py` |

Mutations rejouées, une à la fois :

| Mutant | Mutation |
|---|---|
| (a) | `SUPERTYPE_CLAUSE.match(text, index)` sans la condition `depth == 0` |
| (b) | `start = 0` au lieu de l'indice du premier caractère non blanc |
| (c) | assertion arrière `(?<![\w$])` retirée de `SUPERTYPE_CLAUSE` |
| (d) | assertion avant `(?![\w$])` retirée de `SUPERTYPE_CLAUSE` |
| (e) | condition `character == ">" and depth == 0` retirée |
| (f) | `.split("<", 1)[0]` retiré du nom implémenté |
| (g) | les types de `permits` ajoutés à ceux de `implements` |
| (h) | `character == ","` sans la condition `depth == 0` (`module_boundary_facade.py:454`) |

(h) est absent de la fiche : trouvé à la relecture, il survit à la suite de la façade du HEAD (75 tests).

## Écarts

| Écart | Source A | Source B | Suite |
|---|---|---|---|
| La fiche attend un cas vert `implements AutoCloseable, Comparable<? extends Number>` ; `javac` refuse un joker comme argument direct d'un supertype, et `Comparable` est hors de la liste | `ETAT-2026-12-06.md`, AUD-TST-17 | `javac --release 21` ; `module_boundary_facade.py:427` | Joker à une profondeur légale, vert avec une liste élargie dans le test (D1) |
| La fiche admet que (f) est équivalent tant que la liste ne contient aucun type générique | même fiche | `module_boundary_facade.py:583-585` : le nom lu est écrit dans le message | (f) est tué (D2) |
| Avec `A> B<`, le mutant (e) refuse encore, sous un autre message ; avec `AutoCloseable<String>> Other<`, il accepte | même fiche | rejeu sur la copie | Les deux formes sont éprouvées (D3) |

## Exigences couvertes

`frontieres-de-modules` › « Les clauses de supertypes de la façade sont lues sans refus à tort » (D1 à D4).

## Objectifs et non-objectifs

Objectif : chacun des huit mutants est tué par un cas nommé. Non-objectif : changer le garde, élargir `FACADE_SUPERTYPES` ou fermer la lecture par nom simple.

## Responsabilités et frontières des composants

Non applicable : aucune dépendance entre modules du reactor ne change (ARCH-0068).

## Modèle de domaine et invariants

Non applicable : les invariants de la règle A11 sont inchangés.

## Traitements et interactions

Non applicable : le traitement du garde est inchangé.

## États et transitions

Non applicable : lecture sans état.

## Contrats d'interface

Non applicable : options, codes de sortie et messages du garde inchangés.

## Persistance et intégrité

Non applicable : aucune écriture.

## Transactions, concurrence et idempotence

Non applicable : lecture seule.

## Sécurité et isolation

Non applicable : garde de CI.

## Erreurs et reprise

Le refus d'un chevron fermant sans ouvrant reste fail-closed ; il est éprouvé aussi quand un ouvrant placé plus loin équilibre le compte.

## Observabilité

Non applicable : sortie du garde inchangée.

## Performance et mesure

Non applicable.

## Compatibilité, migration et retour arrière

Aucune migration ; retour arrière par annulation du commit.

## Diagrammes

Non applicable : changement d'outillage, aucun flux nouveau.

## Décisions

**D1 — Le cas vert d'un type hors liste remplace la liste dans le test.** [Décision] La liste du dépôt ne contient que `AutoCloseable`. Un type valide hors de cette liste doit être refusé sous son seul nom simple, puis accepté quand la liste le contient : le test remplace `FACADE_SUPERTYPES` le temps du cas. La liste du dépôt n'est pas élargie.

**D2 — Aucun mutant n'est déclaré équivalent.** [Décision] (f) change le nom écrit dans le message de refus (`Comparable<String>` au lieu de `Comparable`) et refuserait un type générique admis par la liste ; un cas le tue.

**D3 — Deux formes pour le chevron compensé.** [Décision] `AutoCloseable> Other<` tient le message ; `AutoCloseable<String>> Other<` tient le refus lui-même, que le mutant (e) perd.

**D4 — Le garde n'est pas modifié.** [Décision] Toutes les formes valides éprouvées passent au HEAD. Le rouge est celui des mutants, comme pour AUD-TST-16.

## Qualification des capacités

Qualifiée sur la lecture de source, sous Windows par rejeu local et sous Linux par le job `invariants`. Reste non supporté : un type du même package homonyme d'une entrée de `FACADE_SUPERTYPES` (lecture par nom simple, limite déclarée).

## Risques et compromis

- [Un cas est refusé pour une autre raison que celle visée] → chaque cas compare les types lus, le message exact et, pour un type hors liste, l'acceptation avec la liste élargie.

## Vérification

Les six fichiers `test_check_module_boundaries*.py`, `check-module-boundaries.py`, `check-ci-wiring.py`, `check-single-execution.py`, `run_gates.py --fast`. Rejeu en copie des huit mutants, contre l'auto-test du HEAD puis contre le nouveau. Formes Java compilées une à une par `javac --release 21`. Pas de build Maven : aucun fichier Java ne change.

## Documentation durable à mettre à jour

Dossier `docs/architecture/diagrams/capacites/frontieres-de-modules.md` (ligne de traçabilité, à l'archivage) et suivi de l'audit `docs/project/audits/2026-11-15/SUIVI.md`. `docs/developer/quality-gates.md` et ARCH-0087 restent exacts.

## Traçabilité

Exigence unique : frontieres-de-modules › Les clauses de supertypes de la façade sont lues sans refus à tort. Tests : `scripts/architecture/test_check_module_boundaries_facade.py`, classe `MinosApplicationDeclarationRuleTest`.

| Scénario | Conception | Tâche | Test | Mutant |
|---|---|---|---|---|
| Joker borné dans un argument de type | D1 | 1.1, 1.2 | `test_a_wildcard_bound_of_a_type_argument_is_no_extends_clause` | (a) |
| Interface générique | D1, D2 | 1.1, 1.2 | `test_an_implemented_generic_interface_is_read_by_its_simple_name` | (f), (h) |
| Blanc avant les paramètres de type | D4 | 1.1, 1.2 | `test_a_type_parameter_section_after_a_blank_is_read` | (b) |
| Identificateur qui contient un mot-clé de clause | D1 | 1.1, 1.2 | `test_a_name_ending_with_a_clause_keyword_is_no_clause`, `test_a_name_starting_with_a_clause_keyword_is_no_clause` | (c), (d) |
| Sous-classe permise | D4 | 1.1, 1.2 | `test_a_permitted_subclass_is_no_implemented_type` | (g) |
| Chevron fermant compensé plus loin | D3 | 1.1, 1.2 | `test_a_closing_chevron_balanced_by_a_later_opening_one_fails_closed` | (e) |

## Questions ouvertes

Aucune.
