---
id: ARCH-0064
title: "Cœur agnostique du langage et de l'indexeur, SCIP protocole privilégié"
domain: architecture
rules: false
---

# Cœur agnostique du langage et de l'indexeur, SCIP protocole privilégié

## Context

MINOS répond à des questions sur du code écrit dans plusieurs langages. Pour cela, il lui faut des faits précis sur les symboles : définitions, références, implémentations, relations. Ces faits viennent d'indexeurs, des outils qui lisent le code d'un langage.

Le cahier des charges pose deux exigences : MINOS ne dépend d'aucun langage analysé et d'aucun indexeur. Aucun parser, compilateur, serveur de langage ou moteur d'analyse ne couvre à lui seul tous les langages et toutes les capacités attendues. Réécrire pour chaque langage un analyseur et un résolveur de symboles prendrait une part très importante du projet avant de produire la valeur propre à MINOS.

SCIP est un protocole d'échange d'index de code, fondé sur Protobuf et indépendant du langage. Des indexeurs SCIP existent pour plusieurs familles de langages. Accepter le protocole ne rend pas tous ces indexeurs équivalents ni assez précis.

### Critères de décision

1. Ajouter un langage ou changer d'indexeur ne modifie ni les services métier ni les contrats publics. Ce critère prime.
2. MINOS ne présente jamais comme acquise une capacité absente ou non qualifiée.
3. MINOS réutilise les indexeurs existants plutôt que d'en réécrire.

### Alternatives

Rejetées le 2026-07-22 ([ADR 0001](../../project/history/adr/0001-language-and-indexer-agnostic-core.md)) :

- **Un framework de parsing unique pour tous les langages** — la qualité du parsing, de la résolution sémantique et de l'écosystème varie trop d'un langage à l'autre.
- **SCIP comme modèle de domaine interne obligatoire** — SCIP est un protocole d'interopérabilité, pas la définition du domaine de MINOS.
- **Les schémas de Glean comme modèle de domaine** — le domaine et les contrats publics seraient liés à un backend particulier.
- **Une liste fermée de langages supportés dans le cœur** — les langages supportés dépendent des fournisseurs disponibles et de leurs capacités, pas d'une constante du domaine.

## Decision

**Statut : acceptée (2026-10-23).** Origine : décision du propriétaire du 2026-10-23, qui réunit les décisions 0001 et 0002 du 2026-07-22.

Le cœur ne connaît que des modèles et des capacités qui lui appartiennent. Les fournisseurs traduisent vers ces modèles, et SCIP est leur protocole préféré.

1. **Cœur agnostique.** Le domaine, le modèle de connaissance et le modèle de requêtes de MINOS ne dépendent ni d'un langage ni d'un indexeur.
2. **Fournisseurs choisis par capacités.** L'indexation propre à un langage vient de fournisseurs enregistrés, qui déclarent leurs capacités. `IndexerRegistry` les négocie selon le projet détecté et l'analyse demandée, jamais sur le seul nom du langage ; [ARCH-0008](ARCH-0008-negocier-indexeurs-par-capacites-explicites.md) fixe les règles. Un fournisseur peut ne fournir qu'une partie des capacités, et plusieurs fournisseurs peuvent contribuer à un même projet ou langage.
3. **Aucun pipeline par langage dans le cœur.** Le cœur ne contient aucune logique figée du type « si Java, alors pipeline Java ».
   - La découverte passe par quatre points d'extension : `ProjectDetector`, `BuildSystemDetector`, `SourceRootDetector` et `LanguageDetector`. `ProjectDiscoveryService` les orchestre, et les conventions intégrées vivent dans `DefaultDiscoveryPlugins`.
   - `ProjectDiscoveryService` ne contient aucun nom de fichier, de langage ou de système de build, et ne branche sur aucun langage.
   - Les vocabulaires `Language` et `BuildSystem` peuvent s'étendre pour un nouvel écosystème. Les langages supportés restent une propriété des fournisseurs disponibles et de leurs capacités.
4. **Capacités explicites et qualifiées.** Chaque valeur d'`IndexerCapability` reçoit un niveau `FULL`, `PARTIAL`, `EXPERIMENTAL` ou `UNSUPPORTED`. Une entrée absente est invalide. Une capacité ne se déduit ni de la présence d'un fournisseur ni de sa capacité à démarrer. L'absence d'une capacité se représente sans inventer de résultat.
5. **Normalisation à la frontière.** Les modèles d'un fournisseur sont normalisés avant d'entrer dans le domaine, et aucun de ses types n'apparaît dans un contrat public du domaine. Supporter un nouveau langage ne demande pas de modifier les services métier existants.
6. **SCIP privilégié, jamais obligatoire.** SCIP est le protocole préféré quand un indexeur assez fiable, maintenu et adapté au projet existe. L'indexeur du langage produit du SCIP, un adaptateur possédé par MINOS le lit, et le résultat est le modèle normalisé de MINOS. Les services du cœur n'exposent aucun type Protobuf de SCIP. `IndexerRegistry` permet à un fournisseur non SCIP de fournir les mêmes capacités quand il convient mieux.
7. **Qualification avant activation.** Un indexeur SCIP n'est activable qu'après qualification de ses capacités, aux niveaux du point 4. Son profil garde ses limitations connues. Le protocole et ses bindings, la CLI d'inspection et chaque indexeur sont versionnés séparément : le numéro de la CLI SCIP ne dit rien de la compatibilité d'un indexeur.
8. **Limites assumées.** SCIP n'est pas un graphe de propriétés du code. Il ne garantit à lui seul ni graphe d'appels complet, ni contrôle de flux, ni flux de données, ni analyse de sécurité, ni couverture égale entre langages. MINOS garde son modèle de capacités et peut compléter SCIP par d'autres moteurs.

Périmètre : `minos-domain`, `minos-engine`, `minos-application`, les contrats publics et tout fournisseur d'indexation. Hors périmètre : la livraison des providers SCIP polyglottes ([BE-0065](BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md)).

## Do's and Don'ts

### Do

- Brancher un langage ou un système de build par les points d'extension de découverte et par `DefaultDiscoveryPlugins`.
- Donner un niveau à chaque valeur d'`IndexerCapability` dans le profil d'un nouveau fournisseur.
- Traduire les modèles d'un fournisseur dans son adaptateur, avant tout appel au domaine.
- Qualifier un indexeur SCIP et écrire ses limitations avant de l'activer.

### Don't

- Ne pas écrire dans le cœur un aiguillage par langage vers un pipeline.
- Ne pas mettre de nom de fichier, de langage ou de système de build dans `ProjectDiscoveryService`.
- Ne pas annoncer une capacité parce qu'un fournisseur est présent ou démarre.
- Ne pas exposer un type de fournisseur ou un type Protobuf de SCIP dans un contrat public ou un service du cœur.
- Ne pas refuser un fournisseur parce qu'il ne parle pas SCIP.

## Consequences

### Positive

- Un langage, un système de build ou un fournisseur nouveau se branche sans réécrire les services principaux.
- Plusieurs moteurs se combinent pour un même langage, chacun choisi pour la capacité demandée.
- La CLI, le MCP, l'API, NEXUS et les agents restent indépendants des technologies d'indexation.
- MINOS n'a pas à reconstruire un analyseur complet par langage, et l'indexation reste séparée du stockage et des requêtes.

### Negative

- Le modèle normalisé et la négociation des capacités demandent une conception soignée.
- Une part de la richesse propre à un fournisseur peut se perdre à la normalisation.
- Les capacités absentes ou partielles se déclarent une par une, et l'intégration entre fournisseurs demande des tests.

### Risks

- Un transport SCIP commun peut faire croire à une couverture commune. Chaque indexeur se qualifie séparément pour réduire ce risque.
- Ajouter une valeur à `Language` modifie le moteur. Seul l'orchestrateur de découverte est protégé par un contrôle automatique ; un aiguillage par langage ailleurs dans le cœur ne serait vu qu'en revue.

### Réversibilité

Rendre SCIP obligatoire ou lier le cœur à un langage toucherait le domaine, les contrats publics et chaque fournisseur, et demanderait un ADR qui remplace celui-ci. À l'inverse, abandonner SCIP pour un langage ne coûte que le remplacement de son fournisseur, parce que le modèle normalisé ne change pas.

## Compliance and Enforcement

### Automated Enforcement

- `scripts/quality/check-polyglot-provider-consistency.py`, lancé par `scripts/remediation/check-post-mne.py` (job `invariants`) : refuse dans `ProjectDiscoveryService` les branches `Language.CSHARP`, `Language.GO`, `Language.RUST`, `Language.CPP` et `Language.C`. Les autres langages ne sont pas couverts.
- Règle A2 de `scripts/architecture/check-module-boundaries.py` (job `invariants`) : le moteur, l'application et les surfaces ne dépendent d'aucun adaptateur. Les bindings `scip-java-bindings`, que seul `minos-provider-scip` déclare, n'atteignent donc pas le cœur. Aucune règle ne nomme ces bindings.
- `ProviderBoundaryTest` (`minos-application`) : aucun import de SCIP, de Protobuf ou de Glean dans les packages du cœur que contient ce module.
- `ProviderConformanceKitTest` (`minos-engine`) : aucune capacité implicite, profil exhaustif et déterministe.
- `ProjectDiscoveryServiceTest` (`minos-engine`) : un nouveau plugin de découverte se branche sans changer l'orchestrateur.

### Manual Enforcement

- Aucun aiguillage par langage vers un pipeline, dans aucune classe du cœur.
- Aucun type de fournisseur dans un contrat public.
- Chaque capacité d'un nouveau fournisseur porte un niveau justifié.

### Écarts constatés

- **Point 3, à qualifier** (relevé le 2026-10-23). `ProjectInvalidationService.matchesLanguageExtension` branche par langage : `minos-engine/src/main/java/com/minos/orchestration/ProjectInvalidationService.java:194-206`. Il associe des extensions de fichiers et ne choisit pas de pipeline. Le propriétaire n'a pas tranché si la règle l'interdit.

## References

- Vues arc42 : [section 4](../arc42/04-strategie-solution.md), [section 5](../arc42/05-vue-blocs.md) ; capacité : [découverte et négociation](../diagrams/capacites/decouverte-et-negociation.md).
- Décisions liées : [BE-0026](BE-0026-discovery-provider-spi-and-explicit-capability-profiles.md) (points d'extension de découverte et profils de capacités), [ARCH-0042](ARCH-0042-racine-de-composition.md) (racine de composition), [ADR 0032](../../project/history/adr/0032-evidence-gated-polyglot-scip-providers.md) § 2 (vocabulaires extensibles, archivée).
- Études : [`COMPARATIF_FONDATIONS_CODE_INTELLIGENCE.md`](../../project/research/COMPARATIF_FONDATIONS_CODE_INTELLIGENCE.md), [`VALIDATION_C0.md`](../../project/history/c0/VALIDATION_C0.md), [`INDEXEURS_CAPACITES.md`](../../project/history/milestones/m0/INDEXEURS_CAPACITES.md).
- Provenance de chaque point et écarts levés : [fiche ARCH-0064](../../project/history/adr/mise-en-oeuvre/ARCH-0064.md).
- Remplace : [ADR 0001](../../project/history/adr/0001-language-and-indexer-agnostic-core.md), [ADR 0002](../../project/history/adr/0002-scip-preferred-interoperability-protocol.md) (qualification d'un fournisseur SCIP, alternatives à SCIP conservées, versions vérifiées pour M0).
