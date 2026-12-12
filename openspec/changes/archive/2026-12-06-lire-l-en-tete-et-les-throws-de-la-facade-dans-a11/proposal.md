# Proposal

## Why

AUD-ARC-19 (audit du 15 novembre 2026, sprint 13, vérification [`ETAT-2026-11-29.md`](../../../../docs/project/audits/2026-11-15/ETAT-2026-11-29.md)) : la règle A11 promet une façade `MinosApplication` sans type du moteur, mais elle ne lit ni la déclaration de la classe ni les clauses `throws`. Un type de `minos-engine` placé à l'un de ces deux endroits rouvre l'accès au moteur sans que le garde rougisse.

## What Changes

- A11 lit la déclaration de `MinosApplication`, de son nom jusqu'à l'accolade du corps : paramètres de type et leurs bornes, `extends`, `implements`, `permits`.
- A11 lit, pour chaque méthode et constructeur publics du corps de la classe, le texte entre la parenthèse qui ferme les paramètres et le corps : clause `throws`, crochets de tableau écrits après les paramètres compris.
- Un type de `minos-engine` ou `MinosApplicationComposer` lu à l'un de ces endroits fait échouer le garde, qui nomme l'endroit et le type.
- Une déclaration de classe que le garde ne trouve pas le fait échouer.

Aucune sortie publique, signature Java ou dépendance ne change.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `frontieres-de-modules` : une exigence ajoutée sur la déclaration de la façade et ses clauses `throws`.

## Hors périmètre

- Les limites de lecture déjà déclarées dans [`SUIVI.md`](../../../../docs/project/audits/2026-11-15/SUIVI.md) : méthode héritée d'une interface, type membre hérité nommé sans import, identificateur contenant un caractère que le compilateur ignore.
- Le texte d'ARCH-0087 : la proposition tenue dans `SUIVI.md` est complétée, la décision reste au propriétaire.
- Le `Builder` imbriqué, hors de la règle par conception.
- AUD-QUA-13, AUD-QUA-14 (`aligner-la-documentation-courante-apres-le-sprint-12`) et AUD-SEC-16 (`fermer-les-contournements-des-garde-fous-d-agent`).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| L'en-tête d'un membre s'arrête à la parenthèse ouvrante | [Existant vérifié] | `scripts/architecture/module_boundary_facade.py:44` |
| La déclaration de la classe, de profondeur 0, n'est jamais lue | [Existant vérifié] | `scripts/architecture/module_boundary_facade.py:98-113` |
| Neuf écritures qui nomment un type du moteur à ces endroits passent le garde | [Existant vérifié] | rejeu sur arbres temporaires au commit `b635b9bd` (design, « État vérifié au HEAD ») |
| La façade du HEAD ne nomme aucun type du moteur à ces endroits | [Existant vérifié] | `MinosApplication.java:70` : `implements AutoCloseable` seul |

## Impact

- **Modules du reactor** : aucun ; scripts de `scripts/architecture/`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun créé ; deux lignes ajoutées à la proposition de mise à jour d'ARCH-0087 tenue dans `SUIVI.md`.
- **Gates à rejouer** : `check-module-boundaries.py`, `test_check_module_boundaries_facade.py`, `test_check_module_boundaries.py`, `test_check_module_boundaries_documents.py`, `check-ci-wiring.py`, `check-single-execution.py`.
- **Plateformes** : lecture de texte en UTF-8, identique sous Windows et Linux ; fins de ligne CRLF, LF et CR seul à rejouer.
- **Documentation durable et diagrammes** : dossier `frontieres-de-modules.md`, puce A11 de `docs/developer/quality-gates.md`.

## Questions ouvertes

Aucune.
