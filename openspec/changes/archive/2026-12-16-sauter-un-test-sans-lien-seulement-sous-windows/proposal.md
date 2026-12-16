## Why

La vérification du 2026-12-15 de l'audit `docs/project/audits/2026-11-15/` (**AUD-TST-20**, commit `911d4f19c`)
constate que la règle « un test sans lien symbolique est sauté sous Windows et échoue ailleurs » n'est pas tenue.
Des tests sondent la création d'un lien puis appellent `assumeTrue`, ou sautent dans un `catch` : sur un Linux où
la création échoue, ils sont comptés sautés et la CI reste verte. Le gate des gardes de test ne voit pas ces
formes. La revérification au HEAD compte 52 sites de réussite ou de saut muet dans 37 fichiers (l'audit en citait au moins 27), et six autres fichiers qui créent un lien sans aucune garde.

## What Changes

- Une entrée de `TestSymbolicLinks` vérifie la capacité de créer un lien, pour les tests dont le lien est créé
  par le code testé ou sondé avant usage : abandon sous Windows, échec ailleurs.
- Les 52 sites et les créations sans garde passent par `createOrSkip` ou par cette entrée ; deux tests qui fabriquent des liens propres à
  `/proc` sont restreints hors Windows.
- `check-test-platform-guards.py` refuse tout saut ou `return` décidé par la réussite d'une création de lien,
  quelle que soit la casse du nom de l'aide, sans liste d'exceptions ; ses formes non lues sont écrites.
- `minos-app` et `minos-provider-scip` reçoivent la dépendance de test vers le `test-jar` de `minos-engine`.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : « Un test sans lien symbolique est sauté ou en échec, jamais réussi » — le refus du
  gate porte sur toutes les formes de saut, et ses limites sont écrites.

## Hors périmètre

- Les autres sauts de capacité (jonctions Windows, `assumeFalse` de plateforme, contrôles d'accès, ACL).
- Le code de production : aucun comportement du produit ne change.
- Le plugin IntelliJ : aucun site relevé.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Six formes de saut silencieux passent le gate | [Existant vérifié] | mutations rejouées sur une copie, design |
| 37 fichiers, 52 sites ; six fichiers sans garde | [Existant vérifié] | inventaire au HEAD `48c3a4484`, design |
| La règle vise aussi les tests qui sondent puis sautent | [Exigence] | `openspec/specs/controles-de-fusion/spec.md:883` ; critère de sortie du sprint 18 |

## Impact

- **Modules du reactor** (tests seuls) : `minos-engine`, `minos-application`, `minos-storage`,
  `minos-runtime-local`, `minos-provider-scip`, `minos-integration-git`, `minos-app`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `check-test-platform-guards.py` (et `--self-test`), `check-module-boundaries.py`
  (`--write-doc`), `check-ci-wiring.py`, `run_gates.py --fast`. Scopes JaCoCo :
  aucune classe de production modifiée ; le `verify` de la CI confirme que les planchers tiennent.
- **Plateformes** : Linux — un refus de création de lien devient un échec ; Windows — sans privilège, le test
  est sauté, avec privilège il s'exécute.
- **Documentation durable et diagrammes** : dossier `controles-de-fusion`, `docs/developer/testing.md`,
  `docs/developer/quality-gates.md`, `docs/architecture/diagrams/module-dependencies.md` (généré).

## Questions ouvertes

Aucune question bloquante.
