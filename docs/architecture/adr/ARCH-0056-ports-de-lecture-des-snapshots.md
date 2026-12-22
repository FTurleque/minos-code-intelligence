---
id: ARCH-0056
title: "Exposer un port de lecture de snapshot indépendant du store mémoire"
domain: architecture
rules: false
---

# Exposer un port de lecture de snapshot indépendant du store mémoire

## Context

Un snapshot est la connaissance d'un projet à un instant donné : symboles, usages et relations. Pour répondre vite, MINOS construit à partir du snapshot actif un index en mémoire, `InMemoryCodeKnowledgeStore`, qui sait aussi écrire.

La vue `SnapshotQueryView`, publiée dans la version 1.2.0, rend cette classe concrète par `queryStore()` et son type imbriqué par `indexMetrics()`. Un cas d'usage de lecture dépend donc d'une implémentation, et il peut modifier l'index qu'il lit. Aucun autre moyen de lire, même un double de test, ne peut le servir.

`SnapshotQueryView` est un record public. Changer le type d'un de ses composants change son constructeur et ses descripteurs binaires, ce qui casse un appelant déjà compilé.

### Critères de décision

1. Un cas d'usage de lecture ne peut ni nommer l'implémentation mémoire ni atteindre une écriture. Ce critère prime.
2. Aucun contrat public ne change en silence.
3. Résultats, classement, ordre et métriques restent identiques.
4. Le port se limite aux lectures dont un consommateur réel a besoin.

### Alternatives

Étudiées le 2026-10-05, avec la décision :

- **Garder l'exposition de la classe mémoire** — écarté : plus simple à court terme, mais tous les consommateurs restent liés à ses détails et à ses écritures.
- **Une interface qui recopie toute l'implémentation** — écarté : elle déplace le couplage sans le réduire.

Étudiées le 2026-10-22 pour la migration du record (changement `exposer-un-port-de-lecture-de-snapshot`, décision D2) :

- **Ajouter un accesseur neutre au record existant** — écarté : son constructeur exigerait toujours la classe mémoire, donc aucun double ne pourrait produire une vue.
- **Une rupture versionnée** — écartée : une migration additive suffit.

## Decision

**Statut : acceptée (2026-10-05).** Origine : chantier de consolidation du stockage et des frontières hexagonales, tâche SH-04.

Les cas d'usage lisent le snapshot actif par une vue et un port neutres, définis par leurs consommateurs. L'index en mémoire implémente ce port et reste une optimisation interne.

1. **Port de lecture.** `CodeKnowledgeReader` (`minos-engine`) porte les seules lectures de la connaissance du code. Les services de requête reçoivent ce port.
2. **Port d'écriture.** `CodeKnowledgeStore` étend `CodeKnowledgeReader` et déclare la voie d'écriture, réservée à l'ingestion et à la construction de l'index. `minos-application` ne le nomme pas.
3. **Vue neutre.** `SnapshotReadView`, obtenue par `CodeKnowledgeSnapshotStore.loadActiveReadView`, rend le port de lecture et l'index des relations entrantes `IncomingRelationships`. Elle ne porte aucune métrique tant qu'aucun consommateur de production n'en lit.
4. **Identité.** Une requête lit un seul et même snapshot du début à la fin. Un appelant qui n'a besoin que de l'identifiant du snapshot actif utilise `activeSnapshotId`, sans charger le snapshot.
5. **Autorité.** Le snapshot structuré fait foi. Les index secondaires se reconstruisent, et les budgets et limites de cache sont conservés.
6. **Séparation locale.** Séparer lectures et écritures n'introduit ni broker, ni Event Sourcing, ni seconde base.
7. **Contrat public.** Le type d'un composant de record public ne se remplace pas directement. La migration est additive : un nouvel accesseur ou une nouvelle vue neutre, l'ancien contrat déprécié et conservé. Sinon, la rupture est explicitement versionnée avant le retrait. `SnapshotQueryView`, `loadActiveQueryView` et la surcharge `ImpactAnalysisService.analyze(SnapshotQueryView, …)` sont ainsi dépréciés depuis 1.3.0, sans retrait programmé, et rendent les mêmes résultats.

Périmètre : `com.minos.store` dans `minos-engine`, les cas d'usage de lecture de `minos-application`, les deux stores de snapshots de `minos-storage`. Hors périmètre : la fusion des adaptateurs de stockage ([ARCH-0068](ARCH-0068-modules-dependances-et-propriete-des-packages.md) § 4), le coût mémoire de l'index, toute évolution d'algorithme.

## Do's and Don'ts

### Do

- Faire recevoir `CodeKnowledgeReader` ou `SnapshotReadView` à tout nouveau cas d'usage de lecture.
- Ajouter une lecture au port seulement quand un consommateur réel l'appelle.
- Déprécier et conserver l'ancien contrat quand un record public évolue, ou écrire la rupture dans `docs/user/java-api.md`.
- Prouver que résultats, classement, ordre et métriques ne changent pas.

### Don't

- Ne pas nommer `InMemoryCodeKnowledgeStore` hors du package `com.minos.store` du moteur.
- Ne pas appeler `queryStore()` ni `loadActiveQueryView` dans du code nouveau.
- Ne pas écrire dans un index par une vue de lecture.
- Ne pas mêler une évolution d'algorithme à une migration de contrat.

## Consequences

### Positive

- L'index en mémoire se remplace, et les cas d'usage se testent avec un double de lecture.
- Une écriture depuis un cas d'usage de lecture est refusée par la CI.

### Negative

- Deux vues du même snapshot coexistent tant que l'ancien contrat n'est pas retiré.
- Le passage des services de requête à `CodeKnowledgeReader` rompt la compatibilité binaire de ces classes internes ; `docs/user/java-api.md` les liste.
- La décision n'apporte aucun gain de performance : un index complet se construit toujours une fois par vue.

### Risks

- Un store tiers qui n'implémente que l'ancienne méthode reste servi par défaut, au prix de l'ancien index. Retirer l'ancien contrat impose de versionner la rupture.

### Réversibilité

Revenir à l'exposition de la classe mémoire ne touche aucune donnée persistée. Il faudrait rebrancher les services de requête sur l'ancien contrat, qui existe encore, et retirer la règle A18. Un appelant qui utilise déjà la vue neutre serait cassé.

## Compliance and Enforcement

### Automated Enforcement

- Règle A18 de `scripts/architecture/check-module-boundaries.py` (job `invariants`) : seul `com.minos.store` de `minos-engine` nomme `InMemoryCodeKnowledgeStore` ; l'ancienne vue n'est utilisée que par la liste fermée `LEGACY_SNAPSHOT_VIEW_USERS` ; `minos-application` ne nomme pas `CodeKnowledgeStore`.
- `SnapshotReadViewTest` et `PublishedStoreContractTest` (`minos-engine`) : lectures par le port, contrat publié en 1.2.0 toujours résolu.
- `ReadViewSubstitutionTest` (`minos-application`) : les cas d'usage fonctionnent avec une vue qui n'est pas l'index mémoire.
- `FileSymbolSnapshotStoreReadViewTest` (`minos-storage`) : les deux contrats partagent la même vue en cache.

### Manual Enforcement

- Aucun cas d'usage de lecture n'accède aux écritures du store.
- Toute modification d'un record public est additive ou écrite comme rupture versionnée.

## References

- Changements OpenSpec : `exposer-un-port-de-lecture-de-snapshot`, `lire-l-identite-du-snapshot-actif-sans-le-charger`, `lire-l-identifiant-du-snapshot-a-la-reconciliation`.
- Vues arc42 : [section 8](../arc42/08-concepts-transverses.md).
- Plan : [chantier stockage et frontières hexagonales](../../project/roadmap/storage-hexagonal-2026-10/README.md), tâches SH-04 et SH-12.
- Mise en œuvre et mesures datées : [fiche ARCH-0056](../../project/history/adr/mise-en-oeuvre/ARCH-0056.md).
- Décisions liées : [DATA-0024](DATA-0024-active-snapshot-query-view-and-rebuildable-indexes.md) (vue active et index reconstructibles), [ARCH-0042](ARCH-0042-racine-de-composition.md) (racine de composition).
- Lectures : [Cockburn, Ports and Adapters](https://alistair.cockburn.us/hexagonal-architecture) ; [Microsoft, CQRS avec stockage commun](https://learn.microsoft.com/en-us/azure/architecture/patterns/cqrs).
