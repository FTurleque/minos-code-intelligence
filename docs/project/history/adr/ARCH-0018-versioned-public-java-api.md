---
id: ARCH-0018
title: "Versionner une API Java publique indépendante des modèles internes"
domain: architecture
rules: false
---

# Versionner une API Java publique indépendante des modèles internes

> **Archivé le 2026-12-23** : Superseded by [ARCH-0016](../../../architecture/adr/ARCH-0016-stable-cli-contract.md) (points 4 à 6), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-07-24
- **Remplacé par** : [ARCH-0016](../../../architecture/adr/ARCH-0016-stable-cli-contract.md), points 4 à 6

## Context

Des systèmes Java doivent pouvoir appeler MINOS directement. S'ils utilisaient les classes internes, chaque évolution des adaptateurs SCIP, du stockage local, de la CLI ou du MCP pourrait les casser.

L'alternative est de laisser les intégrations dépendre de ces classes internes. Elle est écartée parce que ces classes doivent pouvoir évoluer (source : question de décision du jalon M11, [`DECISION_M11.md`](../milestones/m11/DECISION_M11.md)).

## Decision

**Statut : acceptée (2026-07-24).** Origine : jalon M11 (API publique).

MINOS expose un contrat Java public versionné autour de `MinosApi` et de son implémentation locale.

- Le contrat possède une version explicite.
- Les modèles publics sont séparés des modèles internes et des modèles des fournisseurs.
- La surface couvre les capacités métier déjà stabilisées.
- Les implémentations locales restent remplaçables derrière le contrat.
- Le contrat évolue de façon additive, ou passe par une nouvelle version explicite.

Périmètre : `minos-api`. Hors périmètre : la CLI ([ARCH-0016](../../../architecture/adr/ARCH-0016-stable-cli-contract.md)), le MCP ([ARCH-0017](../../../architecture/adr/ARCH-0017-mcp-stdio-read-only.md)) et la langue des valeurs sérialisées ([ARCH-0086](ARCH-0086-langue-des-constantes-des-contrats-publics.md)).

## Do's and Don'ts

### Do

- Déclarer une version de contrat explicite sur chaque API publique.
- Convertir les modèles internes en modèles publics à la frontière.
- Ajouter une méthode ou un champ sans changer ceux qui existent ; sinon, publier une nouvelle version.

### Don't

- Ne nommer aucun type des adaptateurs SCIP, du stockage local, de la CLI, du MCP ou des classes internes dans une signature publique.
- Ne pas modifier le contrat de façon incompatible sous la même version.

## Consequences

### Positive

- Les intégrations Java disposent d'une frontière stable et testable, sans couplage au stockage, à SCIP ni au lancement de MINOS.

### Negative

- Les modèles publics doublent une partie des modèles internes, et une conversion s'écrit pour chaque donnée exposée.

### Risks

- Une API publique sans test de contrat pourrait laisser fuir un type interne. Un besoin incompatible avec le contrat en vigueur se traite par une nouvelle version.

## Compliance and Enforcement

### Automated Enforcement

- `MinosApiContractTest` (`minos-api`), par `./mvnw verify` : la version du contrat est explicite, et les signatures publiques et les composants des modèles publics ne nomment aucun type interne de MINOS.
- `MinosMultiRepositoryApiContractTest`, `AdvancedCodeIntelligenceApiContractTest`, `SemanticCodeIntelligenceApiContractTest` et `SemanticExplorationApiContractTest` (`minos-api`) : tests de contrat des autres API publiques. Leur portée n'est pas détaillée ici.

### Manual Enforcement

- Toute évolution d'une API publique est additive ou passe par une nouvelle version explicite.

## References

- Guide : [`java-api.md`](../../../user/java-api.md) ; vue : [`surfaces-publiques.md`](../../../architecture/diagrams/capacites/surfaces-publiques.md).
- Décision et contrat du jalon : [`DECISION_M11.md`](../milestones/m11/DECISION_M11.md), [`API.md`](../milestones/m11/API.md).
