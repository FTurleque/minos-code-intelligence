---
id: DATA-0009
title: "Modéliser les identités de symboles sans inventer de canonicité"
domain: data
rules: false
---

# Modéliser les identités de symboles sans inventer de canonicité

> **Archivé le 2026-12-23** : Superseded by [DATA-0010](../../../architecture/adr/DATA-0010-normalized-relationship-semantics.md) (point 1), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-07-24
- **Remplacé par** : [DATA-0010](../../../architecture/adr/DATA-0010-normalized-relationship-semantics.md), point 1

## Context

Pour retrouver une classe ou une méthode d'un snapshot à l'autre, MINOS lui donne une identité. Il part de celle que publie l'indexeur, dont la précision varie selon le langage et le fournisseur. Une telle identité peut être utilisable sans être assez stable ou complète pour être **canonique**, c'est-à-dire valable pour tous les fournisseurs.

L'alternative est de compléter ce que le fournisseur ne dit pas : déduire un nom qualifié, un type de symbole ou une surcharge. Elle est écartée parce que l'information produite ressemblerait à un fait sans en être un. Le jalon M2 en donne un cas : `scip-typescript 0.4.0` publie deux déclarations surchargées et leur implémentation sous un seul identifiant, et MINOS garde ce fait fusionné (source : [`DECISION_M2.md`](../milestones/m2/DECISION_M2.md), 2026-07-23).

## Decision

**Statut : acceptée (2026-07-24).** Origine : jalon M2 (intelligence des symboles).

MINOS conserve une identité normalisée, indépendante du fournisseur, et qualifie explicitement sa qualité :

- `CANONICAL` n'est utilisé que lorsqu'une identité canonique est réellement démontrée ;
- les symboles du projet peuvent utiliser `STRUCTURAL_FALLBACK`, une identité de repli construite sur la structure du code ;
- les symboles externes peuvent utiliser `PROVIDER_SCOPED_FALLBACK`, une identité de repli valable pour un seul fournisseur ;
- aucun `qualifiedName`, type de symbole (`kind`), surcharge ou symbole externe n'est inventé pour compenser une lacune du fournisseur ;
- les non-résolutions restent explicites et persistables.

Périmètre : modèle des symboles de `minos-domain`, normalisation par les fournisseurs et snapshots. Hors périmètre : identité des projets ([DATA-0007](../../../architecture/adr/DATA-0007-attribuer-identites-projet-workspace-dans-registre-local.md)) et relations entre symboles ([DATA-0010](../../../architecture/adr/DATA-0010-normalized-relationship-semantics.md)).

## Do's and Don'ts

### Do

- Donner une qualité à chaque identité de symbole.
- Choisir une identité de repli dès que la canonicité n'est pas démontrée.
- Persister un symbole non résolu comme tel.

### Don't

- Ne pas marquer `CANONICAL` une identité sans démonstration.
- Ne pas remplir un `qualifiedName`, un `kind`, une surcharge ou un symbole externe que le fournisseur ne donne pas.

## Consequences

### Positive

- La recherche et les snapshots restent stables sans faire passer une heuristique pour un fait.

### Negative

- Un consommateur doit tenir compte de la qualité d'identité quand il compare ou corrèle des symboles.
- Une lacune du fournisseur reste visible dans les résultats.

### Risks

- Un consommateur peut comparer deux identités de repli de fournisseurs différents comme si elles étaient canoniques. La qualité jointe à l'identité réduit ce risque ; un nouveau fournisseur qui démontre des identités canoniques conduit à réexaminer l'usage de `CANONICAL`.

## Compliance and Enforcement

### Automated Enforcement

- `ScipSymbolNormalizerTest` (`minos-provider-scip`), par `./mvnw -pl minos-provider-scip -am test` : qualité d'identité des symboles du projet et des symboles externes, stabilité de l'identité, refus d'inventer un nom ou un langage. Il ne couvre que la normalisation SCIP.

### Manual Enforcement

- Aucune identité n'est marquée `CANONICAL` sans démonstration, et aucune donnée de symbole n'est inventée.

## References

- Décision et preuves du jalon : [`DECISION_M2.md`](../milestones/m2/DECISION_M2.md) et les [rapports M2](../milestones/m2).
- Modèle d'origine : [`MODELE_DOMAINE.md`](../milestones/m0/MODELE_DOMAINE.md) (section `identityQuality`).
