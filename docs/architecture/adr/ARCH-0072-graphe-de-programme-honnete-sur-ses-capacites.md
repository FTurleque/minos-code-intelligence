---
id: ARCH-0072
title: "Publier un graphe de programme honnête sur ses capacités, avec un provider Java de référence"
domain: architecture
rules: false
---

# Publier un graphe de programme honnête sur ses capacités, avec un provider Java de référence

## Context

Un graphe de programme relie les éléments du code : qui appelle qui, dans quel ordre s'exécutent les instructions (flux de contrôle, CFG), où va une donnée (flux de données, dont le def-use, lien entre l'affectation d'une variable et ses lectures). MINOS en tire une propagation entre procédures, une vue combinée appelée Code Property Graph (CPG), l'analyse d'impact v2 et des chemins orientés sécurité, qui suivent une donnée non sûre (taint).

Les snapshots persistent des symboles, des occurrences et des relations normalisés. Les providers, eux, n'exposent pas tous des faits de flux de contrôle ou de données. Présenter un fait absent comme une arête exacte violerait la distinction de MINOS entre information factuelle, dérivée et heuristique.

Quatre autres contraintes pèsent sur la solution :

- une analyse menée sur un arbre de travail qui diffère du snapshot actif produit des faits périmés ;
- un analyseur externe peut fournir des faits avancés par un fichier local, le sidecar du jalon M21, mais sans lui une installation par défaut n'en produit aucun pour Java ;
- un provider Java qui concentre toutes les analyses dans une seule implémentation masque ses responsabilités ;
- la performance du graphe demande une décision explicite, pas une migration de stockage ou de cache présumée utile.

### Critères de décision

1. Une capacité absente se voit : rien d'inventé n'est présenté comme exact. Ce critère prime.
2. Le snapshot persisté reste la seule source de vérité.
3. Une installation par défaut fournit des faits Java avancés, en local, sans autre outil.
4. La précision progresse provider par provider, sans branche dans le cœur ni changement de contrat.
5. Un changement de backend se justifie par une mesure.

### Alternatives

Rejetées par l'[ADR-0028](../../project/history/adr/0028-capability-honest-program-graph-and-bounded-advanced-analysis.md) (2026-07-27) :

- **Inférer par défaut le CFG et le flux de données à partir d'heuristiques syntaxiques** — l'absence d'un provider deviendrait une structure inventée, propre à un langage, dans le cœur.
- **Persister un CPG monolithique comme nouvelle source de vérité** — il doublerait l'autorité du snapshot, forcerait une migration avant toute mesure et lierait tous les providers à une seule représentation.
- **Rapporter les constats de sécurité comme des vulnérabilités** — un chemin statique n'est pas une preuve exhaustive de ce qui se passe à l'exécution.

Écartées au jalon M22 pour le provider Java (2026-07-28) :

- **Déduire les capacités avancées des relations du snapshot** — `CALLS`, `READS` et `WRITES` ne prouvent ni CFG, ni ordre d'exécution, ni def-use, ni liaison des arguments ou des retours, ni taint.
- **Annoncer le support de Java dès que l'analyse syntaxique réussit** — disposer d'un parseur ne prouve pas chaque capacité avancée.
- **Exiger un analyseur Java externe** — il faut une implémentation de référence locale et utile. Les providers externes restent pris en charge par le sidecar.
- **Lancer l'attribution complète du compilateur sur un classpath deviné (`guessed-classpath`)** — un classpath incomplet transformerait une sémantique non résolue en fausse certitude. Un futur provider peut ajouter l'attribution, seulement avec une provenance explicite du classpath et une qualification.

Rejetées par l'[ADR-0036](../../project/history/adr/0036-fail-closed-production-boundaries-and-measured-program-graph.md) (2026-08-09) :

- **Garder le provider Java monolithique** — les frontières de responsabilité sont masquées et le risque de régression augmente.
- **Introduire immédiatement une recherche approchée des plus proches voisins (ANN) ou un cache `ProgramGraph` en base** — aucun profil de performance ne montrait de goulot concret.

## Decision

**Statut : acceptée (2026-10-23).** Origine : décision du propriétaire, qui réunit les décisions de l'ADR-0028 (jalon M19) et de l'ADR-0036, § 1 et § 2 (jalon M28). Réunit aussi BE-0030 (jalon M22, 2026-07-28).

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
   - Le provider Java lit ses règles source, sink et sanitizer uniquement dans le dépôt analysé (`.minos/java-advanced-provider.properties`), qui n'est pas de confiance. Toute réponse construite sur ces règles porte la limitation additive `SECURITY_RULES_SUPPLIED_BY_ANALYZED_REPOSITORY`, relayée par `minos_program_graph`, `minos_impact_v2` et `minos_security_paths`. Sans ce fichier, `SECURITY_TAINT` est indisponible.
   - Un sanitizer déclaré ne retire jamais un chemin : le chemin est rapporté avec `sanitizedPathObserved=true`.
   - Des règles fournies par l'opérateur hors du dépôt ne sont pas prises en charge et relèvent d'une décision distincte.
10. L'exposition par l'API publique et le MCP est additive, et versionnée indépendamment du contrat stable `MinosApi` v1 ([ARCH-0016](ARCH-0016-stable-cli-contract.md), [ARCH-0017](ARCH-0017-mcp-stdio-read-only.md)).

### 2. Un provider Java de production contraint par le snapshot exact

- La composition de production utilise `FingerprintConstrainedJavaProgramGraphProvider`. L'empreinte exacte persistée du projet fait partie de la clé de cache. En cas d'absence dans le cache, chaque source Java que représente le snapshot structuré actif est vérifiée contre sa taille et son SHA-256 persistés avant l'analyse AST.
- Un arbre de travail qui diffère du snapshot actif échoue fermé avec `JAVA_ADVANCED_PROVIDER_SOURCE_DIFFERS_FROM_SNAPSHOT_FINGERPRINT`.

### 3. Des responsabilités décomposées sans changer les revendications

`JavaSourceProgramGraphProvider` reste une façade stable. Découverte et empreinte, analyse AST, CFG, def-use, résolution interprocédurale, taint, émission déterministe du graphe et assemblage des capacités vivent dans des composants ciblés. La décomposition préserve :

- des identifiants de nœuds et d'arêtes déterministes ;
- la provenance du provider ;
- la preuve et la confiance ;
- la sémantique de capacités et de limitations ;
- l'absence de revendication d'attribution par le compilateur à partir de données AST issues de la seule analyse syntaxique.

### 4. Une évolution du backend soumise à la mesure

Le cache `ProgramGraph` en mémoire reste le backend candidat tant que des profils de performance ne prouvent pas un goulot qui exige une autre conception. Ni ANN ni cache `ProgramGraph` en base ne sont introduits sans un tel profil. [BE-0089](BE-0089-recherche-semantique-optionnelle-locale-et-heuristique.md) applique la même discipline à l'ANN de la recherche sémantique.

### 5. Le provider Java de référence et ses limites

MINOS livre un provider Java de référence, fondé sur les API publiques d'AST (arbre syntaxique) du compilateur du JDK. Ce provider :

1. analyse seulement les fichiers `.java` représentés par le snapshot structuré actif ;
2. confine tous les chemins de source à la racine du projet enregistré ;
3. analyse toutes les unités de source requises en une seule opération, qui échoue en bloc (fail-closed) ;
4. dérive le flot de contrôle et le def-use local de la structure de l'AST ;
5. dérive le flot interprocédural des arguments et des retours seulement quand un nom simple de méthode et une arité désignent exactement une méthode du projet ;
6. dérive les chemins de sécurité seulement des règles explicites du § 1.9, locales au projet ;
7. publie chaque capacité seulement quand les faits de graphe correspondants sont présents ;
8. conserve ses limitations partout où l'attribution de type, les appels externes, les champs, les points fixes de boucle ou le comportement à l'exécution ne sont pas prouvés ;
9. garde toute sortie avancée reconstructible et subordonnée au snapshot structuré actif.

Il ne fait **aucune** attribution implicite du compilateur sur le classpath complet et ne revendique donc aucune résolution de surcharge ou de type qu'il n'a pas établie. Un nœud d'AST observé dans la source est `FACTUAL`, avec `OriginType.AST`. Une arête produite par l'analyse est `DERIVED`, avec une confiance explicite, une `Evidence` et `OriginType.DERIVED_BY_MINOS`. Aucun chemin statique n'est promu en fait d'exécution.

Le sidecar reste pris en charge et composable. Un analyseur Java plus fort peut remplacer ou compléter ce provider sans changer le contrat `ProgramGraphProvider`.

Périmètre : modèle et SPI du graphe, sa composition, ses analyses, le provider Java avancé de `minos-application`, et les surfaces API, CLI et MCP qui les publient. Hors périmètre : un provider avancé pour TypeScript ou Python ; les profils de capacités des providers d'indexation ([ARCH-0064](ARCH-0064-coeur-agnostique-du-langage-et-de-l-indexeur.md), [BE-0091](BE-0091-providers-scip-polyglottes-livres-dans-le-paquet.md)).

## Do's and Don'ts

### Do

- Garder le snapshot persisté comme autorité, et n'analyser que les fichiers `.java` qu'il représente, confinés à la racine du projet.
- Marquer tout flux local dérivé de `READS` ou `WRITES` comme potentiel, avec `EXECUTION_ORDER_NOT_PROVEN`.
- Marquer les nœuds d'AST `FACTUAL` et les arêtes d'analyse `DERIVED`, avec confiance et `Evidence`.
- Rejeter, à la composition, les collisions d'identifiant stable dont le contenu diffère.
- Borner l'analyse interprocédurale et signaler cycles et troncature.
- Déclarer `SECURITY_RULES_SUPPLIED_BY_ANALYZED_REPOSITORY` sur toute réponse construite sur des règles lues dans le dépôt analysé.
- Composer en production `FingerprintConstrainedJavaProgramGraphProvider`, et échouer fermé quand l'arbre de travail diffère du snapshot actif.
- Garder `JavaSourceProgramGraphProvider` comme façade mince sur des composants ciblés.

### Don't

- Ne pas produire de CFG exact, de def-use exact ni d'annotation de sécurité sans `ProgramGraphProvider` capable, ni les inférer d'heuristiques syntaxiques dans le cœur.
- Ne pas faire du CPG une seconde source de vérité persistée.
- Ne pas présenter les chemins de sécurité comme des vulnérabilités ni comme une preuve exhaustive, ni retirer un chemin parce qu'un sanitizer est déclaré.
- Ne pas revendiquer de résolution de surcharge ou de type non établie, ni deviner un classpath.
- Ne jamais promouvoir un chemin statique en fait d'exécution.
- Ne pas recréer un provider Java monolithique.
- Ne pas introduire d'ANN ni de cache `ProgramGraph` en base sans profil de performance qui démontre un goulot.

## Consequences

### Positive

- Une installation par défaut fournit de vrais faits Java avancés, en local, et le sidecar reste un point d'extension net.
- Les consommateurs distinguent capacités indisponibles, dérivées et factuelles, prouvées depuis la même composition de production que l'API, la CLI, l'IDE et le MCP.
- L'analyse sur des sources périmées est empêchée, pas seulement documentée.
- Les snapshots et les providers existants restent compatibles.

### Negative

- La résolution interprocédurale est volontairement prudente : nom et arité seulement. Le def-use local n'est pas un moteur SSA complet, les champs et les appels externes ne sont pas modélisés, et les arêtes d'exception du CFG sont conservatrices. Les limitations le disent.
- Le flot de sécurité reste à l'intérieur d'une méthode et dépend des règles fournies.
- La validation de l'empreinte exacte ajoute un hachage des sources à chaque absence dans le cache.
- Il y a plus de classes ciblées et de tests à garder synchronisés.

### Risks

- Un lecteur peut prendre un fait dérivé pour un comportement observé. La nature, la confiance et les limitations jointes réduisent ce risque ; les retirer d'une sortie impose de réexaminer la décision.
- L'analyse reste bornée : un résultat tronqué l'annonce, mais n'est pas complet.
- Les règles de sécurité viennent du dépôt analysé. Un dépôt hostile peut omettre ses sources et n'obtenir aucun chemin ; la limitation le déclare, sans le compenser.

### Réversibilité

Analyse du 2026-12-22 : les graphes sont reconstructibles, donc changer de modèle, de provider ou de cache ne migre aucune donnée persistée. Le coût porte sur les surfaces : retirer une limitation ou présenter comme exact un fait dérivé changerait le sens de réponses publiques, et exigerait un ADR qui remplace celui-ci.

## Compliance and Enforcement

### Automated Enforcement

Gates :

- `scripts/quality/check-vertical-decomposition-consistency.py` et `scripts/quality/check-advanced-provider-consistency.py`, lancés par `scripts/remediation/check-post-mne.py` (job `invariants`) : façade `JavaSourceProgramGraphProvider` d'au plus 80 lignes, qui délègue à `JavaProgramGraphEngine` sans `TreeScanner`, `JavacTask`, `MessageDigest` ni `Files.readAllBytes`, composants ciblés du provider Java, `ProgramGraphService` qui n'ajoute pas lui-même `INTERPROCEDURAL_DATA_FLOW`, pipeline déterministe, cache contraint par l'empreinte, portée JaCoCo, tests verticaux API, CLI et MCP, clé de cache de la SPI, limitations (`ADVANCED_PROGRAM_SIDECAR_STALE_SNAPSHOT`, `ADVANCED_PROGRAM_FACTS_PROVIDER_ASSERTED`) et contrôle SHA-256 du sidecar.
- `scripts/quality/check-java-ast-provider-consistency.py` : constantes du provider Java, documentation et cet ADR. Le job `invariants` de `.github/workflows/pr-ci.yml` le lance par son auto-test, qui l'évalue d'abord sur le dépôt, et par `scripts/remediation/check-post-mne.py` ; les scripts `run-final` des jalons M22 à M26 l'appellent aussi.

Tests, par `./mvnw verify` :

- `JavaSourceProgramGraphProviderTest` (`minos-application`) : précision et rappel sur fixtures contrôlées, échec fermé hors Java ou sur erreur de syntaxe, sécurité jamais revendiquée sans règles explicites.
- `ProgramGraphSecurityRulesProvenanceTest` (`minos-application`) : la limitation des règles du dépôt est déclarée par les trois analyses ; un sanitizer marque le chemin sans le retirer.
- `ProgramGraphComposerLimitationsTest` (`minos-application`) : la troncature déclare ses causes.
- `ProgramGraphAnalysisTest` (`minos-bootstrap`) : `cpgCompositionRejectsConflictingStableIds`, et flux potentiel explicite dérivé des relations.
- `ProgramGraphPerformanceQualificationTest` (`minos-bootstrap`) : source modifiée refusée, cache contraint par l'empreinte.

Aucune règle Archgate : la décision porte sur le contenu des graphes produits. Une règle textuelle n'exigerait que la présence de chaînes, ce que les gates font déjà.

### Manual Enforcement

- Une capacité avancée n'est publiée que par un provider capable, s'appuie sur des faits présents et garde ses limitations.

## References

- Spécification courante : [`program-graph-et-architecture`](../../../openspec/specs/program-graph-et-architecture/spec.md) ; vue : [dossier de la capacité](../diagrams/capacites/program-graph-et-architecture.md).
- Documentation : [`advanced-program-provider.md`](../../developer/advanced-program-provider.md), [`java-advanced-provider.md`](../../developer/java-advanced-provider.md).
- Preuves d'acceptation : [`M22_EXECUTION.md`](../../project/roadmap/M22_EXECUTION.md), [`M28_EXECUTION.md`](../../project/roadmap/M28_EXECUTION.md).
- Décisions liées : [SEC-0070](SEC-0070-code-non-fiable-confinement-et-indexation-distante.md) et [SEC-0071](SEC-0071-plan-de-controle-d-equipe-embarque.md) (autres parts de l'ADR-0036).
- Remplace : [ADR-0028](../../project/history/adr/0028-capability-honest-program-graph-and-bounded-advanced-analysis.md) (§ 1), [ADR-0036](../../project/history/adr/0036-fail-closed-production-boundaries-and-measured-program-graph.md) § 1 et § 2 (§ 2 à § 4), [BE-0030](../../project/history/adr/BE-0030-java-ast-reference-provider-with-explicit-capability-limits.md) (§ 5).
