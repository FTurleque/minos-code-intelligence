# Proposal

## Why

Deux constats de la vérification du 02/12 ([`ETAT-2026-12-02.md`](../../../../docs/project/audits/2026-11-15/ETAT-2026-12-02.md)), audit du 15 novembre 2026, sprint 14, sur la règle A11 du garde de frontières :

- **AUD-ARC-20** : A11 lit la déclaration de `MinosApplication` mais pas les membres d'une superclasse. Une classe du même module, sans type du moteur dans son nom, peut porter des méthodes publiques qui rendent ou lèvent un type de `minos-engine` : la façade en hérite sans que le garde rougisse. Cette limite n'est pas déclarée.
- **AUD-TST-16** : la lecture des clauses `throws` a des chemins que les auto-tests n'éprouvent pas. Racine de composition dans un `throws`, deux types du moteur dans une clause, signature terminée par `;`, signature déséquilibrée ou sans corps : six mutants du garde survivent aux 424 auto-tests.

## What Changes

- A11 refuse toute clause `extends` dans la déclaration de `MinosApplication`.
- A11 n'admet dans `implements` que les types d'une liste fermée, `FACADE_SUPERTYPES` (au HEAD : `AutoCloseable`). C'est un cliquet : une entrée sans usage fait échouer le garde.
- La limite « méthode héritée d'une interface » se réduit aux interfaces de la liste, qui sont celles du JDK.
- Les auto-tests de la façade gagnent les cas qui tuent les mutants : `throws MinosApplicationComposer`, deux types du moteur dans un `throws`, méthode terminée par `;`, signature déséquilibrée, signature sans corps ni `;`.

Aucune sortie publique, signature Java ou dépendance ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `frontieres-de-modules` : deux exigences ajoutées, sur les supertypes de la façade et sur la lecture complète des clauses `throws`.

## Hors périmètre

- Les autres limites déclarées : type membre hérité nommé sans import, identificateur contenant un caractère que le compilateur ignore, type nommé dans une annotation.
- Le texte d'ARCH-0087 : la proposition tenue dans `SUIVI.md` est complétée, la décision reste au propriétaire.
- Le modificateur `final` : la façade du HEAD l'a, mais aucune règle ne l'exige (D3).
- AUD-SEC-17, AUD-SEC-18, AUD-QUA-16 et AUD-QUA-17 (autres changements du sprint 14).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| A11 ne lit que les types du moteur nommés dans la déclaration, pas les membres hérités | [Existant vérifié] | `scripts/architecture/module_boundary_facade.py:400-426`, `:441` |
| Les limites déclarées citent l'interface, pas la superclasse | [Existant vérifié] | `module_boundary_facade.py:471-473` |
| La façade est `final` et n'a pas d'`extends` ; aucune règle n'exige l'un ou l'autre | [Existant vérifié] | `MinosApplication.java:70` ; recherche de `extends` et `final` dans `module_boundary_facade.py` |
| Aucun auto-test ne met la racine de composition dans un `throws`, ni deux types du moteur, ni une signature terminée par `;` | [Existant vérifié] | `test_check_module_boundaries_facade.py:559-687` |
| Cinq arbres temporaires de la suite déclarent la façade sans `implements` et doivent recevoir `implements AutoCloseable` | [Existant vérifié] | `test_check_module_boundaries_facade.py:24`, `:208`, `:217`, `:311`, `:548`, `:627` |
| Six mutants survivent | [Existant vérifié] par l'audit, non rejoué ici | `findings.json`, AUD-TST-16 |

## Impact

- **Modules du reactor** : aucun ; scripts de `scripts/architecture/`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun créé ; une ligne ajoutée à la proposition de mise à jour d'ARCH-0087 tenue dans `SUIVI.md`.
- **Gates à rejouer** : `check-module-boundaries.py`, `test_check_module_boundaries_facade.py`, `test_check_module_boundaries.py`, `test_check_module_boundaries_documents.py`, `check-ci-wiring.py`, `check-single-execution.py`.
- **Plateformes** : lecture de texte en UTF-8, identique sous Windows et Linux ; fins de ligne CRLF, LF et CR seul à rejouer.
- **Documentation durable et diagrammes** : dossier `frontieres-de-modules.md`, puce A11 de `docs/developer/quality-gates.md`, docstrings du garde.

## Questions ouvertes

- D1 (liste fermée de `implements` en plus du refus d'`extends`) : voir le design.
