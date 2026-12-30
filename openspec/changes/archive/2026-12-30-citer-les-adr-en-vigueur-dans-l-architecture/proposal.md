# Proposal

## Why

AUD-DOC-10 et AUD-DOC-15 (relevé du 27/12/2026) : le dossier d'architecture cite 89 fois un ADR archivé, dans 20 fichiers.
Un lecteur suit donc une décision remplacée, parfois en trois. Il cite aussi 80 fois un ADR en vigueur par son seul numéro,
forme qui ne distingue pas les deux cas. La règle existe (`.claude/rules/adr.md:48-52`), sans contrôle, et le défaut est
déjà revenu après une première correction (AUD-QUA-29). Enfin ARCH-0072 affirme qu'aucun workflow ne lance un gate que la CI
exécute.

## What Changes

Type : documentaire et outillage. Parties touchées : qualité et gouvernance, documentation.

- Gate nouveau `scripts/docs/check-adr-citations.py`, avec auto-test, câblé dans le job `invariants`.
- Chaque citation d'un ADR archivé est remplacée par l'ADR en vigueur qui porte l'affirmation, ou nommée comme exception.
- Les ADR en vigueur y sont cités par leur identifiant complet (`ARCH-0068`).
- La ligne 170 d'ARCH-0072 dit qui lance le gate, sans changer la décision.

## Capabilities

### New Capabilities

Non applicable : les gates de documents vivent dans `controles-de-fusion`.

### Modified Capabilities

- `controles-de-fusion` : deux exigences ajoutées, « Un document d'architecture ne cite un ADR archivé que par exception
  nommée » et « Un ADR en vigueur se cite par son identifiant complet dans les documents d'architecture ».

## Hors périmètre

- `docs/developer/`, `docs/user/`, `STATUS.md` et `README.md` (48 citations d'archivés) : `product-facts.py` exige le texte
  « ADR 0041 » dans quatre de ces pages. Les corriger demande de changer ce gate ; suite possible, à décider à part.
- Le code Java et les scripts, qui citent aussi des numéros.
- `docs/architecture/adr/`, les sections arc42 09 et 11 et `docs/architecture/SYNTHESE.md`, qui parlent d'archives par
  fonction ou sont historiques.
- Changer une décision, ou remplacer un ADR.

Ordre : après `relire-arc42-contre-le-code` et `prouver-les-scenarios-qualite`, dont il réécrit des lignes. Appliqué avant,
il resterait valable, au prix de conflits. `reconcilier-l-etat-du-projet-et-le-registre-des-risques` touche le registre des
risques : si la ligne R-06 y change, l'exception correspondante se retire.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| 89 citations d'archivés dans 20 fichiers, 80 formes courtes dans 19 | [Existant vérifié] | relevé par script au commit 010973bbd, énumérations « ADR 0022, 0042, 0044 » comprises |
| 30 ADR en vigueur, 59 archivés, aucun numéro commun | [Existant vérifié] | `docs/architecture/adr/`, `docs/project/history/adr/` |
| Un ADR se cite par son identifiant | [Décision] | `AGENTS.md`, GEN-0088 |
| La CI lance `check-java-ast-provider-consistency.py` | [Existant vérifié] | `.github/workflows/pr-ci.yml:367` ; `scripts/remediation/check-post-mne.py:64-65` |
| Périmètre limité à l'architecture et à `.claude/` | [Proposition] retenue, réversible | design D1 |

## Impact

- **Modules du reactor** : aucun.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune.
- **ADR** : aucun nouveau ; constatation à la ligne 170 de
  `docs/architecture/adr/ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md`, sans changement de sens.
- **Effet sur les changements suivants** : une page de `docs/architecture/` ou de `.claude/` qui cite un ADR en vigueur par son
  seul numéro rougit. Citer l'identifiant complet.
- **Gates à rejouer** : le nouveau et son auto-test, `check-ci-wiring.py`, `check-single-execution.py`,
  `check-audit-remediation-v2.py`, `check-java-ast-provider-consistency.py`, `check-archived-change-links.py`,
  `check-module-boundaries.py`, `check-capability-dossiers.py`, `archgate check` (local) ; aucun scope JaCoCo.
- **Plateformes** : gate identique sous Windows et Linux.
- **Documentation durable et diagrammes** : 22 pages de `docs/architecture/`, ARCH-0072, `docs/developer/quality-gates.md`,
  `.claude/rules/adr.md`, dossier `controles-de-fusion`. Moins de 40 fichiers.
- **Effet coûteux à inverser** : aucun.

## Questions ouvertes

Aucune.
