---
id: BE-0015
title: "Traiter l’analyse d’impact comme une estimation potentielle du graphe observé"
domain: backend
rules: false
---

# Traiter l’analyse d’impact comme une estimation potentielle du graphe observé

> **Archivé le 2026-12-23** : Superseded by [DATA-0010](../../../architecture/adr/DATA-0010-normalized-relationship-semantics.md) (point 4), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-07-24
- **Remplacé par** : [DATA-0010](../../../architecture/adr/DATA-0010-normalized-relationship-semantics.md), point 4

## Context

L'analyse d'impact répond à la question « que risque de toucher cette modification ? » en remontant les relations du snapshot analysé. Or ce graphe statique ne prouve pas tous les comportements à l'exécution : le dispatch dynamique, la réflexion, la configuration et les chargements externes peuvent échapper aux fournisseurs d'indexation.

L'alternative est de présenter le résultat comme la liste complète des éléments touchés. Elle est écartée parce qu'une absence de chemin dans le graphe ne prouve pas une absence d'impact (source : décision du jalon M8, « Frontière de vérité »).

## Decision

**Statut : acceptée (2026-07-24).** Origine : jalon M8 (analyse d'impact).

L'analyse d'impact est déterministe, bornée et explicable, et se présente toujours comme une **estimation potentielle** fondée sur le graphe disponible :

- chaque impact, direct ou indirect, porte le chemin qui l'explique ;
- la profondeur et le nombre de résultats sont bornés ;
- les cycles sont gérés explicitement ;
- les tests potentiellement impactés peuvent être dérivés ;
- les limites liées à l'exécution accompagnent le résultat ;
- aucun résultat n'est présenté comme une preuve d'exhaustivité à l'exécution.

Périmètre : analyse d'impact de `minos-application` et surfaces qui la publient. Hors périmètre : observations d'exécution ([DATA-0034](../../../architecture/adr/DATA-0034-partial-runtime-observations-with-explicit-static-correlation.md)).

## Do's and Don'ts

### Do

- Conserver le chemin explicatif de chaque impact direct ou indirect.
- Borner la profondeur et le nombre de résultats.
- Gérer les cycles explicitement et exposer les limites liées à l'exécution.

### Don't

- Ne présenter aucun résultat comme une preuve d'exhaustivité à l'exécution.
- Ne pas confondre absence de chemin statique et absence d'impact réel.

## Consequences

### Positive

- Un consommateur s'appuie sur l'impact pour choisir quoi relire et quoi tester en premier, et peut vérifier chaque chemin.

### Negative

- Un impact réel qui passe par un comportement dynamique non observé n'apparaît pas dans le résultat.

### Risks

- Un consommateur peut lire une liste vide comme « aucun impact ». Les limites jointes au résultat réduisent ce risque ; les retirer d'une surface impose de réexaminer la décision.

## Compliance and Enforcement

### Automated Enforcement

- `ImpactAnalysisRequest` (`minos-application`) refuse à la construction une profondeur hors de 1 à 32.
- `ImpactAnalysisServiceTest` (`minos-application`), par `./mvnw -pl minos-application -am test` : chemins, profondeur et cycles.

### Manual Enforcement

- Les limites liées à l'exécution restent exposées, et aucune formulation publique ne promet l'exhaustivité.

## References

- Décision et preuves du jalon : [`DECISION_M8.md`](../milestones/m8/DECISION_M8.md), [`IMPACT_ANALYSIS.md`](../milestones/m8/IMPACT_ANALYSIS.md).
- Décisions liées : [DATA-0010](../../../architecture/adr/DATA-0010-normalized-relationship-semantics.md) (relations), [DATA-0012](DATA-0012-explainable-related-tests.md) (tests liés).
