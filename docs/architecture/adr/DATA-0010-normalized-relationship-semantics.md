---
id: DATA-0010
title: "Ne jamais présenter une déduction comme un fait : symboles, relations, tests liés et impact"
domain: data
rules: false
---

# Ne jamais présenter une déduction comme un fait : symboles, relations, tests liés et impact

## Context

MINOS répond à des questions comme « qui appelle cette méthode ? », « quels tests concernent ce code ? » ou « que risque de toucher cette modification ? ». Ses réponses partent de ce que publient les indexeurs, dont la précision varie selon le langage et le fournisseur, et de ce que MINOS en déduit.

Les indexeurs ont des lacunes, et un même mot n'a pas toujours le même sens de l'un à l'autre. Les jalons M2 et M3 en donnent trois cas (sources : [`DECISION_M2.md`](../../project/history/milestones/m2/DECISION_M2.md) et [`DECISION_M3.md`](../../project/history/milestones/m3/DECISION_M3.md), 2026-07-23) :

- `scip-typescript 0.4.0` publie deux déclarations surchargées et leur implémentation sous un seul identifiant ;
- il n'émet aucun `CALLS` dans les index qualifiés ;
- l'indicateur SCIP `is_implementation` peut couvrir une implémentation, un héritage ou une redéfinition.

Une identité peut être utilisable sans être **canonique**, c'est-à-dire valable pour tous les fournisseurs. Et un graphe statique ne prouve pas tous les comportements à l'exécution : le dispatch dynamique, la réflexion, la configuration et les chargements externes peuvent lui échapper.

### Critères de décision

1. Un consommateur distingue toujours un fait observé d'une déduction. Ce critère prime.
2. Chaque réponse s'explique : on sait d'où elle vient et pourquoi elle est là.
3. Les requêtes restent uniformes entre fournisseurs, sans masquer leurs limites.

### Alternatives

Écartées en juillet 2026 par les décisions des jalons M2, M3, M5 et M8 :

- **Compléter ce que le fournisseur ne dit pas** (nom qualifié, type de symbole, surcharge) — l'information produite ressemblerait à un fait sans en être un.
- **Interpréter une relation manquante** : lire un appel dans une simple référence, ou un héritage dans une implémentation — cela fabriquerait de faux faits.
- **Rendre une simple liste de tests liés**, sans dire d'où vient chaque lien — une heuristique y deviendrait silencieusement un fait certain.
- **Présenter l'impact comme la liste complète des éléments touchés** — une absence de chemin dans le graphe ne prouve pas une absence d'impact.

## Decision

**Statut : acceptée (2026-07-24).** Origine : jalon M3 (intelligence des relations). Réunit aussi DATA-0009 (jalon M2), DATA-0012 (jalon M5) et BE-0015 (jalon M8), acceptées à la même date.

MINOS qualifie ses identités de symboles, ses relations, ses tests liés et ses impacts sans présenter une déduction comme un fait. Ce qui manque reste visible comme manquant.

1. **Identité des symboles.** MINOS conserve une identité normalisée, indépendante du fournisseur, et en qualifie la qualité :
   - `CANONICAL` seulement quand une identité canonique est réellement démontrée ;
   - les symboles du projet peuvent utiliser `STRUCTURAL_FALLBACK`, une identité de repli construite sur la structure du code ;
   - les symboles externes peuvent utiliser `PROVIDER_SCOPED_FALLBACK`, une identité de repli valable pour un seul fournisseur.

   Aucun `qualifiedName`, type de symbole (`kind`), surcharge ou symbole externe n'est inventé pour compenser une lacune du fournisseur. Les non-résolutions restent explicites et persistables.
2. **Relations.** MINOS les représente dans un modèle neutre vis-à-vis des fournisseurs :
   - une relation du fournisseur n'est normalisée que lorsqu'une équivalence explicite existe ;
   - une dépendance calculée par MINOS reste identifiée comme une dérivation explicable ;
   - la provenance, la nature, la confiance et les preuves sont conservées ;
   - une cible non résolue reste non résolue ;
   - une capacité absente, telle qu'un `CALLS` non émis, n'est jamais synthétisée comme un fait certain.
3. **Tests liés.** Un test lié est une relation `RELATED_TEST`, c'est-à-dire une dérivation explicable :
   - chaque résultat conserve son score, ses raisons et ses preuves ;
   - les signaux de référence ou d'appel restent distinguables des heuristiques ;
   - une convention de nommage ou une proximité n'est jamais promue en certitude ;
   - ces dérivations sont persistables et interrogeables comme les autres faits enrichis.
4. **Impact.** L'analyse d'impact est déterministe, bornée et explicable. Elle se présente toujours comme une **estimation potentielle** fondée sur le graphe disponible :
   - chaque impact, direct ou indirect, porte le chemin qui l'explique ;
   - la profondeur et le nombre de résultats sont bornés, et les cycles sont gérés explicitement ;
   - les tests potentiellement impactés peuvent être dérivés ;
   - les limites liées à l'exécution accompagnent le résultat, qui n'est jamais présenté comme une preuve d'exhaustivité à l'exécution.

Périmètre : modèle des symboles et des relations de `minos-domain`, normalisation par les fournisseurs, snapshots, dérivation et requête des relations et des tests liés (`minos-engine`), analyse d'impact (`minos-application`) et surfaces qui publient ces résultats. Hors périmètre : l'identité des projets ([DATA-0007](DATA-0007-attribuer-identites-projet-workspace-dans-registre-local.md)), les relations entre dépôts ([DATA-0019](DATA-0019-cross-repository-identity-and-git-facts.md)), les observations d'exécution ([DATA-0034](DATA-0034-partial-runtime-observations-with-explicit-static-correlation.md)) et la mesure de la couverture, qu'un test lié ne prouve pas.

## Do's and Don'ts

### Do

- Donner une qualité à chaque identité de symbole, et une identité de repli dès que la canonicité n'est pas démontrée.
- Joindre à chaque relation sa provenance, sa nature, sa confiance et ses preuves, et marquer comme dérivée toute dépendance calculée par MINOS.
- Persister un symbole ou une cible non résolus comme tels.
- Rendre « aucun résultat » quand le fournisseur n'émet pas la relation demandée.
- Persister les tests liés dans le snapshot, à côté des autres relations.
- Rendre le score, les raisons et les preuves avec chaque test lié, et le chemin explicatif avec chaque impact.
- Borner la profondeur et le nombre de résultats d'un impact, et exposer ses limites liées à l'exécution.

### Don't

- Ne pas marquer `CANONICAL` une identité sans démonstration, ni remplir une donnée de symbole que le fournisseur ne donne pas.
- Ne pas normaliser une relation du fournisseur sans équivalence explicite.
- Ne pas choisir une cible à la place d'une cible non résolue.
- Ne jamais présenter comme certain un lien fondé sur le nommage ou la proximité, ni une capacité absente comme un fait.
- Ne pas confondre absence de chemin statique et absence d'impact réel.

## Consequences

### Positive

- Les requêtes sont uniformes entre fournisseurs sans masquer leurs limites, et les snapshots restent stables.
- Un consommateur sait pourquoi une relation, un test ou un impact est proposé, et quelle confiance lui accorder.
- L'analyse d'impact réutilise les relations et les tests liés sans prétendre à une couverture exhaustive à l'exécution.

### Negative

- Une même question donne des réponses plus ou moins riches selon le fournisseur, et ses lacunes restent visibles.
- Un consommateur doit tenir compte de la qualité d'identité quand il compare ou corrèle des symboles.
- Un test sans référence, sans appel et sans nom parlant n'est pas trouvé ; un impact qui passe par un comportement dynamique non observé n'apparaît pas.

### Risks

- Un consommateur peut lire une liste vide comme « aucun appel » ou « aucun impact », et une liste de tests liés comme une preuve de couverture. Les limites, les raisons et le score joints aux réponses réduisent ce risque ; une surface qui ne les publierait plus ferait réexaminer la décision.
- Un consommateur peut comparer deux identités de repli de fournisseurs différents comme si elles étaient canoniques. La qualité jointe à l'identité réduit ce risque ; un fournisseur qui démontre des identités canoniques conduit à réexaminer l'usage de `CANONICAL`.

### Réversibilité

La provenance, la confiance et la qualité d'identité sont persistées dans les snapshots et publiées par les surfaces. Les retirer romprait des contrats publics.

## Compliance and Enforcement

### Automated Enforcement

Tests lancés par `./mvnw verify` :

- `ScipSymbolNormalizerTest` (`minos-provider-scip`) : qualité d'identité des symboles du projet et des symboles externes, stabilité de l'identité, refus d'inventer un nom ou un langage. Il ne couvre que la normalisation SCIP.
- `Relationship` (`minos-domain`) refuse à la construction une relation dérivée ou heuristique sans confiance ou sans preuve, et une cible absente déclarée résolue. `RelationshipQueryServiceTest` (`minos-engine`) le vérifie.
- `DependencyDerivationServiceTest` (`minos-engine`) : une dépendance dérivée garde ses preuves, et une cible non résolue le reste.
- `MinosMcpRelationshipLimitationsTest` (`minos-mcp`) : les limites restent jointes aux réponses MCP.
- `RelatedTestDerivationServiceTest` et `RelatedTestHeuristicsTest` (`minos-engine`) : score, raisons et preuves ; un lien fondé sur le seul nommage reste heuristique ; conventions de nommage et chemins de test reconnus.
- `ImpactAnalysisRequest` (`minos-application`) refuse à la construction une profondeur hors de 1 à 32. `ImpactAnalysisServiceTest` (`minos-application`) : chemins, profondeur et cycles.

Aucun contrôle automatique général n'établit qu'une équivalence entre une relation du fournisseur et une relation MINOS est justifiée.

### Manual Enforcement

- Aucune identité n'est marquée `CANONICAL` sans démonstration, et aucune donnée de symbole n'est inventée.
- Une relation n'est normalisée que sur une équivalence explicite ; la provenance et la confiance sont conservées.
- Aucune formulation publique ne présente une heuristique comme certaine ni ne promet l'exhaustivité.

## References

- Vues : [section 8 d'arc42](../arc42/08-concepts-transverses.md), [`tests-lies-et-impact.md`](../diagrams/capacites/tests-lies-et-impact.md).
- Décisions et preuves des jalons : [M2](../../project/history/milestones/m2/), [M3](../../project/history/milestones/m3/), [M5](../../project/history/milestones/m5/) (dont [`RELATED_TEST_DERIVATION.md`](../../project/history/milestones/m5/RELATED_TEST_DERIVATION.md) : signaux, poids et calcul du score), [`DECISION_M8.md`](../../project/history/milestones/m8/DECISION_M8.md), [`IMPACT_ANALYSIS.md`](../../project/history/milestones/m8/IMPACT_ANALYSIS.md).
- Modèle d'origine : [`MODELE_DOMAINE.md`](../../project/history/milestones/m0/MODELE_DOMAINE.md) (section `identityQuality`).
- Remplace : [DATA-0009](../../project/history/adr/DATA-0009-normalized-symbol-identity.md) (point 1), [DATA-0012](../../project/history/adr/DATA-0012-explainable-related-tests.md) (point 3), [BE-0015](../../project/history/adr/BE-0015-conservative-impact-analysis.md) (point 4).
