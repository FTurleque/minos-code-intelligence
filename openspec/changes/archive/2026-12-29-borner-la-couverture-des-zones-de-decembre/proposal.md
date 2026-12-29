## Why

AUD-TST-30 (audit du 27 décembre 2026). Les fonctions livrées depuis le 25 décembre n'ont, pour la plupart, que le scope
`global` du gate JaCoCo. Sa marge (environ 7 points de lignes sous Linux et 6,5 sous Windows) peut absorber la perte de tous
leurs tests. Les classes qui disent à qui appartient un dépôt ont un scope, mais aucun plancher propre : les retirer de la
table laisse l'auto-test vert.

## What Changes

Type : outillage (gate de couverture).

- Trois scopes nouveaux : analyse des changements depuis l'indexation, règles d'architecture et centralité, rendu de l'activité Git.
- `NetworkRemote` rejoint le scope `m25-remote-distributed-indexing`.
- Cinq classes reçoivent un plancher propre : `IdentityMask`, `NetworkRemote`, `NewFileOwner`, `ProcessAccount`, `ArchitectureRulesReader`.
- L'auto-test refuse une table qui perd l'un de ces scopes, de ces classes ou de ces planchers.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : « Les zones créées après la mesure de référence sont sous un scope nominatif » s'étend aux trois zones de décembre ; exigence ajoutée « Les classes qui masquent une identité ou lisent le compte du processus gardent un plancher de couverture minimal ».

## Hors périmètre

- Une règle générale qui exigerait un scope pour toute classe nouvelle.
- Le relèvement des planchers existants, `global` compris.
- L'écriture de tests : `prouver-les-bornes-et-le-masque-des-sorties` et `prouver-la-lecture-du-compte-sous-windows`.
- `LocalSourceReader`, classe d'août 2026 seulement modifiée depuis.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Aucune des zones visées n'a de scope nominatif | [Existant vérifié] | `scripts/quality/check-jacoco.py:13-411`, commit `010973bbd` |
| `global` mesuré à 0,913 / 0,793 sous Linux et 0,875 / 0,763 sous Windows | [Existant vérifié] | journaux du run 52177955916 de `pr-ci.yml`, 27 décembre 2026 ; planchers 0,84 / 0,69 et 0,81 / 0,67 |
| `NetworkRemote` est aussi sans scope | [Existant vérifié] | classe ajoutée par la PR #956, après le relevé de l'audit |
| Couverture de chaque classe visée | [Existant vérifié] | mesurée sur le run 52184076518 ; `design.md`, « Performance et mesure » |
| Règle « mesure moins 2 points » par scope, « moins environ 5 » par classe | [Existant vérifié] | `docs/developer/quality-gates.md:335` |

## Impact

- **Modules du reactor** : aucun code Java.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun.
- **Gates à rejouer** : `scripts/quality/check-jacoco.py` et son `--self-test`, `scripts/quality/check-ci-wiring.py`, `scripts/quality/check-single-execution.py`, `scripts/docs/check-current-docs.py`.
- **Plateformes** : mesure et jugement sur Linux et sur Windows.
- **Documentation durable et diagrammes** : `docs/developer/quality-gates.md`, dossier `controles-de-fusion.md`.
- **Ordre** : après l'intégration de `prouver-les-bornes-et-le-masque-des-sorties` et de `prouver-la-lecture-du-compte-sous-windows`, dont les tests protègent ces classes.

## Questions ouvertes

Aucune bloquante.
