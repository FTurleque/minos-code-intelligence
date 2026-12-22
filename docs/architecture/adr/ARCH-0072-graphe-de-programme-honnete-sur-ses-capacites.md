---
id: ARCH-0072
title: "Publier un graphe de programme honnête sur ses capacités"
domain: architecture
rules: false
---

# Publier un graphe de programme honnête sur ses capacités

## Context

Un graphe de programme relie les éléments du code : qui appelle qui, dans quel ordre s'exécutent les instructions (flux de contrôle, CFG), où va une donnée (flux de données). MINOS en tire une propagation entre procédures, une vue combinée appelée Code Property Graph (CPG), l'analyse d'impact v2 et des chemins orientés sécurité.

Les snapshots persistent des symboles, des occurrences et des relations normalisés. Les providers, eux, n'exposent pas tous des faits de flux de contrôle ou de données. Présenter un fait absent comme une arête exacte violerait la distinction de MINOS entre information factuelle, dérivée et heuristique.

Trois autres contraintes pèsent sur la solution :

- une analyse menée sur un arbre de travail qui diffère du snapshot actif produit des faits périmés ;
- un provider Java avancé qui concentre découverte, analyse syntaxique, CFG, def-use (lien entre l'affectation d'une variable et ses lectures), flux interprocédural, taint (suivi d'une donnée non sûre) et assemblage dans une seule implémentation masque ses responsabilités ;
- la performance du graphe demande une décision explicite, pas une migration de stockage ou de cache présumée utile.

### Critères de décision

1. Une capacité absente se voit : rien d'inventé n'est présenté comme exact. Ce critère prime.
2. Le snapshot persisté reste la seule source de vérité.
3. La précision progresse provider par provider, sans branche dans le cœur.
4. Un changement de backend se justifie par une mesure.

### Alternatives

Rejetées par l'[ADR-0028](../../project/history/adr/0028-capability-honest-program-graph-and-bounded-advanced-analysis.md) (2026-07-27) :

- **Inférer par défaut le CFG et le flux de données à partir d'heuristiques syntaxiques** — l'absence d'un provider deviendrait une structure inventée, propre à un langage, dans le cœur.
- **Persister un CPG monolithique comme nouvelle source de vérité** — il doublerait l'autorité du snapshot, forcerait une migration avant toute mesure et lierait tous les providers à une seule représentation.
- **Rapporter les constats de sécurité comme des vulnérabilités** — un chemin statique n'est pas une preuve exhaustive de ce qui se passe à l'exécution.

Rejetées par l'[ADR-0036](../../project/history/adr/0036-fail-closed-production-boundaries-and-measured-program-graph.md) (2026-08-09) :

- **Garder le provider Java monolithique** — les frontières de responsabilité sont masquées, la qualification ciblée est plus difficile et le risque de régression augmente.
- **Introduire immédiatement une recherche approchée des plus proches voisins (ANN) ou un cache `ProgramGraph` en base** — aucun profil de performance ne montrait de goulot concret.

## Decision

**Statut : acceptée (2026-10-23).** Origine : décision du propriétaire, qui réunit les décisions de l'ADR-0028 (jalon M19) et de l'ADR-0036, § 1 et § 2 (jalon M28).

Le graphe est une vue reconstructible du snapshot. Chaque arête dit si elle est factuelle ou dérivée, et une capacité qu'aucun provider ne porte reste indisponible.

### 1. Un modèle et une SPI indépendants du provider

MINOS fournit un modèle `ProgramGraph` et une SPI `ProgramGraphProvider` indépendants du provider. L'analyse avancée suit ces règles :

1. Le snapshot Code Knowledge persisté reste l'autorité.
2. Les graphes de programme sont des vues reconstructibles ; aucun nouveau format persisté faisant autorité n'est requis.
3. Les relations `CALLS` historiques peuvent être projetées directement en arêtes du graphe d'appels, en conservant nature, confiance, provenance et preuve.
4. Les relations `READS` et `WRITES` historiques ne produisent qu'un flux local *potentiel*, explicitement dérivé, qui porte la limitation `EXECUTION_ORDER_NOT_PROVEN`.
5. Un CFG exact, un def-use exact et des annotations de sécurité exigent un `ProgramGraphProvider` explicitement capable. Une capacité indisponible reste indisponible.
6. Plusieurs providers se composent de manière déterministe. Une collision d'identifiant stable dont le contenu diffère est rejetée, jamais écrasée silencieusement.
7. L'analyse interprocédurale est bornée par la profondeur et les limites de résultats demandées, et signale cycles et troncature.
8. Le CPG est une vue de requête composée, pas une seconde source de vérité.
9. L'analyse de sécurité rapporte les chemins observés d'une source vers un point sensible (sink) et les fonctions de nettoyage (sanitizers) rencontrées. Elle ne revendique ni la présence ni l'absence exhaustive de vulnérabilité.
   - Le provider Java lit ses règles source, sink et sanitizer uniquement dans le dépôt analysé (`.minos/java-advanced-provider.properties`), qui n'est pas de confiance. Toute réponse construite sur ces règles porte la limitation additive `SECURITY_RULES_SUPPLIED_BY_ANALYZED_REPOSITORY`, relayée par `minos_program_graph`, `minos_impact_v2` et `minos_security_paths`.
   - Un sanitizer déclaré ne retire jamais un chemin : le chemin est rapporté avec `sanitizedPathObserved=true`.
   - Des règles fournies par l'opérateur hors du dépôt ne sont pas prises en charge et relèvent d'une décision distincte.
10. L'exposition par l'API publique et le MCP est additive, et versionnée indépendamment du contrat stable `MinosApi` v1 ([ARCH-0018](ARCH-0018-versioned-public-java-api.md), [ARCH-0017](ARCH-0017-mcp-stdio-read-only.md)).

### 2. Un provider Java de production contraint par le snapshot exact

- La composition de production utilise `FingerprintConstrainedJavaProgramGraphProvider`. L'empreinte exacte persistée du projet fait partie de la clé de cache. En cas d'absence dans le cache, chaque source Java que représente le snapshot structuré actif est vérifiée contre sa taille et son SHA-256 persistés avant l'analyse AST.
- Un arbre de travail qui diffère du snapshot actif échoue fermé avec `JAVA_ADVANCED_PROVIDER_SOURCE_DIFFERS_FROM_SNAPSHOT_FINGERPRINT`.
- Le provider Java de référence et ses limites de capacité explicites relèvent de [BE-0030](BE-0030-java-ast-reference-provider-with-explicit-capability-limits.md).

### 3. Des responsabilités décomposées sans changer les revendications

`JavaSourceProgramGraphProvider` reste une façade stable. Découverte et empreinte, analyse AST, CFG, def-use, résolution interprocédurale, taint, émission déterministe du graphe et assemblage des capacités vivent dans des composants ciblés. La décomposition préserve :

- des identifiants de nœuds et d'arêtes déterministes ;
- la provenance du provider ;
- la preuve et la confiance ;
- la sémantique de capacités et de limitations ;
- l'absence de revendication d'attribution par le compilateur à partir de données AST issues de la seule analyse syntaxique.

### 4. Une évolution du backend soumise à la mesure

Le cache `ProgramGraph` en mémoire reste le backend candidat tant que des profils de performance ne prouvent pas un goulot qui exige une autre conception. Ni ANN ni cache `ProgramGraph` en base ne sont introduits sans un tel profil. [BE-0031](BE-0031-local-learned-semantic-retrieval-with-measurement-gated-ann.md) applique la même discipline à l'ANN de la recherche sémantique.

Périmètre : modèle et SPI du graphe, sa composition, ses analyses, le provider Java avancé, et les surfaces API, CLI et MCP qui les publient. Hors périmètre : les profils de capacités des providers d'indexation ([BE-0026](BE-0026-discovery-provider-spi-and-explicit-capability-profiles.md), [BE-0065](BE-0065-providers-scip-polyglottes-livres-dans-le-paquet.md)).

## Do's and Don'ts

### Do

- Garder le snapshot Code Knowledge persisté comme autorité et reconstruire les graphes à partir de lui.
- Marquer tout flux local dérivé de `READS` ou `WRITES` comme potentiel, avec `EXECUTION_ORDER_NOT_PROVEN`.
- Rejeter, à la composition, les collisions d'identifiant stable dont le contenu diffère.
- Borner l'analyse interprocédurale et signaler cycles et troncature.
- Déclarer `SECURITY_RULES_SUPPLIED_BY_ANALYZED_REPOSITORY` sur toute réponse construite sur des règles lues dans le dépôt analysé.
- Composer en production `FingerprintConstrainedJavaProgramGraphProvider`, avec l'empreinte exacte du projet dans la clé de cache.
- Échouer fermé quand l'arbre de travail diffère du snapshot actif.
- Garder `JavaSourceProgramGraphProvider` comme façade mince sur des composants ciblés.

### Don't

- Ne pas produire de CFG exact, de def-use exact ni d'annotation de sécurité sans `ProgramGraphProvider` capable.
- Ne pas inférer par défaut un CFG ou un flux de données à partir d'heuristiques syntaxiques dans le cœur.
- Ne pas faire du CPG une seconde source de vérité, ni persister un CPG monolithique comme nouvelle autorité.
- Ne pas présenter les chemins de sécurité comme des vulnérabilités, ni comme une preuve exhaustive de présence ou d'absence.
- Ne jamais retirer un chemin parce qu'un sanitizer est déclaré.
- Ne pas recréer un provider Java monolithique.
- Ne pas introduire d'ANN ni de cache `ProgramGraph` en base sans profil de performance qui démontre un goulot.

## Consequences

### Positive

- Les snapshots et les providers existants restent compatibles. La précision du CFG et des flux progresse provider par provider, sans branche dans l'orchestration du cœur.
- Les consommateurs distinguent capacités indisponibles, dérivées et factuelles.
- Les capacités avancées sont prouvées depuis la même composition de production que l'API, la CLI, l'IDE et le MCP.
- L'analyse sur des sources périmées est empêchée, pas seulement documentée.
- Le provider Java évolue sans redevenir un monolithe.

### Negative

- Il y a plus de classes ciblées et de tests à garder synchronisés.
- La validation de l'empreinte exacte ajoute un hachage des sources à chaque absence dans le cache `ProgramGraph`.

### Risks

- L'analyse reste bornée : un résultat tronqué l'annonce, mais n'est pas complet.
- Les règles de sécurité viennent du dépôt analysé. Un dépôt hostile peut omettre ses sources et n'obtenir aucun chemin ; la limitation le déclare, sans le compenser.

### Réversibilité

Analyse du 2026-12-22 : les graphes sont reconstructibles, donc changer de modèle, de provider ou de cache ne migre aucune donnée persistée. Le coût porte sur les surfaces : retirer une limitation ou présenter comme exact un fait dérivé changerait le sens de réponses publiques, et exigerait un ADR qui remplace celui-ci.

## Compliance and Enforcement

### Automated Enforcement

`scripts/remediation/check-post-mne.py` (job `invariants`) lance deux gates :

- `scripts/quality/check-vertical-decomposition-consistency.py` exige :
  - une façade `JavaSourceProgramGraphProvider` d'au plus 80 lignes, qui délègue à `JavaProgramGraphEngine` sans `TreeScanner`, `JavacTask`, `MessageDigest` ni `Files.readAllBytes`, et la présence de chaque composant ciblé ;
  - un pipeline déterministe prouvé par `JavaSourceProgramGraphDecompositionTest` ;
  - `KEEP_FINGERPRINT_CONSTRAINED_IN_MEMORY_CACHE` et `SOURCE_MISMATCH_LIMITATION` dans `ProgramGraphPerformanceQualificationTest` ;
  - une portée JaCoCo qui couvre les composants et `FingerprintConstrainedJavaProgramGraphProvider` ;
  - des tests verticaux API, CLI et MCP qui exigent les capacités avancées et la nature `DERIVED`.
- `scripts/quality/check-advanced-provider-consistency.py` exige :
  - que la SPI `ProgramGraphProvider` résolve sa clé de cache ;
  - que `ProgramGraphService` n'ajoute pas lui-même la capacité `INTERPROCEDURAL_DATA_FLOW` ;
  - que le provider de sidecar porte ses limitations (`ADVANCED_PROGRAM_SIDECAR_STALE_SNAPSHOT`, `ADVANCED_PROGRAM_FACTS_PROVIDER_ASSERTED`) et le contrôle SHA-256 de ses faits.

Tests, par `./mvnw verify` :

- `ProgramGraphSecurityRulesProvenanceTest` (`minos-application`) : la limitation des règles du dépôt est déclarée par les trois analyses ; un sanitizer sur le chemin le marque sans le retirer.
- `ProgramGraphComposerLimitationsTest` (`minos-application`) : la troncature déclare ses causes.
- `ProgramGraphAnalysisTest` (`minos-bootstrap`) : `cpgCompositionRejectsConflictingStableIds`, et flux potentiel explicite dérivé des relations.
- `ProgramGraphPerformanceQualificationTest` (`minos-bootstrap`) : source modifiée refusée, cache contraint par l'empreinte.

Aucune règle Archgate : la décision porte sur le contenu des graphes produits (nature des arêtes, limitations, collisions, bornes). Une règle textuelle n'exigerait que la présence de chaînes, ce que les gates font déjà. Le harnais de jalon `scripts/history/m19/run-final.ps1` est une archive qu'aucun workflow ne lance.

### Manual Enforcement

- Une capacité avancée n'est publiée que par un provider capable.
- Tout flux dérivé porte sa limitation.

## References

- Spécification courante : [`program-graph-et-architecture`](../../../openspec/specs/program-graph-et-architecture/spec.md) ; vue : [dossier de la capacité](../diagrams/capacites/program-graph-et-architecture.md).
- Vues arc42 : [section 9](../arc42/09-decisions.md).
- Documentation : [`advanced-program-provider.md`](../../developer/advanced-program-provider.md).
- Preuves d'acceptation : [`M28_EXECUTION.md`](../../project/roadmap/M28_EXECUTION.md).
- Remplace : [ADR-0028](../../project/history/adr/0028-capability-honest-program-graph-and-bounded-advanced-analysis.md) (§ 1), [ADR-0036](../../project/history/adr/0036-fail-closed-production-boundaries-and-measured-program-graph.md) § 1 et § 2 (§ 2 à § 4).
- Décisions liées : [SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) et [SEC-0071](SEC-0071-plan-de-controle-d-equipe-embarque.md) (autres parts de l'ADR-0036).
