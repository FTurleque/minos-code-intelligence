## Why

Constat AUD-PERF-18 (audit, 27 décembre 2026, relu au commit `010973bbd`). L'analyse d'impact recopie le chemin entier d'un
candidat, et sa signature, pour chaque relation suivie, même quand le candidat est aussitôt écarté
(`minos-application/src/main/java/com/minos/impact/ImpactAnalysisService.java:222-241`). La limite de résultats ne coupe qu'après
le parcours (`:81-82`, `:129-130`). Sur un graphe dense et une profondeur de 32, l'audit a mesuré plusieurs gigaoctets alloués pour
un seul appel, avec une limite de 1 comme de 10 000.

`minos change-impact` et `minos_change_impact` partent désormais de 1 000 symboles au plus : le coût se paie plus souvent.

## What Changes

Type : correction de performance. Aucune sortie, option ni limitation ne change.

- Un candidat garde un lien vers le candidat d'où il vient et la relation suivie, au lieu d'une copie du chemin.
- Le chemin détaillé n'est construit que pour les symboles rendus.
- L'ordre des résultats, les chemins, les confiances et les limitations restent identiques.

## Capabilities

### New Capabilities

Aucune.

### Modified Capabilities

- `tests-lies-et-impact` : une exigence ajoutée (chemin construit seulement s'il est rendu).

## Hors périmètre

- Un plafond de symboles visités : ni valeur sourcée ni besoin mesuré une fois le coût réduit (design, D2).
- L'arrêt du parcours à la limite de résultats : il changerait les limitations et les tests rendus (design, D3).
- `AdvancedImpactService`, qui copie un chemin par nœud et non par relation, sur un graphe de 100 000 nœuds au plus.
- Les bornes publiques (profondeur 1 à 32, résultats 1 à 10 000, 1 000 racines).

## Statut des informations

| Affirmation | Statut | Source ou preuve |
|---|---|---|
| Une copie du chemin et une signature concaténée par relation suivie | [Existant vérifié] | `ImpactAnalysisService.java:224-241`, `:372-381` |
| La limite s'applique après le parcours complet | [Existant vérifié] | même fichier, `:81-82`, `:129-130`, `:251-259` |
| Plusieurs gigaoctets alloués sur un graphe synthétique dense | [Existant vérifié] par l'audit, non rejoué ici | AUD-PERF-18 |
| Coût sur un projet réel dense | [Question] non bloquante | tâche 2.1 |
| Pas de plafond de symboles visités | [Décision] du coordinateur, réversible | 28 décembre 2026, non posée au propriétaire |

## Impact

- **Modules du reactor** : `minos-application`.
- **Surfaces publiques** (CLI, API Java, MCP, IntelliJ, NEXUS) : aucune sortie ne change ; `impact`, `change-impact`, `minos_impact`, `minos_impact_v2` et `minos_change_impact` coûtent moins.
- **ADR** : aucun. DATA-0010 (profondeur de 1 à 32) inchangé.
- **Gates à rejouer** : `scripts/architecture/check-module-boundaries.py` (la règle A18 nomme `ImpactAnalysisService`) ; aucun scope JaCoCo ne couvre `com/minos/impact`.
- **Plateformes** : identique sous Windows et Linux.
- **Documentation durable et diagrammes** : dossier `tests-lies-et-impact.md`, `docs/user/release-notes/unreleased.md`.
- **Dépendances** : aucune par le contenu ; après `stabiliser-les-mesures-de-tas`, qui modifie le banc dont se sert la tâche 2.1.

## Questions ouvertes

Aucune bloquante.
