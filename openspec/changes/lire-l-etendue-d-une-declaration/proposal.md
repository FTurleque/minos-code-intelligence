## Why

MINOS ne sait pas où finit une déclaration. L'emplacement d'un symbole est la plage de son occurrence de définition
(`minos-provider-scip/src/main/java/com/minos/adapter/scip/ingestion/ScipIngestionAdapter.java:378-381`), que
`ScipRangeMapper` lit dans le champ `range` (`ScipRangeMapper.java:16-51`) : c'est le **nom** de la déclaration, une
ligne. Le champ `enclosing_range` de SCIP, qui donne l'étendue de la déclaration entière, n'est lu nulle part dans le
code de production.

Conséquences mesurables à la surface : un document `CHUNK` est l'extrait du nom à deux lignes près
(`minos-application/src/main/java/com/minos/application/semantic/SemanticDocumentFactory.java:134-139`), donc la recherche
sémantique et hybride n'indexe presque jamais le corps d'une méthode ; le golden du MCP montre cinq lignes pour une classe
(`minos-app/src/test/resources/characterization/mcp-all-tools.golden:13`). Mesure du 25 décembre 2026 sur les quatre index
SCIP des fixtures TypeScript (scip-typescript 0.4.0) : 57 des 96 occurrences de définition portent `enclosing_range`.

## Suspension

**Changement suspendu.** [Décision] Propriétaire, 28 décembre 2026 : suspendre, reprendre après le nouveau classement, puis
remesurer. Un premier essai, sur une branche locale non fusionnée, a baissé la recherche par nom de type : rappel à 10 de
0,838 à 0,790 avec index sémantique, au-delà des seuils du propriétaire. Chiffres et cause probable : `design.md`,
« Résultats du 27 décembre 2026 ».

Conditions de reprise, toutes nécessaires :

1. `mesurer-la-pertinence-sur-un-corpus-annote` est livré : la nouvelle mesure se fait sur son corpus.
2. `classer-les-resultats-hybrides-par-rang` est tranché : profil promu, ou refus consigné.
3. DATA-0090 est de nouveau accepté au registre des ADR. Son acceptation a été annulée sur `main` avec la suspension.

## What Changes

- L'ingestion SCIP lit `enclosing_range` d'une occurrence de définition, le valide, et le garde comme étendue du symbole.
- **RUPTURE de format persisté** : le snapshot de connaissance passe au format 4 pour porter cette étendue. Les formats 1 à 3 restent lisibles, sans étendue. Un MINOS antérieur refuse un snapshot de format 4, comme tout format inconnu.
- Le document `CHUNK` d'un symbole dont l'étendue est connue couvre cette étendue, sous son budget de tokens ; la version des documents sémantiques passe à 2, ce qui fait reconstruire les index.
- Sans étendue (provider qui ne l'émet pas, snapshot antérieur), tout reste comme aujourd'hui et une limitation le dit.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `persistance-snapshots` : trois exigences ajoutées (étendue persistée au format 4, formats antérieurs lus sans étendue, étendue invalide écartée).
- `recherche-semantique` : deux exigences ajoutées (`CHUNK` couvrant l'étendue, absence d'étendue déclarée).

## Hors périmètre

- Rendre le corps d'un symbole par un outil (`minos_source` par identifiant de symbole) et rapprocher des lignes modifiées de symboles : changements suivants, qui lisent l'étendue.
- Déduire une étendue par heuristique quand le provider ne l'émet pas : aucune étendue inventée.
- Les extraits de `minos_search_code` et `minos_symbol_context`, qui gardent `contextLines`.
- Le schéma PostgreSQL : la charge utile du snapshot y est encodée par le même codec.

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| L'emplacement d'un symbole vient du champ `range` de l'occurrence de définition | [Existant vérifié] | `ScipIngestionAdapter.java:373-381`, `ScipRangeMapper.java:16-51` |
| `enclosing_range` n'est lu nulle part en production | [Existant vérifié] | recherche de `EnclosingRange` et `enclosing_range` dans `minos-*/src/main` : aucune occurrence |
| 57 des 96 définitions des fixtures TypeScript portent `enclosing_range` | [Existant vérifié] | décodage des quatre `index.scip` sous `fixtures/` (champ 7 de `Occurrence`), 25 décembre 2026 |
| Formats de snapshot connus : 1, 2, 3 ; tout autre est refusé | [Existant vérifié] | `minos-storage/src/main/java/com/minos/storage/codec/SnapshotBinaryCodecSupport.java:48-51`, `KnowledgeSnapshotCodecs.java:51-57` |
| Les deux backends passent par le même codec | [Existant vérifié] | spec `persistance-snapshots`, « Les deux backends lisent et écrivent les snapshots par le même codec » |
| Un `CHUNK` est l'extrait de l'emplacement à deux lignes de contexte | [Existant vérifié] | `SemanticDocumentFactory.java:134-139` |
| La version des documents sémantiques vaut 1 et un index d'une autre version est reconstruit | [Existant vérifié] | `SemanticDocumentFactory.java:26-32` |
| Les autres providers (scip-java, scip-python, scip-go…) émettent-ils `enclosing_range` ? | [Question] | non mesuré ; tâche 1.2 |
| Suspendre, puis reprendre après le nouveau classement et remesurer | [Décision] | propriétaire, 28 décembre 2026 |
| L'essai baisse le rappel sur les noms de types et l'améliore sur les textes de corps | [Existant vérifié] | mesure du 27 décembre 2026, branche locale ; chiffres dans le design |
| La baisse vient surtout de la fusion des scores | [Proposition] | essai hors dépôt, une passe : hypothèse à éprouver à la reprise |
| Forme du champ ajouté au modèle `Symbol` | [Proposition] | design, D1 — décision du propriétaire, par ADR |

## Impact

- **Modules du reactor** : `minos-domain` (`Symbol`), `minos-provider-scip` (ingestion), `minos-storage` (codec 4, partagé par le stockage local et PostgreSQL), `minos-application` (documents sémantiques), `minos-app` (goldens).
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune option nouvelle. Les résultats de la recherche sémantique et hybride changent (contenu des `CHUNK`). **RUPTURE** de compatibilité descendante du format persisté : un snapshot écrit par cette version n'est pas lisible par une version antérieure.
- **ADR** : DATA-0090, déjà rédigé, à accepter avant tout code (format 4, forme du champ, politique de relecture) ; DATA-0085 et BE-0089 à relire. ARCH-0064 (cœur agnostique de l'indexeur) : le champ est neutre, pas « SCIP ».
- **Gates à rejouer** : `scripts/quality/check-semantic-retrieval-consistency.py`, `scripts/remediation/check-mnd.py`, `check-mne.py`, gates de formats de snapshot (fixtures `snapshot-formats`), `scripts/architecture/check-module-boundaries.py`, scopes JaCoCo de `minos-storage` et `minos-provider-scip`.
- **Plateformes** : Windows et Linux — identique. Runtime Docker : la mise à jour suit la qualification d'upgrade A→B, à rejouer avec un snapshot de format 3.
- **Documentation durable et diagrammes** : `docs/developer/indexing-and-storage.md`, `docs/developer/domain-model.md`, `docs/developer/semantic-hybrid-intelligence.md`, `docs/user/release-notes/unreleased.md` (rupture de format), dossiers `persistance-snapshots.md` et `recherche-semantique.md`, index des ADR.

## Questions ouvertes

- **À trancher par le propriétaire avant toute tâche de code** : accepter un format de snapshot 4 (rupture de
  compatibilité descendante), par un ADR. DATA-0090 en est le projet, à réaccepter à la reprise.
- À la reprise, si la nouvelle mesure dépasse encore un seuil : abandonner D5 et D6, ou le changement entier.
- Non bloquante : couverture de `enclosing_range` par provider (tâche 1.2) ; un provider qui ne l'émet pas garde le
  comportement actuel.
