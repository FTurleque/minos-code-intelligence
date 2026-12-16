## Why

La vérification du 2026-12-15 de l'audit `docs/project/audits/2026-11-15/` (constats versionnés par le commit
`911d4f19c`) relève deux écritures fausses de la documentation courante, que rien ne contrôle :

- **AUD-QUA-25** : la montée du wrapper à Gradle 9.9.4 (commit `8d69b4ca2`) a remplacé « Docker 29.9.3 » par
  « Docker 29.9.4 » dans un relevé daté de l'état du produit, et laissé « 9.9.3 aujourd'hui » dans la méthode
  d'audit. `check-toolchain-baseline.py` ne lit la version de Gradle que dans la politique de toolchain et
  `AGENTS.md`.
- **AUD-QUA-26** : la tâche 2.3 du changement archivé `synchroniser-les-tests-de-bail-par-un-signal` est cochée,
  mais la ligne de traçabilité du dossier `persistance-snapshots` ne cite aucun des quatre tests réécrits.

## What Changes

- L'état du produit retrouve le relevé daté « Docker 29.9.3 » ; la méthode d'audit et la page de montée de
  dépendance ne recopient plus la version du wrapper Gradle et renvoient à son fichier.
- `check-toolchain-baseline.py` compare au wrapper toute version écrite après le mot Gradle dans sa liste fermée
  de documents courants, avec auto-test.
- La ligne « L'attente d'un verrou de mutation est prouvée par un signal observé » du dossier
  `persistance-snapshots` cite les tests de bail local, de magasin et de bail distant, avec leur plateforme.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `socle-d-execution` : nouvelle exigence sur les versions de Gradle écrites dans la documentation courante.

`persistance-snapshots` garde son exigence ; seul son dossier de capacité change.

## Hors périmètre

- Les autres lignes et l'en-tête « Relevé au commit » du dossier `persistance-snapshots` (réserve d'un autre
  constat).
- Le littéral `Gradle: **9.9.4**` de `scripts/remediation/check-audit-remediation-v2.py:73` : il reste juste tant
  que le wrapper ne bouge pas.
- Toute montée de version et les documents datés (audits, historique, archives OpenSpec).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Le relevé daté citait Docker 29.9.3 | [Existant vérifié] | `docs/architecture/diagrams/capacites/distribution-docker.md:141` ; `openspec/changes/archive/2026-11-14-inspecter-postgresql-avec-pgadmin/design.md:25` |
| Une version de Gradle fausse passe le gate hors de deux fichiers | [Existant vérifié] | mutation rejouée sur une copie, design « État vérifié au HEAD » |
| La case 2.3 du changement archivé était fausse à l'archivage | [Existant vérifié] | `docs/architecture/diagrams/capacites/persistance-snapshots.md:324` |

## Impact

- **Modules du reactor** : aucun.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun nouveau ; une ligne ajoutée à « Compliance and Enforcement » de GEN-0077.
- **Gates à rejouer** : `check-toolchain-baseline.py` et son auto-test, `check-capability-dossiers.py`,
  `check-current-docs.py`, `product-facts.py --check`. Aucun scope JaCoCo (aucun code Java).
- **Plateformes** : Windows et Linux — lecture de texte seule, aucun comportement propre.
- **Documentation durable et diagrammes** : dossiers `socle-d-execution` et `persistance-snapshots`,
  `docs/developer/quality-gates.md`, `STATUS.md`, `code-audit.md`.

## Questions ouvertes

Aucune question bloquante.
