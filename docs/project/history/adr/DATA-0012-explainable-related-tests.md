---
id: DATA-0012
title: "Conserver les tests liés comme dérivations explicables"
domain: data
rules: false
---

# Conserver les tests liés comme dérivations explicables

> **Archivé le 2026-12-23** : Superseded by [DATA-0010](../../../architecture/adr/DATA-0010-normalized-relationship-semantics.md) (point 3), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-07-24
- **Remplacé par** : [DATA-0010](../../../architecture/adr/DATA-0010-normalized-relationship-semantics.md), point 3

## Context

MINOS répond à la question « quels tests concernent ce code ? ». Le lien entre un symbole de production et un test vient de signaux de qualité différente : une référence, un appel, une convention de nommage ou une proximité de package.

L'alternative est de rendre une simple liste de tests, sans dire d'où vient chaque lien. Elle est écartée parce qu'une heuristique y deviendrait silencieusement un fait certain (source : [`DECISION_M5.md`](../milestones/m5/DECISION_M5.md), 2026-07-23).

## Decision

**Statut : acceptée (2026-07-24).** Origine : jalon M5 (tests liés).

MINOS représente un test lié par une relation `RELATED_TEST`, qui est une **dérivation explicable** :

- chaque résultat conserve son score, ses raisons et ses preuves ;
- les signaux de référence ou d'appel restent distinguables des heuristiques ;
- une convention de nommage ou une proximité n'est jamais promue en certitude ;
- les dérivations sont persistables et interrogeables comme les autres faits enrichis.

Périmètre : dérivation et requête des tests liés (`minos-engine`), et surfaces qui les publient. Hors périmètre : la mesure de la couverture, qu'un test lié ne prouve pas.

## Do's and Don'ts

### Do

- Rendre le score, les raisons et les preuves avec chaque test lié.
- Persister les tests liés dans le snapshot, à côté des autres relations.

### Don't

- Ne jamais présenter comme certain un lien fondé sur le nommage ou la proximité.
- Ne pas confondre un signal de référence ou d'appel avec une heuristique.

## Consequences

### Positive

- Un consommateur sait pourquoi un test est proposé et quelle confiance lui accorder.
- L'analyse d'impact réutilise ces liens sans prétendre à une couverture exhaustive à l'exécution.

### Negative

- Un test sans référence, sans appel et sans nom parlant n'est pas trouvé.

### Risks

- Un consommateur peut lire une liste de tests liés comme une preuve de couverture. Les raisons et le score réduisent ce risque ; les retirer d'une surface impose de réexaminer la décision.

## Compliance and Enforcement

### Automated Enforcement

Tests de `minos-engine`, par `./mvnw -pl minos-engine -am test` :

- `RelatedTestDerivationServiceTest` : score, raisons et preuves ; un lien fondé sur le seul nommage reste heuristique ;
- `RelatedTestHeuristicsTest` : conventions de nommage et chemins de test reconnus.

### Manual Enforcement

- Aucune heuristique n'est présentée comme un fait certain.

## References

- Décision et preuves du jalon : [`DECISION_M5.md`](../milestones/m5/DECISION_M5.md), [`RELATED_TEST_DERIVATION.md`](../milestones/m5/RELATED_TEST_DERIVATION.md) (signaux, poids et calcul du score) et les [rapports M5](../milestones/m5).
- Vue : [`tests-lies-et-impact.md`](../../../architecture/diagrams/capacites/tests-lies-et-impact.md).
- Décisions liées : [DATA-0010](../../../architecture/adr/DATA-0010-normalized-relationship-semantics.md) (relations), [BE-0015](BE-0015-conservative-impact-analysis.md) (impact).
