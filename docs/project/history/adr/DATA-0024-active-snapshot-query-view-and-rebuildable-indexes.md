---
id: DATA-0024
title: "Mettre en cache une vue du snapshot actif et reconstruire ses index en mémoire"
domain: data
rules: false
---

# Mettre en cache une vue du snapshot actif et reconstruire ses index en mémoire

> **Archivé le 2026-12-23** : Superseded by [ARCH-0056](../../../architecture/adr/ARCH-0056-ports-de-lecture-des-snapshots.md) (points 5 et 8 à 11), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-07-26
- **Remplacé par** : [ARCH-0056](../../../architecture/adr/ARCH-0056-ports-de-lecture-des-snapshots.md), points 5 et 8 à 11

## Context

Les requêtes de MINOS lisent le **snapshot actif** d'un projet, un fichier qui contient ses symboles, leurs occurrences et leurs relations. Le relire et reconstruire ses index à chaque requête coûte cher, et ce coût croît avec la taille du projet. La mesure de référence du jalon M15 relève un chargement complet du snapshot par requête.

Garder le snapshot en mémoire résout ce coût, à deux conditions de correction :

1. une promotion de snapshot devient visible immédiatement pour les nouvelles requêtes ;
2. le snapshot persisté reste la source de vérité, et un index en mémoire peut toujours être détruit puis reconstruit.

Une promotion peut venir d'une autre instance du magasin, par exemple dans un autre processus. Un même `snapshotId` peut aussi être republié avec un contenu différent.

### Critères de décision

1. Une requête ne lit jamais un snapshot périmé. Ce critère prime.
2. Des requêtes répétées sur le même snapshot ne le chargent qu'une fois.
3. Les résultats et le format sur disque ne changent pas.

### Alternatives

Écartées par la décision du 2026-07-26 :

- **Charger le snapshot à chaque requête** — écarté : le coût se répète à l'identique sur un snapshot inchangé.
- **S'en remettre à une invalidation explicite après chaque promotion** — écarté : elle ne voit pas une promotion faite par une autre instance.
- **Reconnaître une vue par `(projectId, snapshotId)` seul** — écarté : une republication sous le même identifiant rendrait un contenu périmé.
- **Persister les index** — écarté : ils deviendraient une seconde source de vérité.

## Decision

**Statut : acceptée (2026-07-26).** Origine : jalon M15 (étapes S7 et S8).

MINOS construit une vue de requête immuable du snapshot actif, `SnapshotReadView`. L'ancien contrat `SnapshotQueryView` est servi depuis cette vue ([ARCH-0056](../../../architecture/adr/ARCH-0056-ports-de-lecture-des-snapshots.md)). Une vue contient :

- le descripteur du snapshot (`SnapshotDescriptor`) ;
- le snapshot lui-même (`CodeKnowledgeSnapshot`) ;
- le magasin en mémoire et ses index (`InMemoryCodeKnowledgeStore`) ;
- son coût de construction.

`FileSymbolSnapshotStore` conserve un cache borné de ces vues. L'identité logique d'une vue est `(projectId, snapshotId)`. Avant de servir une vue du cache, le magasin compare aussi le descripteur complet : nom du fichier, somme de contrôle, version et cardinalités.

### Publication sûre

Quand la vue demandée n'est pas en cache, elle n'est publiée que si le snapshot chargé est toujours actif :

```mermaid
flowchart TB
    read[Lire le descripteur actif A] --> load[Charger et vérifier le snapshot A]
    load --> build[Construire les index]
    build --> again[Relire le descripteur actif]
    again --> check{A est toujours actif ?}
    check -->|oui| publish[Publier la vue immuable]
    check -->|non| discard[Écarter la vue et recommencer]
    discard --> read
```

Une instance qui promeut un snapshot invalide sa propre vue pour libérer la mémoire, mais **la correction ne dépend pas de cet appel**. La relecture du pointeur actif détecte une promotion faite par une autre instance.

### Index reconstructibles

Le magasin en mémoire reconstruit notamment ces index :

| Clé | Valeur |
|---|---|
| `symbolId` | symbole |
| `normalizedName` | symboles |
| `qualifiedName` | symboles |
| `fileId` | symboles |
| `resolvedSymbolId` | occurrences |
| `sourceEntity` | relations |
| `targetEntity` | relations |
| `relationshipKind` | relations |

Les entités normalisées restent la référence. Les index se reconstruisent entièrement depuis `CodeKnowledgeSnapshot` et ne sont jamais persistés comme une nouvelle source de vérité.

### Invariants

- `(projectId, snapshotId)` est l'identité logique du cache.
- Le descripteur actif est la preuve de la version réellement sélectionnée.
- Une vue servie depuis le cache ne masque jamais une promotion.
- Les résultats, tris, filtres et limites des contrats existants ne changent pas.

Périmètre : vue de requête et index du cœur (`minos-engine`), cache de `FileSymbolSnapshotStore` (`minos-storage`). Hors périmètre : le port de lecture ([ARCH-0056](../../../architecture/adr/ARCH-0056-ports-de-lecture-des-snapshots.md)), le format persisté, les plafonds en octets et le budget de mémoire des vues ([DATA-0085](../../../architecture/adr/DATA-0085-port-de-connaissance-et-persistance-des-snapshots-vues-comptees.md)), la rétention des anciens snapshots.

## Do's and Don'ts

### Do

- Comparer le descripteur complet avant de servir une vue du cache.
- Relire le descripteur actif après la construction et écarter la vue si le snapshot n'est plus actif.
- Garder tout nouvel index reconstructible depuis `CodeKnowledgeSnapshot`.

### Don't

- Ne pas faire dépendre la correction du cache de l'appel d'invalidation.
- Ne jamais laisser une vue du cache masquer une promotion.
- Ne pas persister les index comme une nouvelle source de vérité.
- Ne pas modifier les résultats, tris, filtres et limites des contrats existants.

## Consequences

### Positive

- Les requêtes répétées sur le même snapshot réutilisent une seule désérialisation.
- Les index sont construits une fois par vue et partagés entre la CLI, l'API, le MCP et NEXUS lorsqu'ils utilisent le même magasin.
- Une promotion concurrente ne publie pas de vue obsolète.
- La décision ne change pas le format sur disque.
- Le coût de construction et la cardinalité des index sont mesurables.

### Negative

- Chaque vue en cache occupe la mémoire du processus.
- Une recherche par préfixe ou par fragment de nom peut encore parcourir tous les symboles d'un projet, quand les index exacts ne suffisent pas à préserver le classement existant.
- Les index sont reconstruits à chaque nouveau processus, puisqu'ils ne sont pas persistés.
- Aucune politique automatique ne supprime les anciens snapshots.

### Risks

- De gros snapshots peuvent épuiser la mémoire. Les plafonds et le budget de DATA-0085 réduisent ce risque ; un coût de construction devenu gênant au démarrage ferait réexaminer la persistance des index.

### Réversibilité

Le cache se retire sans migration : le snapshot persisté contient tout, et les requêtes reviennent à un chargement complet chacune. Persister les index demanderait en revanche un format versionné et une règle de cohérence avec le snapshot.

## Compliance and Enforcement

### Automated Enforcement

- `FileSymbolSnapshotStoreCacheTest` (`minos-storage`, lancé par `mvnw verify`) : réutilisation de la vue, promotion externe visible sans invalidation explicite, republication d'un même `snapshotId` sans contenu périmé, construction unique quand plusieurs requêtes demandent la même vue absente du cache.

### Manual Enforcement

- Toute évolution du cache garde l'identité `(projectId, snapshotId)`, la comparaison du descripteur et la relecture du pointeur actif.

## References

- Jalon : [`M15_EXECUTION.md`](../../roadmap/M15_EXECUTION.md) (S7 et S8), [`M15_S1_BASELINE.md`](../milestones/m15/M15_S1_BASELINE.md) (mesure de référence).
- Vues : [`persistance-snapshots.md`](../../../architecture/diagrams/capacites/persistance-snapshots.md) ; arc42, [section 8](../../../architecture/arc42/08-concepts-transverses.md).
- Décision archivée liée : [ADR 0047](0047-snapshot-pagine-ou-mappe-et-table-de-chaines.md) (snapshot en mémoire et table de chaînes).
- Mise en œuvre : [fiche DATA-0024](mise-en-oeuvre/DATA-0024.md).
