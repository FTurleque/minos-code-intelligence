## Contexte

Textes de spécification seulement. Les tests et les gates que ces exigences décrivent existent et ne changent pas de comportement.

## État vérifié au HEAD

[Existant vérifié] au commit `d323f9bcb`, le 2026-12-23.

| Fait | Preuve |
|---|---|
| L'exigence des règles d'architecture admet quatre numéros : 0022, 0042, 0044, 0058 | `openspec/specs/audit-qualite-code/spec.md:393` |
| Les règles citent aussi ARCH-0068 et ARCH-0082 | `ModuleArchitectureTest.java:187`, `:252` |
| `check-ci-wiring.py` échoue sur une cible introuvable | `scripts/quality/test_check_ci_wiring.py` |
| Les trois modèles de lecture sont tenus par A11 | `scripts/architecture/test_check_module_boundaries_ratchets.py` |
| L'index des ADR ne nomme aucun changement OpenSpec | `docs/architecture/adr/README.md` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Liste fermée de décisions, plus courte que les décisions citées | spec `audit-qualite-code` | `ModuleArchitectureTest` | D1 |
| Scénario d'index faux | spec `frontieres-de-modules` | index des ADR | D2 |

## Décisions

### D1 — Citer la décision, sans liste de numéros

[Proposition] L'exigence demande une décision acceptée du registre, citée sous son numéro ou sous celui d'un ADR qu'elle remplace. Écarté : allonger la liste, qui redevient fausse à chaque regroupement.

### D2 — Retirer l'exigence sur la ligne d'index

[Proposition] Le contenu d'une ligne d'index est tenu par GEN-0088 (`adr-listed-in-index`) pour tous les ADR. Une exigence propre à ARCH-0087, archivé, n'a plus d'objet. OpenSpec refuse de perdre un scénario par une modification : l'exigence est retirée et ses autres règles sont reprises sous un nouveau titre.

## Qualification des capacités

Aucune capacité nouvelle.

## Risques et compromis

- [Une règle cite un ADR archivé sans remplaçant] → la revue le refuse : la décision citée doit être acceptée.

## Vérification

`openspec validate --all --strict`, gates de la proposition, tests de `ModuleArchitectureTest`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception | Tâche | Test ou preuve |
|---|---|---|---|---|
| audit-qualite-code › Les règles d'architecture obligatoires reprennent uniquement des décisions établies | tous | D1 | 1.1 | `ModuleArchitectureTest` |
| controles-de-fusion › Un check exigé peut toujours rendre un verdict | tous | citation | 1.1 | `scripts/quality/test_check_ci_wiring.py` |
| frontieres-de-modules › Les résultats de requête sont des modèles de lecture publiés | tous | citation | 1.1 | `scripts/architecture/test_check_module_boundaries_ratchets.py` |
| frontieres-de-modules › La documentation courante ne présente pas la façade comme une racine de composition | Prose en vigueur | D2 | 1.1 | commande `git grep` du scénario |

## Questions ouvertes

Aucune.
