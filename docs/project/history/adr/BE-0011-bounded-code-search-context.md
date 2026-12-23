---
id: BE-0011
title: "Borner explicitement la recherche et le contexte de code"
domain: backend
rules: false
---

# Borner explicitement la recherche et le contexte de code

> **Archivé le 2026-12-23** : Superseded by [ARCH-0016](../../../architecture/adr/ARCH-0016-stable-cli-contract.md) (points 7 à 9), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-07-24
- **Remplacé par** : [ARCH-0016](../../../architecture/adr/ARCH-0016-stable-cli-contract.md), points 7 à 9

## Context

Des humains et des agents interrogent MINOS pour obtenir le code utile à une tâche. Leur contexte a une taille limitée : une réponse doit rester déterministe, compacte et contrôlable par celui qui la demande.

L'alternative est de renvoyer implicitement des fichiers entiers ou des graphes non bornés. Elle est écartée parce que le coût et la taille du contexte deviennent imprévisibles (source : décision du jalon M4).

## Decision

**Statut : acceptée (2026-07-24).** Origine : jalon M4 (recherche et contexte compact).

MINOS sépare la recherche structurée du chargement explicite de source complète :

- les résultats, les profondeurs et les budgets de tokens sont bornés ;
- les troncatures et les limitations sont signalées ;
- les réponses textuelles et JSON restent compactes et déterministes ;
- la recherche privilégie les extraits et les faits pertinents ;
- la lecture d'un fichier complet est une opération explicite distincte ;
- les surfaces CLI, API et MCP conservent ces bornes et ne réimplémentent pas une politique différente.

Périmètre : recherche et contexte de code de `minos-application`, surfaces CLI, API Java et MCP. Hors périmètre : la composition du prompt final d'un modèle de langage, qui revient au consommateur (NEXUS).

## Do's and Don'ts

### Do

- Donner une limite de résultats, de profondeur et de tokens à toute nouvelle requête.
- Signaler dans la réponse ce qui a été tronqué ou limité.
- Offrir la lecture d'un fichier complet par une commande ou un appel séparé.
- Réutiliser les bornes communes dans chaque surface.

### Don't

- Ne pas renvoyer implicitement un fichier entier ou un graphe non borné.
- Ne pas définir dans une surface une politique de bornes différente.

## Consequences

### Positive

- Un consommateur peut budgéter son contexte et ne reçoit pas de réponse volumineuse sans l'avoir demandée.

### Negative

- Une réponse bornée peut omettre un élément utile : le consommateur doit lire les troncatures et relancer une requête plus ciblée.

### Risks

- Le budget de tokens repose sur une estimation tirée de la taille en UTF-8, pas sur le tokenizer d'un modèle. Un écart important avec un modèle cible imposerait de revoir l'estimation, pas le principe des bornes.

## Compliance and Enforcement

### Automated Enforcement

- `CodeSearchCriteria` (`minos-application`) refuse à la construction une profondeur, un nombre d'éléments ou un budget de tokens hors limites.
- `CodeSearchServiceTest` (`minos-application`), par `./mvnw -pl minos-application -am test` : bornes et troncatures de la recherche.

### Manual Enforcement

- Toute nouvelle requête ou surface est bornée, signale ses troncatures et réutilise la politique commune.

## References

- Décision et preuves du jalon : [`DECISION_M4.md`](../milestones/m4/DECISION_M4.md), [`CODE_SEARCH.md`](../milestones/m4/CODE_SEARCH.md), [`SOURCE_CONTEXT.md`](../milestones/m4/SOURCE_CONTEXT.md), [`TOKEN_POLICY_AND_BENCHMARK.md`](../milestones/m4/TOKEN_POLICY_AND_BENCHMARK.md).
- Décisions liées : [ARCH-0016](../../../architecture/adr/ARCH-0016-stable-cli-contract.md) (contrat CLI), [ARCH-0017](../../../architecture/adr/ARCH-0017-mcp-stdio-read-only.md) (MCP en lecture seule).
