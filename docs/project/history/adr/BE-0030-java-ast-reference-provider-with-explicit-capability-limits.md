---
id: BE-0030
title: "Livrer un provider Java de référence fondé sur l'AST du JDK, aux limites de capacité explicites"
domain: backend
rules: false
---

# Livrer un provider Java de référence fondé sur l'AST du JDK, aux limites de capacité explicites

> **Archivé le 2026-12-23** : Superseded by [ARCH-0072](../../../architecture/adr/ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md) (§ 5), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-07-28
- **Remplacé par** : [ARCH-0072](../../../architecture/adr/ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md), § 5

## Context

Le graphe de programme de MINOS décrit ce que fait le code au-delà de ses symboles : ordre d'exécution (CFG, graphe de flot de contrôle), circulation des valeurs entre une définition et ses usages (def-use), passage d'arguments entre méthodes, chemins d'une donnée non sûre (taint). Le moteur sépare ce qu'il sait analyser des faits qu'un provider lui fournit réellement ([ARCH-0072](../../../architecture/adr/ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md)).

Un analyseur externe peut fournir ces faits par un fichier local, le sidecar du jalon M21, sans modifier le snapshot structuré. Mais sans ce sidecar, une installation par défaut ne produit aucun fait Java avancé : elle n'a que les relations normalisées.

Deux raccourcis combleraient ce manque au prix de l'honnêteté sur les capacités : déduire les faits avancés des relations existantes, ou annoncer une couverture complète à partir d'une heuristique permissive sur les sources.

### Critères de décision

1. Une capacité n'est publiée que si les faits correspondants existent. Ce critère prime.
2. Une installation par défaut fournit des faits Java avancés, en local, sans autre outil.
3. Un analyseur plus fort peut remplacer ou compléter ce provider sans changer le contrat.

### Alternatives

Étudiées dans la décision du jalon M22 (2026-07-28) :

- **Déduire les capacités avancées des relations du snapshot** — écarté : `CALLS`, `READS` et `WRITES` ne prouvent ni CFG, ni ordre d'exécution, ni def-use, ni liaison des arguments ou des retours, ni taint.
- **Annoncer le support de Java dès que l'analyse syntaxique réussit** — écarté : disposer d'un parseur ne prouve pas chaque capacité avancée.
- **Exiger tout de suite un analyseur Java externe** — écarté comme seule voie : il faut une implémentation de référence locale et utile. Les providers externes restent pris en charge par le sidecar.
- **Lancer l'attribution complète du compilateur sur un classpath deviné (`guessed-classpath`)** — écarté pour la v1 : un classpath deviné ou incomplet transformerait une sémantique non résolue en fausse certitude. Un futur provider peut ajouter l'attribution, seulement avec une provenance explicite du classpath et une qualification.

## Decision

**Statut : acceptée (2026-07-28).** Origine : jalon M22 (intelligence avancée des providers).

MINOS livre un **provider Java de référence** pour le graphe de programme, fondé sur les API publiques d'AST (arbre syntaxique) du compilateur du JDK. Ce provider :

1. analyse seulement les fichiers `.java` représentés par le snapshot structuré actif ;
2. confine tous les chemins de source à la racine du projet enregistré ;
3. analyse toutes les unités de source requises en une seule opération, qui échoue en bloc (fail-closed) ;
4. dérive le flot de contrôle et le def-use local de la structure de l'AST ;
5. dérive le flot interprocédural des arguments et des retours seulement quand un nom simple de méthode et une arité désignent exactement une méthode du projet ;
6. dérive les chemins de sécurité (source, puits, assainisseur) seulement de règles explicites, locales au projet ;
7. publie chaque capacité seulement quand les faits de graphe correspondants sont présents ;
8. conserve ses limitations partout où l'attribution de type, les appels externes, les champs, les points fixes de boucle ou le comportement à l'exécution ne sont pas prouvés ;
9. garde toute sortie avancée reconstructible et subordonnée au snapshot structuré actif.

Le provider ne fait **aucune** attribution implicite du compilateur sur le classpath complet. Il ne revendique donc aucune résolution de surcharge ou de type qu'il n'a pas établie.

Le sidecar reste pris en charge et composable. Un analyseur Java plus fort peut remplacer ou compléter ce provider sans changer le contrat `ProgramGraphProvider`.

### Nature des informations

- Un nœud d'AST observé directement dans la source analysée est `FACTUAL`, avec `OriginType.AST`.
- Une arête produite par l'analyse de flot de contrôle, de def-use, interprocédurale ou de taint est `DERIVED`, avec une confiance explicite, une `Evidence` et `OriginType.DERIVED_BY_MINOS`.
- Aucun chemin statique n'est promu en fait d'exécution.

### Règles de sécurité

La classification de sécurité s'active par le fichier `.minos/java-advanced-provider.properties`. Les noms de méthodes sources, puits et assainisseurs y sont une politique locale explicite. Sans ce fichier, `SECURITY_TAINT` est indisponible.

Périmètre : provider Java du graphe de programme dans `minos-application`. Hors périmètre : TypeScript et Python, que cet ADR ne promeut pas ; le contrat du graphe de programme (ARCH-0072).

## Do's and Don'ts

### Do

- N'analyser que les fichiers `.java` du snapshot structuré actif, confinés à la racine du projet enregistré.
- Analyser toutes les unités de source requises en une seule opération fail-closed.
- Publier une capacité seulement quand ses faits de graphe sont présents, avec ses limitations.
- Marquer les nœuds d'AST `FACTUAL` et les arêtes d'analyse `DERIVED`, avec confiance et `Evidence`.
- Ne résoudre un appel interprocédural que si le nom simple et l'arité désignent exactement une méthode du projet.

### Don't

- Ne pas revendiquer de résolution de surcharge ou de type non établie, ni deviner un classpath.
- Ne jamais promouvoir un chemin statique en fait d'exécution.
- Ne pas rendre `SECURITY_TAINT` disponible sans `.minos/java-advanced-provider.properties`.

## Consequences

### Positive

- Une installation par défaut fournit de vrais faits Java avancés, sans installer d'analyseur séparé.
- Le provider est local et reconstructible ; un changement de source ou de configuration invalide son cache de façon déterministe.
- La précision et le rappel se qualifient sur des fixtures contrôlées.
- Le sidecar reste un point d'extension net pour un analyseur plus fort.

### Negative

- La résolution interprocédurale est volontairement prudente : nom et arité seulement.
- Le def-use local n'est pas un moteur SSA complet (forme où chaque variable n'est affectée qu'une fois).
- Les champs et les appels externes ne sont pas modélisés, et les limitations le disent.
- Les arêtes d'exception du CFG sont conservatrices.
- Le flot de sécurité reste à l'intérieur d'une méthode et dépend des règles fournies.

### Risks

- Un lecteur peut prendre un fait dérivé pour un comportement observé. La nature, la confiance et les limitations jointes réduisent ce risque ; les retirer d'une sortie impose de réexaminer la décision.
- Ajouter l'attribution de type sans provenance du classpath produirait de fausses certitudes : elle demande une qualification propre.

### Réversibilité

Les sorties avancées sont reconstructibles et ne modifient pas le snapshot : retirer ou remplacer le provider ne demande aucune migration. Les capacités correspondantes redeviennent indisponibles, sauf si un sidecar les fournit.

## Compliance and Enforcement

### Automated Enforcement

- `JavaSourceProgramGraphProviderTest` (`minos-application`, lancé par `mvnw verify`) : précision et rappel sur fixtures contrôlées, échec fermé hors Java ou sur erreur de syntaxe, sécurité jamais revendiquée sans règles explicites.
- `scripts/quality/check-java-ast-provider-consistency.py` : constantes du provider, documentation et cet ADR. Seuls `scripts/m22/run-final.ps1`, `scripts/m23/run-final.ps1` et `scripts/m24/run-final.ps1` le lancent, aucun workflow.

### Manual Enforcement

- Toute capacité nouvelle du provider s'appuie sur des faits présents et garde ses limitations.

## References

- Preuves et qualification du jalon : [`M22_EXECUTION.md`](../../roadmap/M22_EXECUTION.md).
- Fonctionnement du provider : [`java-advanced-provider.md`](../../../developer/java-advanced-provider.md).
- Décision liée : [ARCH-0072](../../../architecture/adr/ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md) (graphe de programme honnête sur ses capacités).
