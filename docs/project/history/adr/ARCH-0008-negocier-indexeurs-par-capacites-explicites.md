---
id: ARCH-0008
title: "Négocier les indexeurs par capacités explicites"
domain: architecture
rules: false
---

# Négocier les indexeurs par capacités explicites

> **Archivé le 2026-12-23** : Superseded by [ARCH-0064](../../../architecture/adr/ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) (points 9 à 13), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-07-22
- **Remplacé par** : [ARCH-0064](../../../architecture/adr/ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md), points 9 à 13

## Context

MINOS s'appuie sur des indexeurs, un ou plusieurs par langage, pour relever les symboles et les références d'un projet. Un indexeur SCIP produit un index dans le format d'échange SCIP. Partager ce format ne suffit pas à rendre deux indexeurs équivalents.

Les expériences du jalon M0 l'ont montré sur deux d'entre eux :

- `scip-java 0.13.1` est qualifié sur Maven multi-module et ne publie aucun index final quand la compilation échoue ;
- `scip-typescript 0.4.0` produit un index exploitable malgré certaines erreurs TypeScript, mais ses natures de symboles, ses surcharges et ses relations structurelles ont d'autres limites.

MINOS doit donc savoir, avant de lancer un indexeur, ce que celui-ci sait réellement faire sur le projet.

### Critères de décision

1. MINOS n'annonce aucune garantie que les mesures ne démontrent pas. Ce critère prime.
2. Un choix ou un refus d'indexeur s'explique et se reproduit.
3. Un nouvel indexeur s'ajoute sans modifier la découverte des projets.

### Alternatives

- **Choisir l'indexeur d'après le langage ou son nom** — écarté : ce choix masque les différences de comportement et conduit à inventer des garanties. Étudié en juillet 2026 (texte d'origine de cet ADR, preuves du jalon M0).
- **Choisir un seul indexeur pour tout le projet** — écarté : un projet multi-langages demanderait un fournisseur global artificiel. Analyse du 2026-12-22.

## Decision

**Statut : acceptée (2026-07-22).** Origine : jalon M1 (négociation des indexeurs), à partir des preuves du jalon M0.

1. Chaque indexeur est décrit par un `IndexerDescriptor` indépendant de son API native.
2. Le descripteur expose la version, les langages, les systèmes de build qualifiés, les capacités positives, le niveau de qualification, la priorité et les limitations.
3. Une capacité signifie seulement « scénario observé et qualifié », jamais « résultat sémantiquement complet ».
4. `IndexerRegistry` sélectionne un indexeur séparément pour chaque langage détecté.
5. La sélection exige explicitement les capacités demandées par l'appelant.
6. Les indexeurs expérimentaux sont exclus par défaut.
7. Les rejets restent observables : build non qualifié, capacité absente, fournisseur expérimental ou priorité inférieure.
8. L'ordre de sélection est déterministe : priorité décroissante, puis identifiant.
9. La négociation ne lance aucun processus fournisseur. L'exécution et son cycle de vie relèvent de l'indexation, qui n'exécute qu'un plan déjà négocié et observable.
10. Les connaissances propres à SCIP (format, lecture de l'artefact, normalisation, catalogue des indexeurs) restent dans `adapter.scip` et sont adaptées vers les contrats du package `orchestration`. Seul le port du cas d'usage `import-scip` y nomme le format qu'il importe : `ScipArtifactImporter`, avec sa requête `ScipSymbolSnapshotRequest` et son rapport `ScipSymbolSnapshotReport`. Ces deux types sont des données pures, sans type Protobuf ni détail du format ([ARCH-0064](../../../architecture/adr/ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md), [ARCH-0068](../../../architecture/adr/ARCH-0068-modules-dependances-et-propriete-des-packages.md)).

Périmètre : package `orchestration` de `minos-engine` et catalogue SCIP de `minos-provider-scip`. Hors périmètre : l'exécution des indexeurs et la liste des indexeurs livrés ([BE-0065](../../../architecture/adr/BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md)).

## Do's and Don'ts

### Do

- Déclarer un nouvel indexeur par son `IndexerDescriptor`, limitations comprises.
- Demander les capacités dont l'appel a besoin et traiter le cas « non couvert ».
- Donner un motif à chaque candidat écarté.

### Don't

- Ne pas présenter une capacité comme un résultat sémantiquement complet.
- Ne pas sélectionner un indexeur expérimental sans autorisation explicite de l'appelant.
- Ne lancer aucun processus fournisseur pendant la négociation.
- Ne pas sortir de `adapter.scip` une connaissance propre à SCIP, ni ajouter à `orchestration` un autre type nommé d'après SCIP que ceux du point 10.

## Consequences

### Positive

- Un projet multi-langages sélectionne plusieurs indexeurs.
- Un appelant qui demande une capacité forte obtient « non couvert » plutôt qu'un faux succès.
- Un nouveau fournisseur s'ajoute sans modifier le domaine de découverte.
- Les limites des fournisseurs deviennent des données de sélection et de diagnostic.

### Negative

- Chaque indexeur demande une qualification et un descripteur tenus à la main avant d'être sélectionnable par défaut.
- Un projet reste non couvert quand son système de build n'est pas qualifié, même si l'indexeur saurait peut-être le traiter.

### Risks

- Un descripteur peut annoncer une capacité que la version livrée n'a plus. Une montée de version d'un indexeur impose de revoir ses capacités et ses limitations.

### Réversibilité

Le registre et les descripteurs ne sont pas une donnée persistée. Revenir à un choix par langage supprimerait les motifs de rejet et l'exigence de capacités sur lesquels les appelants s'appuient. Un ADR qui remplace celui-ci est nécessaire.

## Compliance and Enforcement

### Automated Enforcement

- `IndexerRegistryTest` (`minos-engine`), par `./mvnw -pl minos-engine -am test` : identifiant unique, sélection déterministe, motifs de rejet et exclusion des indexeurs expérimentaux.
- `ScipIndexerCatalogTest` (`minos-provider-scip`) : sélection réelle sur les fixtures Maven et TypeScript, et différence entre Java et TypeScript quand le build échoue.
- `scripts/architecture/check-module-boundaries.py` (job `invariants`), règle A2 : `minos-engine` ne dépend pas de `minos-provider-scip`.

### Manual Enforcement

- Les rejets restent observables, aucun type SCIP hors du port d'import du point 10 n'entre dans `orchestration` et la négociation ne lance aucun processus.

## References

- Vues : [section 4 d'arc42](../../../architecture/arc42/04-strategie-solution.md) ; capacité [`decouverte-et-negociation`](../../../architecture/diagrams/capacites/decouverte-et-negociation.md).
- Contrats du jalon : [`INDEXER_NEGOTIATION.md`](../milestones/m1/INDEXER_NEGOTIATION.md) ; preuves des indexeurs : [`INDEXEURS_CAPACITES.md`](../milestones/m0/INDEXEURS_CAPACITES.md).
- Catalogue d'origine et validation du jalon : [fiche ARCH-0008](mise-en-oeuvre/ARCH-0008.md).
- Décisions liées : [ARCH-0064](../../../architecture/adr/ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md) (cœur agnostique de l'indexeur), [BE-0026](BE-0026-discovery-provider-spi-and-explicit-capability-profiles.md) (profils de capacités).
