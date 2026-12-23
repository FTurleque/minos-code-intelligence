---
id: BE-0029
title: "Garder la couche sémantique optionnelle, reconstruisible et distincte des faits structurés"
domain: backend
rules: false
---

# Garder la couche sémantique optionnelle, reconstruisible et distincte des faits structurés

> **Archivé le 2026-12-23** : Superseded by [BE-0031](../../../architecture/adr/BE-0031-local-learned-semantic-retrieval-with-measurement-gated-ann.md) (points 3, 5 et 10 à 18), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-07-27
- **Remplacé par** : [BE-0031](../../../architecture/adr/BE-0031-local-learned-semantic-retrieval-with-measurement-gated-ann.md), points 3, 5 et 10 à 18

## Context

MINOS connaît le code par des faits structurés : identités de symboles, relations, graphes, provenance et preuves. Une recherche sémantique compare des *embeddings*, des vecteurs qui résument le sens d'un texte. Elle retrouve mieux un code décrit par une formulation conceptuelle, mais la proximité de deux vecteurs ne prouve ni une relation de code, ni un flux d'exécution, ni une dépendance.

MINOS est par ailleurs local-first : il fonctionne sur le poste, sans envoyer le code ailleurs.

### Critères de décision

1. Un résultat sémantique n'est jamais confondu avec un fait. Ce critère prime.
2. MINOS reste pleinement utilisable sans embeddings, sans réseau et sans coût imposé.
3. L'index vectoriel se supprime et se reconstruit sans perte de connaissance.
4. Un modèle d'embeddings se remplace sans modifier les services de recherche.

### Alternatives

Étudiées au jalon M20 (2026-07-27) :

- **Intégrer directement un service cloud d'embeddings** — écarté : la capacité deviendrait obligatoire, introduirait des coûts et déplacerait une partie de la confidentialité hors du modèle local-first.
- **Commencer par un index vectoriel approché (ANN, *approximate nearest neighbours*)** — écarté : c'est une structure plus complexe, qui ne se justifie que par des mesures d'échelle. Le backend initial parcourt tous les vecteurs. La suite est réglée par [BE-0031](../../../architecture/adr/BE-0031-local-learned-semantic-retrieval-with-measurement-gated-ann.md).

## Decision

**Statut : acceptée (2026-07-27).** Origine : jalon M20 (recherche sémantique et hybride).

1. **La couche sémantique est optionnelle.** `MinosApplication.open(...)` démarre sans provider d'embeddings. Un provider se configure explicitement.
2. **Les embeddings sont derrière `EmbeddingProvider`.** Le contrat expose l'identité du provider, le modèle et les dimensions. Aucune API métier ne dépend d'un SDK cloud.
3. **L'index vectoriel est reconstruisible.** Il est aligné sur un snapshot actif, stocke le provider, le modèle et les dimensions, et peut être supprimé puis reconstruit depuis les faits de MINOS. Un changement de modèle force une reconstruction sûre.
4. **Les documents possèdent une `stableKey` indépendante du snapshot.** La somme de contrôle du contenu permet de réutiliser les vecteurs inchangés et de recalculer seulement ceux des unités modifiées.
5. **Un score vectoriel est `HEURISTIC`.** Il peut participer au rappel et au classement. Il n'est jamais promu en relation, en preuve structurelle ou en vérité d'exécution.
6. **Le classement hybride conserve ses signaux.** Les signaux lexical et de graphe sont des dérivations structurées ; le signal sémantique reste heuristique. Leur combinaison est exposée comme une décision de classement, pas comme un fait de code.
7. **Le contexte hybride est borné avant retour.** Le nombre de documents, les tokens globaux et les tokens par document sont limités explicitement.
8. **Le MCP reste en lecture seule.** Les outils sémantiques et hybrides consultent l'état, la recherche et le contexte ; ils ne déclenchent pas silencieusement la construction d'un index.
9. **NEXUS garde sa responsabilité globale.** MINOS peut exporter des candidats locaux au code et leurs signaux. NEXUS reste propriétaire du classement multi-source, de la sélection finale et du budget de contexte global.

`LocalHashEmbeddingProvider` est l'implémentation locale de référence. Il est déterministe et sans réseau, et sert à prouver le contrat, le stockage, l'invalidation et les surfaces. Il n'est pas activé par défaut et **n'est pas présenté comme un modèle de langage**. Un véritable modèle local peut le remplacer sans modifier les services de recherche.

Périmètre : services sémantiques et hybrides de `minos-application`, index vectoriels de `minos-storage`, surfaces API et MCP. Hors périmètre : le choix d'un modèle appris et du format de l'index ([BE-0031](../../../architecture/adr/BE-0031-local-learned-semantic-retrieval-with-measurement-gated-ann.md)).

## Do's and Don'ts

### Do

- Tester l'ouverture de l'application et la recherche hybride sans aucun provider configuré.
- Ajouter un modèle en implémentant `EmbeddingProvider`, avec son identité, son modèle et ses dimensions.
- Rattacher tout index vectoriel à un snapshot actif, et le reconstruire quand le modèle change.
- Borner documents, tokens globaux et tokens par document avant de rendre un contexte hybride.

### Don't

- Ne jamais promouvoir un score vectoriel en relation, en preuve structurelle ou en vérité d'exécution.
- Ne pas faire dépendre une API métier d'un SDK cloud.
- Ne pas déclencher la construction d'un index depuis un outil MCP.
- Ne pas activer `LocalHashEmbeddingProvider` par défaut ni le présenter comme un modèle de langage.

## Consequences

### Positive

- MINOS reste pleinement utilisable sans embeddings, et les snapshots structurés restent la source d'autorité.
- Le coût d'une reconstruction et la taille de l'index sont mesurables.
- Le backend vectoriel peut évoluer sur mesure sans modifier le contrat sémantique.
- La recherche sémantique n'augmente pas artificiellement la certitude des autres analyses.

### Negative

- L'utilisateur qui veut la recherche sémantique doit configurer lui-même un provider.
- Un changement de modèle impose de recalculer tous les vecteurs.
- Le parcours de tous les vecteurs coûte un temps proportionnel à leur nombre.

### Risks

- Le provider de hachage local ne prouve pas la qualité d'un vrai modèle d'embeddings. Les métriques de qualification contrôlent surtout les invariants de recherche et de classement, et la capacité à mesurer un gain.
- Un consommateur peut lire un score élevé comme une dépendance. La nature `HEURISTIC` jointe à chaque résultat réduit ce risque ; la retirer d'une surface impose de réexaminer la décision.

### Réversibilité

Retirer la couche sémantique consiste à supprimer les index vectoriels et la configuration du provider. Aucun fait structuré n'est perdu, puisque l'index se dérive des snapshots. Les surfaces publiques sémantiques, elles, sont versionnées et ne se retirent pas sans rupture de contrat.

## Compliance and Enforcement

### Automated Enforcement

- `SemanticCodeIntelligenceApiContractTest` (`minos-api`), par `./mvnw verify` : la capacité sémantique est désactivée par défaut et le contexte hybride est borné.

### Manual Enforcement

- Un résultat sémantique reste `HEURISTIC`, et aucun outil MCP ne construit d'index.

## References

- Jalon : [`M20_EXECUTION.md`](../../roadmap/M20_EXECUTION.md). Le harnais `scripts/history/m20/run-final.ps1` est archivé ; aucun workflow ne le lance.
- Vues arc42 : [section 4](../../../architecture/arc42/04-strategie-solution.md), [section 8](../../../architecture/arc42/08-concepts-transverses.md) ; [recherche sémantique](../../../architecture/diagrams/capacites/recherche-semantique.md).
- Développeur : [`semantic-hybrid-intelligence.md`](../../../developer/semantic-hybrid-intelligence.md).
- Décisions liées : [ARCH-0017](../../../architecture/adr/ARCH-0017-mcp-stdio-read-only.md) (MCP en lecture seule), [ARCH-0020](../../../architecture/adr/ARCH-0020-minos-nexus-json-boundary.md) (frontière avec NEXUS), [BE-0031](../../../architecture/adr/BE-0031-local-learned-semantic-retrieval-with-measurement-gated-ann.md) (modèle appris local).
