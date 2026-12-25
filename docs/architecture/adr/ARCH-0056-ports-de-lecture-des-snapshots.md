---
id: ARCH-0056
title: "Lire le snapshot actif par une vue neutre, mise en cache et reconstructible"
domain: architecture
rules: false
---

# Lire le snapshot actif par une vue neutre, mise en cache et reconstructible

## Context

Un snapshot est la connaissance d'un projet à un instant donné : symboles, occurrences et relations. Les requêtes de MINOS lisent le **snapshot actif**, un fichier. Le relire et reconstruire ses index à chaque requête coûte cher, et ce coût croît avec la taille du projet. La mesure de référence du jalon M15 relève un chargement complet par requête.

Garder le snapshot en mémoire résout ce coût, à condition qu'une promotion devienne visible immédiatement. Or une promotion peut venir d'une autre instance du magasin, par exemple dans un autre processus, et un même `snapshotId` peut être republié avec un contenu différent.

L'index en mémoire, `InMemoryCodeKnowledgeStore`, sait aussi écrire. La vue `SnapshotQueryView`, publiée dans la version 1.2.0, rend cette classe concrète par `queryStore()` et son type imbriqué par `indexMetrics()`. Un cas d'usage de lecture qui passe par elle dépend d'une implémentation et peut modifier l'index qu'il lit. `SnapshotQueryView` est un record public : changer le type d'un de ses composants casse un appelant déjà compilé.

### Critères de décision

1. Une requête ne lit jamais un snapshot périmé. Ce critère prime pour le cache.
2. Un cas d'usage de lecture ne peut ni nommer l'implémentation mémoire ni atteindre une écriture. Ce critère prime pour le port.
3. Des requêtes répétées sur le même snapshot ne le chargent qu'une fois.
4. Aucun contrat public ne change en silence ; résultats, classement, ordre, métriques et format sur disque restent identiques.
5. Le port se limite aux lectures dont un consommateur réel a besoin.

### Alternatives

Cache et index, écartées le 2026-07-26 :

- **Charger le snapshot à chaque requête** — le coût se répète à l'identique sur un snapshot inchangé.
- **S'en remettre à une invalidation explicite après chaque promotion** — elle ne voit pas une promotion faite par une autre instance.
- **Reconnaître une vue par `(projectId, snapshotId)` seul** — une republication sous le même identifiant rendrait un contenu périmé.
- **Persister les index** — ils deviendraient une seconde source de vérité.

Port de lecture, écartées le 2026-10-05 et le 2026-10-22 (changement `exposer-un-port-de-lecture-de-snapshot`, D2) :

- **Garder l'exposition de la classe mémoire** — tous les consommateurs restent liés à ses détails et à ses écritures.
- **Une interface qui recopie toute l'implémentation** — elle déplace le couplage sans le réduire.
- **Ajouter un accesseur neutre au record existant** — son constructeur exigerait toujours la classe mémoire, donc aucun double ne pourrait produire une vue.
- **Une rupture versionnée** — une migration additive suffit.

## Decision

**Statut : acceptée (2026-10-05).** Origine : chantier de consolidation du stockage et des frontières hexagonales, tâche SH-04. Réunit aussi DATA-0024 (jalon M15, 2026-07-26).

Les cas d'usage lisent le snapshot actif par une vue et un port neutres, définis par leurs consommateurs. L'index en mémoire implémente ce port et reste une optimisation interne, jetable et reconstructible.

### Port et vue neutres

1. **Port de lecture.** `CodeKnowledgeReader` (`minos-engine`) porte les seules lectures de la connaissance du code. Les services de requête reçoivent ce port.
2. **Port d'écriture.** `CodeKnowledgeStore` étend `CodeKnowledgeReader` et déclare la voie d'écriture, réservée à l'ingestion et à la construction de l'index. `minos-application` ne le nomme pas.
3. **Vue neutre.** `SnapshotReadView`, obtenue par `CodeKnowledgeSnapshotStore.loadActiveReadView`, est immuable. Elle contient le descripteur du snapshot (`SnapshotDescriptor`), le snapshot lui-même (`CodeKnowledgeSnapshot`), son port de lecture, l'index des relations entrantes `IncomingRelationships` et son coût de construction. Elle ne porte aucune métrique d'index (`IndexMetrics`) tant qu'aucun consommateur de production n'en lit.
4. **Identité.** Une requête lit un seul et même snapshot du début à la fin. Un appelant qui n'a besoin que de l'identifiant du snapshot actif utilise `activeSnapshotId`, sans charger le snapshot.
5. **Autorité.** Le snapshot structuré fait foi. Les index se reconstruisent entièrement depuis `CodeKnowledgeSnapshot` et ne sont jamais persistés comme une nouvelle source de vérité. Les budgets et limites de cache sont conservés.
6. **Séparation locale.** Séparer lectures et écritures n'introduit ni broker, ni Event Sourcing, ni seconde base.
7. **Contrat public.** Le type d'un composant de record public ne se remplace pas directement. La migration est additive : un nouvel accesseur ou une nouvelle vue neutre, l'ancien contrat déprécié et conservé. Sinon, la rupture est explicitement versionnée avant le retrait. `SnapshotQueryView`, `loadActiveQueryView` et la surcharge `ImpactAnalysisService.analyze(SnapshotQueryView, …)` sont ainsi dépréciés depuis 1.3.0, sans retrait programmé, et rendent les mêmes résultats.

### Cache des vues

8. **Cache borné et identité.** `FileSymbolSnapshotStore` conserve un cache borné de vues. L'identité logique d'une vue est `(projectId, snapshotId)`. Avant de servir une vue du cache, le magasin compare aussi le descripteur complet du snapshot actif : nom du fichier, somme de contrôle, version et cardinalités.
9. **Publication sûre.** Une vue construite n'est publiée que si son snapshot est toujours actif :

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

10. **Invalidation facultative.** Une instance qui promeut un snapshot invalide sa propre vue pour libérer la mémoire, mais **la correction ne dépend pas de cet appel**. La relecture du pointeur actif détecte une promotion faite par une autre instance : une vue du cache ne masque jamais une promotion.
11. **Contrats inchangés.** Les résultats, tris, filtres et limites des contrats existants ne changent pas.

Périmètre : `com.minos.store` dans `minos-engine`, les cas d'usage de lecture de `minos-application`, les stores de snapshots de `minos-storage` et le cache de `FileSymbolSnapshotStore`. Hors périmètre : le format persisté, les plafonds en octets et le budget de mémoire des vues ([DATA-0090](DATA-0090-port-de-connaissance-et-persistance-des-snapshots-etendue-des-declarations.md)), la réunion des adaptateurs de stockage ([ARCH-0068](ARCH-0068-modules-dependances-et-propriete-des-packages.md) § 4), la rétention des anciens snapshots, toute évolution d'algorithme.

## Do's and Don'ts

### Do

- Faire recevoir `CodeKnowledgeReader` ou `SnapshotReadView` à tout nouveau cas d'usage de lecture, et n'ajouter une lecture au port que si un consommateur réel l'appelle.
- Comparer le descripteur complet avant de servir une vue du cache, et le relire après la construction.
- Garder tout nouvel index reconstructible depuis `CodeKnowledgeSnapshot`.
- Déprécier et conserver l'ancien contrat quand un record public évolue, ou écrire la rupture dans `docs/user/java-api.md`.
- Prouver que résultats, classement, ordre et métriques ne changent pas.

### Don't

- Ne pas nommer `InMemoryCodeKnowledgeStore` hors du package `com.minos.store` du moteur.
- Ne pas appeler `queryStore()` ni `loadActiveQueryView` dans du code nouveau, ni écrire dans un index par une vue de lecture.
- Ne pas faire dépendre la correction du cache de l'appel d'invalidation.
- Ne pas persister les index comme une nouvelle source de vérité.
- Ne pas mêler une évolution d'algorithme à une migration de contrat.

## Consequences

### Positive

- Les requêtes répétées sur le même snapshot réutilisent une seule désérialisation, et une promotion concurrente ne publie pas de vue obsolète.
- L'index en mémoire se remplace, et les cas d'usage se testent avec un double de lecture. Une écriture depuis un cas d'usage de lecture est refusée par la CI.
- Le format sur disque ne change pas.

### Negative

- Chaque vue en cache occupe la mémoire du processus, et les index sont reconstruits à chaque nouveau processus.
- Une recherche par préfixe ou par fragment de nom peut encore parcourir tous les symboles d'un projet.
- Le port n'apporte aucun gain de performance : un index complet se construit toujours une fois par vue.
- Deux vues du même snapshot coexistent tant que l'ancien contrat n'est pas retiré.
- Le passage des services de requête à `CodeKnowledgeReader` rompt la compatibilité binaire de ces classes internes ; `docs/user/java-api.md` les liste.

### Risks

- De gros snapshots peuvent épuiser la mémoire. Les plafonds et le budget de DATA-0090 réduisent ce risque ; un coût de construction devenu gênant au démarrage ferait réexaminer la persistance des index.
- Un store tiers qui n'implémente que l'ancienne méthode reste servi par défaut, au prix de l'ancien index.

### Réversibilité

Le cache et le port se retirent sans migration : le snapshot persisté contient tout. Revenir à la classe mémoire demanderait de rebrancher les services de requête sur l'ancien contrat et de retirer la règle A18 ; un appelant de la vue neutre serait cassé. Persister les index demanderait un format versionné et une règle de cohérence avec le snapshot.

## Compliance and Enforcement

### Automated Enforcement

- Règle A18 de `scripts/architecture/check-module-boundaries.py` (job `invariants`) : seul `com.minos.store` de `minos-engine` nomme `InMemoryCodeKnowledgeStore` ; l'ancienne vue n'est utilisée que par la liste fermée `LEGACY_SNAPSHOT_VIEW_USERS` ; `minos-application` ne nomme pas `CodeKnowledgeStore`.
- Tests lancés par `./mvnw verify` :
  - `SnapshotReadViewTest` et `PublishedStoreContractTest` (`minos-engine`) : lectures par le port, contrat publié en 1.2.0 toujours résolu ;
  - `ReadViewSubstitutionTest` (`minos-application`) : les cas d'usage fonctionnent avec une vue qui n'est pas l'index mémoire ;
  - `FileSymbolSnapshotStoreReadViewTest` (`minos-storage`) : les deux contrats partagent la même vue en cache ;
  - `FileSymbolSnapshotStoreCacheTest` (`minos-storage`) : réutilisation de la vue, promotion externe visible sans invalidation, republication d'un même `snapshotId` sans contenu périmé, construction unique sous requêtes concurrentes.

### Manual Enforcement

- Aucun cas d'usage de lecture n'accède aux écritures du store.
- Toute évolution du cache garde l'identité `(projectId, snapshotId)`, la comparaison du descripteur et la relecture du pointeur actif.
- Toute modification d'un record public est additive ou écrite comme rupture versionnée.

## References

- Changements OpenSpec : `exposer-un-port-de-lecture-de-snapshot`, `lire-l-identite-du-snapshot-actif-sans-le-charger`, `lire-l-identifiant-du-snapshot-a-la-reconciliation`.
- Vues : [`persistance-snapshots.md`](../diagrams/capacites/persistance-snapshots.md) ; arc42, [section 8](../arc42/08-concepts-transverses.md).
- Jalon et plan : [`M15_EXECUTION.md`](../../project/roadmap/M15_EXECUTION.md) (S7 et S8), [`M15_S1_BASELINE.md`](../../project/history/milestones/m15/M15_S1_BASELINE.md) (mesure de référence), [chantier stockage et frontières hexagonales](../../project/roadmap/storage-hexagonal-2026-10/README.md) (SH-04 et SH-12).
- Mise en œuvre et mesures datées : fiches [ARCH-0056](../../project/history/adr/mise-en-oeuvre/ARCH-0056.md) et [DATA-0024](../../project/history/adr/mise-en-oeuvre/DATA-0024.md); la liste des index reconstruits est dans l'archive de [DATA-0024](../../project/history/adr/DATA-0024-active-snapshot-query-view-and-rebuildable-indexes.md#index-reconstructibles).
- Décisions liées : [ARCH-0042](ARCH-0042-racine-de-composition.md) (racine de composition), [ADR 0047](../../project/history/adr/0047-snapshot-pagine-ou-mappe-et-table-de-chaines.md) (snapshot en mémoire et table de chaînes, archivée).
- Lectures : [Cockburn, Ports and Adapters](https://alistair.cockburn.us/hexagonal-architecture) ; [Microsoft, CQRS avec stockage commun](https://learn.microsoft.com/en-us/azure/architecture/patterns/cqrs).
- Remplace : [DATA-0024](../../project/history/adr/DATA-0024-active-snapshot-query-view-and-rebuildable-indexes.md) (points 5 et 8 à 11).
