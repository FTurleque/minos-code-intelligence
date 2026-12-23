---
id: ARCH-0064
title: "Cœur agnostique du langage, indexeurs branchés et négociés par capacités, SCIP protocole privilégié"
domain: architecture
rules: false
---

# Cœur agnostique du langage, indexeurs branchés et négociés par capacités, SCIP protocole privilégié

## Context

MINOS répond à des questions sur du code écrit dans plusieurs langages. Pour cela, il lui faut des faits précis sur les symboles : définitions, références, implémentations, relations. Ces faits viennent d'indexeurs, des outils qui lisent le code d'un langage. Un **fournisseur** (ou provider) est un indexeur branché sur MINOS.

Le cahier des charges pose deux exigences : MINOS ne dépend d'aucun langage analysé et d'aucun indexeur. Aucun parser, compilateur, serveur de langage ou moteur d'analyse ne couvre à lui seul tous les langages et toutes les capacités attendues. Réécrire pour chaque langage un analyseur et un résolveur de symboles prendrait une part très importante du projet avant de produire la valeur propre à MINOS.

SCIP est un protocole d'échange d'index de code, fondé sur Protobuf et indépendant du langage. Partager ce format ne rend pas deux indexeurs équivalents. Les expériences du jalon M0 l'ont montré :

- `scip-java 0.13.1` est qualifié sur Maven multi-module et ne publie aucun index final quand la compilation échoue ;
- `scip-typescript 0.4.0` produit un index exploitable malgré certaines erreurs TypeScript, mais ses natures de symboles, ses surcharges et ses relations structurelles ont d'autres limites.

MINOS doit donc savoir, avant de lancer un indexeur, ce que celui-ci sait réellement faire sur le projet. De même, détecter un petit changement dans un projet ne prouve pas que l'indexeur sait produire correctement un index partiel.

### Critères de décision

1. Ajouter un langage ou changer d'indexeur ne modifie ni les services métier ni les contrats publics. Ce critère prime.
2. MINOS ne présente jamais comme acquise une capacité absente ou non qualifiée.
3. MINOS réutilise les indexeurs existants plutôt que d'en réécrire.
4. Un choix ou un refus d'indexeur s'explique et se reproduit.

### Alternatives

Rejetées le 2026-07-22 ([ADR 0001](../../project/history/adr/0001-language-and-indexer-agnostic-core.md)) :

- **Un framework de parsing unique pour tous les langages** — la qualité du parsing, de la résolution sémantique et de l'écosystème varie trop d'un langage à l'autre.
- **SCIP comme modèle de domaine interne obligatoire** — SCIP est un protocole d'interopérabilité, pas la définition du domaine de MINOS.
- **Les schémas de Glean comme modèle de domaine** — le domaine et les contrats publics seraient liés à un backend particulier.
- **Une liste fermée de langages supportés dans le cœur** — les langages supportés dépendent des fournisseurs disponibles et de leurs capacités, pas d'une constante du domaine.

Écartées en juillet 2026 (jalons M0, M7 et M17) :

- **Choisir l'indexeur d'après le langage ou son nom** — ce choix masque les différences de comportement et conduit à inventer des garanties.
- **Garder un simple ensemble de capacités, sans niveau** — une capacité partielle ou expérimentale passerait pour acquise.
- **Ajouter des branches par écosystème dans les classes centrales** — chaque écosystème ajouterait ses cas particuliers au cœur.
- **Déduire l'indexation incrémentale de la seule taille du changement** — une optimisation non qualifiée peut laisser un index incohérent.

Analyse du 2026-12-22 : **un seul indexeur pour tout le projet** est écarté, parce qu'un projet multi-langages demanderait un fournisseur global artificiel.

## Decision

**Statut : acceptée (2026-10-23).** Origine : décision du propriétaire du 2026-10-23, qui réunit les décisions 0001 et 0002 du 2026-07-22. Réunit aussi ARCH-0008 (2026-07-22), BE-0014 (2026-07-24) et BE-0026 (2026-07-26).

Le cœur ne connaît que des modèles et des capacités qui lui appartiennent. Les fournisseurs traduisent vers ces modèles, et SCIP est leur protocole préféré.

### Principes

1. **Cœur agnostique.** Le domaine, le modèle de connaissance et le modèle de requêtes de MINOS ne dépendent ni d'un langage ni d'un indexeur.
2. **Fournisseurs choisis par capacités.** L'indexation propre à un langage vient de fournisseurs enregistrés, qui déclarent leurs capacités. `IndexerRegistry` les négocie selon le projet détecté et l'analyse demandée, jamais sur le seul nom du langage (points 9 à 12). Un fournisseur peut ne fournir qu'une partie des capacités, et plusieurs fournisseurs peuvent contribuer à un même projet ou langage.
3. **Aucun pipeline par langage dans le cœur.** Le cœur ne contient aucune logique figée du type « si Java, alors pipeline Java ».
   - La découverte passe par quatre points d'extension (SPI) : `ProjectDetector`, `BuildSystemDetector`, `SourceRootDetector` et `LanguageDetector`. `ProjectDiscoveryService` les orchestre, et les conventions intégrées vivent dans `DefaultDiscoveryPlugins`.
   - `ProjectDiscoveryService` ne contient aucun nom de fichier, de langage ou de système de build, et ne branche sur aucun langage.
   - Les vocabulaires `Language` et `BuildSystem` peuvent s'étendre pour un nouvel écosystème. Les langages supportés restent une propriété des fournisseurs disponibles et de leurs capacités.
4. **Capacités explicites et qualifiées.** Chaque valeur d'`IndexerCapability` reçoit un niveau `FULL`, `PARTIAL`, `EXPERIMENTAL` ou `UNSUPPORTED`. Une entrée absente est invalide. Une capacité signifie « scénario observé et qualifié », jamais « résultat sémantiquement complet ». Elle ne se déduit ni de la présence d'un fournisseur ni de sa capacité à démarrer. L'absence d'une capacité se représente sans inventer de résultat.
5. **Normalisation à la frontière.** Les modèles d'un fournisseur sont normalisés avant d'entrer dans le domaine, et aucun de ses types n'apparaît dans un contrat public du domaine. Supporter un nouveau langage ne demande pas de modifier les services métier existants.
6. **SCIP privilégié, jamais obligatoire.** SCIP est le protocole préféré quand un indexeur assez fiable, maintenu et adapté au projet existe. L'indexeur du langage produit du SCIP, un adaptateur possédé par MINOS le lit, et le résultat est le modèle normalisé de MINOS. Les services du cœur n'exposent aucun type Protobuf de SCIP. `IndexerRegistry` permet à un fournisseur non SCIP de fournir les mêmes capacités quand il convient mieux.
7. **Qualification avant activation.** Un indexeur SCIP n'est activable qu'après qualification de ses capacités, aux niveaux du point 4. Son profil garde ses limitations connues. Le protocole et ses bindings, la CLI d'inspection et chaque indexeur sont versionnés séparément : le numéro de la CLI SCIP ne dit rien de la compatibilité d'un indexeur.
8. **Limites assumées.** SCIP n'est pas un graphe de propriétés du code. Il ne garantit à lui seul ni graphe d'appels complet, ni contrôle de flux, ni flux de données, ni analyse de sécurité, ni couverture égale entre langages. MINOS garde son modèle de capacités et peut compléter SCIP par d'autres moteurs.

### Négociation

9. **Descripteur et profil.** Un fournisseur est un `IndexerProvider`. Il expose un `IndexerDescriptor`, indépendant de son API native (version, langages, systèmes de build qualifiés, capacités positives, niveau de qualification, priorité, limitations), et un `ProviderCapabilityProfile` exhaustif.
10. **Sélection par langage.** `IndexerRegistry`, moteur neutre de négociation dérivé des descripteurs, sélectionne un indexeur séparément pour chaque langage détecté. L'appelant demande explicitement les capacités dont il a besoin. Les indexeurs expérimentaux sont exclus par défaut.
11. **Ordre déterministe et rejets observables.** L'ordre est la priorité décroissante, puis l'identifiant. Chaque candidat écarté garde son motif : build non qualifié, capacité absente, fournisseur expérimental ou priorité inférieure.
12. **Aucun lancement.** La négociation ne lance aucun processus fournisseur. L'indexation n'exécute qu'un plan déjà négocié et observable.
13. **Connaissances SCIP confinées.** Le format, la lecture de l'artefact, la normalisation et le catalogue des indexeurs restent dans `adapter.scip` et sont adaptés vers les contrats du package `orchestration`. Seul le port du cas d'usage `import-scip` y nomme le format qu'il importe : `ScipArtifactImporter`, avec sa requête `ScipSymbolSnapshotRequest` et son rapport `ScipSymbolSnapshotReport`. Ces deux types sont des données pures, sans type Protobuf ni détail du format.

### Installation et surfaces

14. **Installation composée.** Les installations restent derrière `ProviderRuntimeManager`. `CompositeProviderRuntimeManager` route les opérations vers des extensions autonomes et refuse les identifiants dupliqués. Les commandes CLI, dont `doctor` et `index`, n'ajoutent pas de `switch` par fournisseur.
15. **Limites exposées.** Un service applicatif commun fournit les profils, niveaux, limitations et diagnostics d'exécution. Ils sont publiés par `minos providers`, par l'API Java `ProviderPlatformApi`, séparée de `MinosApi` v1, et par les diagnostics MCP existants, enrichis en lecture seule. Le catalogue MCP n'est pas élargi uniquement pour les transporter.

### Indexation incrémentale

16. **Incrémental sur preuve.** MINOS planifie l'indexation selon trois modes, à partir d'empreintes reproductibles et persistées (projet, build, fichiers) et d'un `ProjectChangeSet` :
    - `NONE` quand aucun changement pertinent n'existe ;
    - `INCREMENTAL` seulement si le fournisseur a démontré `IndexerCapability.INCREMENTAL_INDEXING` ;
    - `FULL` dès qu'un build change ou qu'une capacité manque. Les règles d'invalidation sont conservatrices, et ce repli est une propriété de sûreté, pas un échec.

Périmètre : `minos-domain`, `minos-engine`, `minos-application`, catalogue de `minos-provider-scip`, composition des installations de `minos-runtime-local`, contrats publics et tout fournisseur d'indexation. Hors périmètre : la qualification et la livraison des providers SCIP polyglottes ([BE-0065](BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md)) ; la reprise d'une indexation interrompue ([BE-0039](BE-0039-reprise-indexation-apres-interruption.md)).

## Do's and Don'ts

### Do

- Brancher un langage ou un système de build par les points d'extension de découverte et par `DefaultDiscoveryPlugins`.
- Déclarer un nouvel indexeur par son `IndexerDescriptor`, limitations comprises, et donner un niveau à chaque valeur d'`IndexerCapability` dans son profil.
- Demander les capacités dont l'appel a besoin, traiter le cas « non couvert » et donner un motif à chaque candidat écarté.
- Traduire les modèles d'un fournisseur dans son adaptateur, avant tout appel au domaine.
- Passer le conformance kit et une qualification sur le HEAD exact avant de déclarer un fournisseur qualifié.
- Router les installations par `CompositeProviderRuntimeManager`.
- Forcer `FULL` au moindre changement de build ou quand une capacité manque.

### Don't

- Ne pas écrire dans le cœur un aiguillage par langage vers un pipeline, ni de nom de fichier, de langage ou de système de build dans `ProjectDiscoveryService`.
- Ne pas annoncer une capacité parce qu'un fournisseur est présent, démarre, ou parce que l'outil amont la revendique.
- Ne pas sélectionner un indexeur expérimental sans autorisation explicite de l'appelant.
- Ne pas exposer un type de fournisseur ou un type Protobuf de SCIP dans un contrat public ou un service du cœur, ni ajouter à `orchestration` un autre type nommé d'après SCIP que ceux du point 13.
- Ne pas refuser un fournisseur parce qu'il ne parle pas SCIP.
- Ne pas ajouter de `switch` par fournisseur dans les commandes CLI.
- Ne pas choisir `INCREMENTAL` parce que le changement est petit, ni présenter le repli complet comme une erreur.

## Consequences

### Positive

- Un langage, un système de build ou un fournisseur nouveau se branche sans réécrire les services principaux.
- Plusieurs moteurs se combinent pour un même projet ou langage, chacun choisi pour la capacité demandée.
- Un appelant qui demande une capacité forte obtient « non couvert » plutôt qu'un faux succès, et les limites des fournisseurs deviennent des données de sélection et de diagnostic.
- La CLI, le MCP, l'API, NEXUS et les agents restent indépendants des technologies d'indexation.
- MINOS n'a pas à reconstruire un analyseur complet par langage, et peut optimiser les fournisseurs capables d'incrémental sans étendre cette hypothèse aux autres.

### Negative

- Chaque fournisseur demande une qualification et un profil exhaustif tenus à la main, y compris pour les capacités qu'il n'a pas.
- Une part de la richesse propre à un fournisseur peut se perdre à la normalisation.
- La découverte repose sur des conventions observables, pas sur l'exécution des builds : un projet qui s'en écarte demande un nouveau plugin.
- Un projet reste non couvert quand son système de build n'est pas qualifié, même si l'indexeur saurait peut-être le traiter.
- Avec un fournisseur non qualifié pour l'incrémental, un changement d'un seul fichier coûte une indexation complète.

### Risks

- Un transport SCIP commun peut faire croire à une couverture commune. Chaque indexeur se qualifie séparément pour réduire ce risque.
- Un profil devient faux quand la version de son fournisseur change : une montée de version impose de revoir ses capacités et ses limitations.
- Un SPI ne garantit pas qu'un fournisseur tiers est sûr ou correct. Le conformance kit et la qualification restent obligatoires.
- Une capacité incrémentale déclarée à tort laisserait un index incohérent. En cas de doute, retirer `INCREMENTAL_INDEXING` au fournisseur suffit à revenir à `FULL`.
- Ajouter une valeur à `Language` modifie le moteur. Seul l'orchestrateur de découverte est protégé par un contrôle automatique ; un aiguillage par langage ailleurs dans le cœur ne serait vu qu'en revue.

### Réversibilité

Rendre SCIP obligatoire ou lier le cœur à un langage toucherait le domaine, les contrats publics et chaque fournisseur, et demanderait un ADR qui remplace celui-ci. Revenir à un choix par langage le demanderait aussi : les motifs de rejet et l'exigence de capacités, sur lesquels les appelants s'appuient, disparaîtraient. À l'inverse, abandonner SCIP pour un langage ne coûte que le remplacement de son fournisseur. Le registre, les descripteurs et les SPI de découverte ne sont pas des données persistées et se changent sans migration. Les niveaux de capacité sont publiés par la CLI, l'API Java et le MCP : les retirer romprait ces contrats.

## Compliance and Enforcement

### Automated Enforcement

- `scripts/quality/check-polyglot-provider-consistency.py`, lancé par `scripts/remediation/check-post-mne.py` (job `invariants`) : refuse dans `ProjectDiscoveryService` les branches `Language.CSHARP`, `Language.GO`, `Language.RUST`, `Language.CPP` et `Language.C`. Les autres langages ne sont pas couverts.
- Règle A2 de `scripts/architecture/check-module-boundaries.py` (job `invariants`) : le moteur, l'application et les surfaces ne dépendent d'aucun adaptateur. Les bindings `scip-java-bindings`, que seul `minos-provider-scip` déclare, n'atteignent donc pas le cœur. Aucune règle ne nomme ces bindings.
- Tests lancés par `./mvnw verify` :
  - `ProviderBoundaryTest` (`minos-application`) : aucun import de SCIP, de Protobuf ou de Glean dans les packages du cœur que contient ce module ;
  - `ProviderConformanceKitTest` (`minos-engine`) : aucune capacité implicite, profil exhaustif et déterministe, refus des descripteurs dupliqués ;
  - `ProjectDiscoveryServiceTest` (`minos-engine`) : un nouveau plugin de découverte se branche sans changer l'orchestrateur ;
  - `IndexerRegistryTest` (`minos-engine`) : identifiant unique, sélection déterministe, motifs de rejet et exclusion des indexeurs expérimentaux ;
  - `ScipIndexerCatalogTest` (`minos-provider-scip`) : sélection réelle sur les fixtures Maven et TypeScript, et différence entre Java et TypeScript quand le build échoue ;
  - `CompositeProviderRuntimeManagerTest` (`minos-runtime-local`) : routage sans branche centrale par fournisseur, refus des extensions dupliquées ;
  - `ProviderPlatformApiContractTest` (`minos-api`) : version, signatures et composants de `ProviderPlatformApi` v1, sans type interne exposé ;
  - `IncrementalIndexingPlannerTest` (`minos-engine`) : choix entre `NONE`, `INCREMENTAL` et `FULL`.

### Manual Enforcement

- Aucun aiguillage par langage vers un pipeline, dans aucune classe du cœur.
- Aucun type de fournisseur dans un contrat public, et aucun type SCIP hors du port d'import du point 13 dans `orchestration`.
- Chaque capacité d'un nouveau fournisseur porte un niveau justifié, et la négociation ne lance aucun processus.
- Les règles d'invalidation de l'incrémental restent conservatrices.

### Écarts constatés

- **Point 3, à qualifier** (relevé le 2026-10-23). `ProjectInvalidationService.matchesLanguageExtension` branche par langage : `minos-engine/src/main/java/com/minos/orchestration/ProjectInvalidationService.java:194-206`. Il associe des extensions de fichiers et ne choisit pas de pipeline. Le propriétaire n'a pas tranché si la règle l'interdit.
- **Point 9, catalogue d'extensions absent** (relevé le 2026-10-23). `IndexerProviderRegistry`, le catalogue d'extensions que prévoyait BE-0026, n'existe pas dans le code : il n'avait aucun appelant de production. La négociation passe par `IndexerRegistry` (`minos-engine/src/main/java/com/minos/orchestration/IndexerRegistry.java:23`), et aucune extension tierce de fournisseur n'est prise en charge. Un tel catalogue reviendrait par une nouvelle décision.

## References

- Vues arc42 : [section 4](../arc42/04-strategie-solution.md), [section 5](../arc42/05-vue-blocs.md), [section 6](../arc42/06-vue-execution.md) ; capacité : [découverte et négociation](../diagrams/capacites/decouverte-et-negociation.md) ; [indexation nominale](../diagrams/seq-indexation-nominale.md).
- Décisions liées : [ARCH-0042](ARCH-0042-racine-de-composition.md) (racine de composition), [DATA-0006](DATA-0006-promouvoir-les-index-de-maniere-atomique.md) (promotion atomique), [ADR 0032](../../project/history/adr/0032-evidence-gated-polyglot-scip-providers.md) § 2 (vocabulaires extensibles, archivée).
- Études et preuves : [`COMPARATIF_FONDATIONS_CODE_INTELLIGENCE.md`](../../project/research/COMPARATIF_FONDATIONS_CODE_INTELLIGENCE.md), [`VALIDATION_C0.md`](../../project/history/c0/VALIDATION_C0.md), [`INDEXEURS_CAPACITES.md`](../../project/history/milestones/m0/INDEXEURS_CAPACITES.md), [`INDEXER_NEGOTIATION.md`](../../project/history/milestones/m1/INDEXER_NEGOTIATION.md), [`DECISION_M7.md`](../../project/history/milestones/m7/DECISION_M7.md), [`M17_EXECUTION.md`](../../project/roadmap/M17_EXECUTION.md).
- Mise en œuvre et mesures datées : fiches [ARCH-0064](../../project/history/adr/mise-en-oeuvre/ARCH-0064.md), [ARCH-0008](../../project/history/adr/mise-en-oeuvre/ARCH-0008.md), [BE-0026](../../project/history/adr/mise-en-oeuvre/BE-0026.md).
- Remplace : [ADR 0001](../../project/history/adr/0001-language-and-indexer-agnostic-core.md), [ADR 0002](../../project/history/adr/0002-scip-preferred-interoperability-protocol.md) (qualification d'un fournisseur SCIP, alternatives à SCIP conservées, versions vérifiées pour M0), [ARCH-0008](../../project/history/adr/ARCH-0008-negocier-indexeurs-par-capacites-explicites.md) (points 9 à 13), [BE-0014](../../project/history/adr/BE-0014-safe-incremental-indexing.md) (point 16), [BE-0026](../../project/history/adr/BE-0026-discovery-provider-spi-and-explicit-capability-profiles.md) (points 3, 4, 9, 14 et 15).
