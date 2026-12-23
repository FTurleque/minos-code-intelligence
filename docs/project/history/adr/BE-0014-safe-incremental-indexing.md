---
id: BE-0014
title: "N’utiliser l’indexation incrémentale que sous preuve explicite de capacité"
domain: backend
rules: false
---

# N’utiliser l’indexation incrémentale que sous preuve explicite de capacité

> **Archivé le 2026-12-23** : Superseded by [ARCH-0064](../../../architecture/adr/ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) (point 16), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-07-24
- **Remplacé par** : [ARCH-0064](../../../architecture/adr/ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md), point 16

## Context

Quand peu de fichiers ont changé, réindexer seulement ces fichiers est tentant. Mais détecter un changement borné dans un projet ne prouve pas que l'indexeur sait produire correctement un index partiel, un « delta ».

L'alternative est de déduire l'incrémental de la seule taille du changement. Elle est écartée parce qu'une optimisation non qualifiée peut laisser un index incohérent (source : décision du jalon M7).

## Decision

**Statut : acceptée (2026-07-24).** Origine : jalon M7 (indexation incrémentale).

MINOS planifie l'indexation selon trois modes, `NONE`, `INCREMENTAL` ou `FULL`, à partir d'empreintes et d'un `ProjectChangeSet`. Il n'autorise `INCREMENTAL` que si la capacité correspondante du fournisseur est explicitement démontrée :

- les empreintes du projet, du build et des fichiers sont reproductibles et persistées ;
- les règles d'invalidation sont conservatrices ;
- un changement de build ou une capacité manquante force `FULL` ;
- l'absence de changement pertinent autorise `NONE` ;
- le repli vers une indexation complète est une propriété de sûreté, pas un échec.

Périmètre : planification de l'indexation dans `minos-engine` et capacités déclarées par les fournisseurs. Hors périmètre : la reprise d'une indexation interrompue ([BE-0039](../../../architecture/adr/BE-0039-reprise-indexation-apres-interruption.md)).

## Do's and Don'ts

### Do

- Calculer le mode à partir des empreintes persistées et du `ProjectChangeSet`.
- Forcer `FULL` au moindre changement de build ou quand une capacité manque.
- Déclarer `IndexerCapability.INCREMENTAL_INDEXING` pour un fournisseur seulement après l'avoir démontrée.

### Don't

- Ne pas choisir `INCREMENTAL` parce que le changement est petit.
- Ne pas présenter le repli complet comme une erreur.

## Consequences

### Positive

- MINOS peut optimiser les fournisseurs capables d'incrémental sans étendre cette hypothèse à tous les indexeurs.

### Negative

- Avec un fournisseur non qualifié, un changement d'un seul fichier coûte une indexation complète.

### Risks

- Une capacité déclarée à tort laisserait un index incohérent. En cas de doute sur un fournisseur, lui retirer `INCREMENTAL_INDEXING` suffit à revenir à `FULL`.

## Compliance and Enforcement

### Automated Enforcement

- `IncrementalIndexingPlannerTest` (`minos-engine`), par `./mvnw -pl minos-engine -am test` : choix entre `NONE`, `INCREMENTAL` et `FULL`.

### Manual Enforcement

- `INCREMENTAL` reste conditionné à `IndexerCapability.INCREMENTAL_INDEXING`, et les règles d'invalidation restent conservatrices.

## References

- Décision et preuves du jalon : [`DECISION_M7.md`](../milestones/m7/DECISION_M7.md), [`CONSERVATIVE_INVALIDATION.md`](../milestones/m7/CONSERVATIVE_INVALIDATION.md), [`FINGERPRINTS_AND_CHANGESET.md`](../milestones/m7/FINGERPRINTS_AND_CHANGESET.md), [`FINGERPRINT_SNAPSHOTS.md`](../milestones/m7/FINGERPRINT_SNAPSHOTS.md), [`INCREMENTAL_EXECUTION.md`](../milestones/m7/INCREMENTAL_EXECUTION.md).
- Vues : [section 6](../../../architecture/arc42/06-vue-execution.md) ; [indexation nominale](../../../architecture/diagrams/seq-indexation-nominale.md).
- Décisions liées : [ARCH-0008](ARCH-0008-negocier-indexeurs-par-capacites-explicites.md) (négociation par capacités), [DATA-0006](../../../architecture/adr/DATA-0006-promouvoir-les-index-de-maniere-atomique.md) (promotion atomique).
