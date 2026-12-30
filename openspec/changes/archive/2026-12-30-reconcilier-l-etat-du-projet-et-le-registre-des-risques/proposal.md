# Proposal

## Why

Les documents qui disent où en est le projet ne suivent plus : l'état du projet se date du 13 octobre 2026 au-dessus d'une section du 25 décembre (**AUD-DOC-03**), le registre des risques garde deux risques « en qualification » depuis août et cite un workflow disparu (**AUD-DOC-04**), le suivi de l'audit ne nomme ni le sprint 22 ni les sprints 24 à 32 (**AUD-DOC-05**), et le plan de l'explorateur dit qu'aucun lot n'est implémenté (**AUD-DOC-14**, partie plan). La feuille de route annonce encore la fusion de la PR #956 et 4 constats ouverts, au lieu de 31.

## What Changes

Changement de documentation et d'outillage, partie « Qualité et gouvernance ».

- L'état du projet, la feuille de route, le registre des risques, le suivi de l'audit, son index et le plan de l'explorateur sont réconciliés avec le dépôt, sprints 33 à 39 de la campagne compris.
- R-23 et R-24 passent dans les risques résolus, avec leur preuve ; la limite de R-24 est écrite.
- `check-current-docs.py` refuse un statut de risque transitoire, un workflow cité qui n'existe pas, un état du projet daté avant sa section la plus récente, et un sprint qui a un tableau sans section dans un suivi d'audit.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `controles-de-fusion` : trois exigences ajoutées sur le registre des risques, la date de l'état du projet et le suivi d'audit. « La page des sprints dit ce que vaut un tableau généré » ne change pas.

## Hors périmètre

- Les dates de release et les pages d'accueil : `presenter-la-derniere-release-dans-les-pages-d-accueil`.
- L'étape 7 de la feuille de route et les documents du chantier de stockage : `clore-le-chantier-stockage-et-frontieres`.
- La ligne « Pont avec l'IDE ouvert » : `documenter-minos-a-cote-du-mcp-d-intellij`.
- Le verdict des constats : seule une vérification de l'audit les ferme.
- Un test du budget de fichiers privés AppContainer réellement dépassé.
- Les tableaux générés de `docs/project/sprints/`, jamais édités à la main.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Documents en retard sur `main` | [Existant vérifié] | tableau du design |
| Clore R-23 et R-24, avec la limite de R-24 écrite | [Décision] | réponse du propriétaire du 28 décembre 2026 |
| Suspendre la lecture d'une déclaration entière, à reprendre après le nouveau classement | [Décision] | réponse du propriétaire du 28 décembre 2026 |
| Un dépôt Git SHA-256 est refusé clairement, sans prise en charge | [Décision] | réponse du propriétaire du 28 décembre 2026, réalisée par `refuser-un-depot-git-au-format-sha-256` |
| 31 constats à traiter sur 150 au 27 décembre 2026 : 2 moyens, 29 faibles | [Existant vérifié] | vérification du 27 décembre, branche `docs/versionner-la-verification-du-27-12` |
| Contrôler ces quatre retards par script | [Décision] | D1 à D4 du design, réversibles |

## Impact

- **Modules du reactor** : aucun
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune
- **ADR** : aucun
- **Gates à rejouer** : `check-current-docs.py` et son `--self-test`, `check-current-docs-vertical-extension.py`, `product-facts.py --check`, `check-post228-hardening.py`, `check-post-mne.py`, `check-toolchain-baseline.py`
- **Plateformes** : Windows et Linux, gate Python sans comportement propre à l'une
- **Documentation durable et diagrammes** : dossier `controles-de-fusion`, `docs/developer/quality-gates.md`
- **Ordre** : après `presenter-la-derniere-release-dans-les-pages-d-accueil`, qui modifie le même gate et la même feuille de route. En dernier de la campagne : il reporte au suivi le résultat des autres changements, relit l'étape 10 écrite par `refuser-un-depot-git-au-format-sha-256` et reprend le décompte de `docs/versionner-la-verification-du-27-12`

## Questions ouvertes

Aucune.
