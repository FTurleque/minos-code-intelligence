---
id: DATA-0010
title: "Normaliser les relations avec provenance, preuve et confiance explicites"
domain: data
rules: false
---

# Normaliser les relations avec provenance, preuve et confiance explicites

## Context

MINOS répond à des questions comme « qui appelle cette méthode ? » ou « de quoi dépend cette classe ? » à partir de relations entre symboles. Les indexeurs ne publient pas tous les mêmes relations, et un même mot n'y a pas toujours le même sens.

L'alternative est d'interpréter ce qui manque : lire un appel dans une simple référence, ou un héritage dans une implémentation. Elle est écartée parce qu'elle fabriquerait de faux faits. Le jalon M3 en donne deux cas : `scip-typescript 0.4.0` n'émet aucun `CALLS` dans les index qualifiés, et l'indicateur SCIP `is_implementation` peut couvrir une implémentation, un héritage ou une redéfinition (source : [`DECISION_M3.md`](../../project/history/milestones/m3/DECISION_M3.md), 2026-07-23).

## Decision

**Statut : acceptée (2026-07-24).** Origine : jalon M3 (intelligence des relations).

MINOS représente les relations dans un modèle neutre vis-à-vis des fournisseurs, qui conserve leur origine et leur niveau de certitude :

- une relation du fournisseur n'est normalisée que lorsqu'une équivalence explicite existe ;
- une dépendance dérivée par MINOS reste identifiée comme une dérivation explicable ;
- la provenance, la nature, la confiance et les preuves sont conservées ;
- une cible non résolue reste non résolue ;
- une capacité absente, telle qu'un `CALLS` non émis, n'est jamais synthétisée comme un fait certain.

Périmètre : modèle des relations de `minos-domain`, normalisation, dérivation et requêtes. Hors périmètre : règles propres aux tests liés ([DATA-0012](DATA-0012-explainable-related-tests.md)) et relations entre dépôts ([DATA-0019](DATA-0019-cross-repository-identity-and-git-facts.md)).

## Do's and Don'ts

### Do

- Joindre à chaque relation sa provenance, sa nature, sa confiance et ses preuves.
- Marquer comme dérivée toute dépendance calculée par MINOS.
- Rendre « aucun résultat » quand le fournisseur n'émet pas la relation demandée.

### Don't

- Ne pas normaliser une relation du fournisseur sans équivalence explicite.
- Ne pas choisir une cible à la place d'une cible non résolue.
- Ne jamais présenter une capacité absente comme un fait certain.

## Consequences

### Positive

- Les requêtes entrantes et sortantes sont uniformes entre fournisseurs sans masquer leurs limites.
- Un consommateur peut expliquer pourquoi une relation existe et distinguer un fait observé d'une dérivation.

### Negative

- Une même question donne des réponses plus ou moins riches selon le fournisseur.

### Risks

- Un consommateur peut lire une liste d'appels vide comme une absence d'appel. `MinosMcpRelationshipLimitationsTest` (`minos-mcp`) garde les limites jointes aux réponses MCP ; une surface qui ne les publierait plus ferait réexaminer la décision.

## Compliance and Enforcement

### Automated Enforcement

- `Relationship` (`minos-domain`) refuse à la construction une relation dérivée ou heuristique sans confiance ou sans preuve, et une cible absente déclarée résolue. `RelationshipQueryServiceTest` (`minos-engine`) le vérifie.
- `DependencyDerivationServiceTest` (`minos-engine`) : une dépendance dérivée garde ses preuves, et une cible non résolue le reste.
- Aucun contrôle automatique général n'établit qu'une équivalence entre une relation du fournisseur et une relation MINOS est justifiée.

### Manual Enforcement

- Une relation n'est normalisée que sur une équivalence explicite.
- La provenance et la confiance sont conservées, et les cibles non résolues le restent.

## References

- Décision et preuves du jalon : [`DECISION_M3.md`](../../project/history/milestones/m3/DECISION_M3.md) et les [rapports M3](../../project/history/milestones/m3/).
- Décisions liées : [BE-0015](BE-0015-conservative-impact-analysis.md) (impact), [DATA-0009](DATA-0009-normalized-symbol-identity.md) (identité des symboles).
- Vues arc42 : [section 8](../arc42/08-concepts-transverses.md).
