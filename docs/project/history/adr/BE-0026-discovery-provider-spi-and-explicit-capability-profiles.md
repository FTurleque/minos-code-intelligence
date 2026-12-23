---
id: BE-0026
title: "Brancher la découverte et les providers par SPI, avec un niveau explicite pour chaque capacité"
domain: backend
rules: false
---

# Brancher la découverte et les providers par SPI, avec un niveau explicite pour chaque capacité

> **Archivé le 2026-12-23** : Superseded by [ARCH-0064](../../../architecture/adr/ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) (points 3, 4, 9, 14 et 15), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-07-26
- **Remplacé par** : [ARCH-0064](../../../architecture/adr/ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md), points 3, 4, 9, 14 et 15

## Context

MINOS doit accepter un nouveau langage, un nouveau système de build ou un nouveau provider, l'outil externe qui produit un index, sans que son cœur les connaisse. Deux catalogues s'y opposaient à l'origine. La découverte de projet codait en dur les marqueurs Maven et npm et les racines Java et TypeScript. Le catalogue SCIP construisait directement ses providers. Ajouter Gradle, Kotlin ou Python revenait à accumuler des branches dans des classes centrales.

Un second défaut touchait l'honnêteté du produit. L'ensemble `IndexerCapability` disait seulement si un provider avait une capacité. Il ne distinguait pas une capacité pleinement qualifiée d'une capacité partielle, expérimentale ou absente.

### Critères de décision

1. Aucune capacité n'est supposée : chacune est déclarée avec son niveau. Ce critère prime.
2. Un nouveau langage, système de build ou provider ne modifie ni l'orchestrateur ni le domaine.
3. Les surfaces publiques restent stables.

### Alternatives

Situations que la décision du jalon M17 écarte (juillet 2026) :

- **Continuer d'ajouter des branches dans les classes centrales** — écarté : chaque écosystème ajouterait ses cas particuliers au cœur.
- **Garder un simple ensemble de capacités, sans niveau** — écarté : une capacité partielle ou expérimentale passerait pour acquise.
- **Élargir le catalogue des outils MCP pour transporter les diagnostics de provider** — écarté : les réponses des outils existants peuvent les porter.

## Decision

**Statut : acceptée (2026-07-26).** Origine : jalon M17 (plateforme de découverte et de providers).

La découverte et les providers se branchent par des SPI, c'est-à-dire des interfaces que des extensions implémentent.

1. **Découverte par extensions composables.** `ProjectDiscoveryService` orchestre quatre SPI : `ProjectDetector`, `BuildSystemDetector`, `SourceRootDetector` et `LanguageDetector`. Les conventions intégrées vivent dans `DefaultDiscoveryPlugins`. L'orchestrateur central ne contient aucun nom de fichier, de langage ou de système de build.
2. **SPI de provider.** Un provider est un `IndexerProvider` qui expose son `IndexerDescriptor` négociable et son `ProviderCapabilityProfile` exhaustif. `IndexerProviderRegistry` est le catalogue d'extensions ; `IndexerRegistry` reste le moteur neutre de négociation, dérivé des descripteurs.
3. **Niveau obligatoire par capacité.** Chaque valeur de `IndexerCapability` reçoit un niveau : `FULL`, `PARTIAL`, `EXPERIMENTAL` ou `UNSUPPORTED`. Une entrée absente est invalide. Une capacité ne se déduit donc jamais de la présence d'un provider ni de sa capacité à démarrer.
4. **Installation composée.** Les installations restent derrière `ProviderRuntimeManager`. `CompositeProviderRuntimeManager` route les opérations vers des extensions autonomes et refuse les identifiants dupliqués. Les commandes CLI, dont `doctor` et `index`, n'ajoutent pas de `switch` par provider.
5. **Limites exposées.** Un service applicatif commun fournit les profils, niveaux, limitations et diagnostics d'exécution. Ils sont exposés par :
   - le CLI : `minos providers` ;
   - l'API Java : `ProviderPlatformApi`, séparée de `MinosApi` v1 ;
   - MCP : un enrichissement en lecture seule des diagnostics de projet et d'index existants. Le catalogue MCP n'est pas élargi uniquement pour les transporter.

Périmètre : découverte et contrats de provider de `minos-engine`, composition des installations de `minos-runtime-local`, surfaces qui publient les profils. Hors périmètre : la qualification et la livraison de chaque provider ([BE-0065](../../../architecture/adr/BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md)).

## Do's and Don'ts

### Do

- Brancher la découverte par `ProjectDetector`, `BuildSystemDetector`, `SourceRootDetector` et `LanguageDetector`.
- Placer les conventions intégrées dans `DefaultDiscoveryPlugins`.
- Attribuer un niveau à chaque valeur de `IndexerCapability`.
- Router les installations par `CompositeProviderRuntimeManager`.
- Passer le conformance kit et une qualification sur le HEAD exact avant de déclarer un provider qualifié.

### Don't

- Ne pas mettre de nom de fichier, de langage ou de système de build dans l'orchestrateur central.
- Ne pas déduire une capacité de la présence d'un provider ou de sa capacité à démarrer.
- Ne pas présenter une capacité de l'outil amont comme une capacité MINOS qualifiée.
- Ne pas ajouter de `switch` par provider dans les commandes CLI.
- Ne pas élargir le catalogue MCP uniquement pour transporter les diagnostics.

## Consequences

### Positive

- Un nouveau langage ou système de build se branche par SPI, et un nouveau provider ne modifie pas le domaine.
- Les capacités non prouvées restent visibles comme `PARTIAL`, `EXPERIMENTAL` ou `UNSUPPORTED`.
- Un système de build peut être découvert avant qu'un runtime soit qualifié pour lui, comme Gradle.
- Les providers Java et TypeScript se négocient par le même moteur que les autres.
- Un runtime supplémentaire s'installe sous `MINOS_HOME/tools`, sans installation globale.

### Negative

- Chaque provider doit tenir un profil exhaustif, y compris pour les capacités qu'il n'a pas.
- La découverte repose sur des conventions observables, pas sur l'exécution des builds : un projet qui s'en écarte demande un nouveau plugin.

### Risks

- Un SPI ne garantit pas qu'un provider tiers est sûr ou correct. Le conformance kit et une qualification sur le HEAD exact restent obligatoires.
- Un profil devient faux quand la version de son provider change : il se réévalue à chaque changement de version.

### Réversibilité

Les SPI de découverte sont internes à `minos-engine` et se changent sans migration de données. Les niveaux de capacité sont publiés par le CLI, l'API Java et MCP : les retirer romprait ces contrats.

## Compliance and Enforcement

### Automated Enforcement

- `ProviderConformanceKitTest` (`minos-engine`) : refus de toute capacité implicite, profil exhaustif et déterministe, refus des descripteurs dupliqués.
- `ProjectDiscoveryServiceTest` (`minos-engine`) : un nouveau plugin de découverte ne modifie pas l'orchestrateur central.
- `ProviderPlatformApiContractTest` (`minos-api`) : version, signatures et composants de `ProviderPlatformApi` v1, sans type interne exposé.
- `CompositeProviderRuntimeManagerTest` (`minos-runtime-local`) : routage sans branche centrale par provider, refus des extensions dupliquées.

Ces tests sont lancés par `mvnw verify`.

### Manual Enforcement

- Un langage, un système de build ou un provider nouveau se branche par SPI et déclare un profil exhaustif.

### Écarts constatés

- Relevé le 2026-10-23 : `IndexerProviderRegistry`, catalogue d'extensions du point 2, n'existe pas dans le code. Elle n'avait aucun appelant de production, et aucune extension tierce de provider n'est prise en charge. La négociation passe par `IndexerRegistry` (`minos-engine/src/main/java/com/minos/orchestration/IndexerRegistry.java:23`). Un catalogue d'extensions reviendrait par une nouvelle décision.

## References

- Exécution du jalon : [`M17_EXECUTION.md`](../../roadmap/M17_EXECUTION.md).
- Changement OpenSpec : `openspec/changes/archive/2026-10-22-retirer-les-services-sans-appelant-de-production/` (retrait d'`IndexerProviderRegistry`).
- Preuve du jalon et évolutions du code : [fiche BE-0026](mise-en-oeuvre/BE-0026.md).
- Décisions liées : [ARCH-0008](ARCH-0008-negocier-indexeurs-par-capacites-explicites.md) (négociation par capacités), [ARCH-0064](../../../architecture/adr/ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) (cœur agnostique), [BE-0065](../../../architecture/adr/BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md) (providers SCIP).
