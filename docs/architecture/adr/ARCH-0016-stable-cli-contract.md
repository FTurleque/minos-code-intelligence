---
id: ARCH-0016
title: "Tenir des contrats publics stables : CLI, API Java, constantes et réponses bornées"
domain: architecture
rules: true
files: ["minos-cli/src/main/java/**/CliExitCodes.java", "docs/user/cli.md"]
---

# Tenir des contrats publics stables : CLI, API Java, constantes et réponses bornées

## Context

Des scripts, des systèmes Java, des agents et des pages web s'appuient sur MINOS. Ils ont besoin d'un comportement qui ne change pas d'une version à l'autre : mêmes formats, mêmes codes de sortie, mêmes valeurs, mêmes résultats d'une interface à l'autre.

- Des outils pilotent MINOS par sa ligne de commande (CLI), qui doit aussi rester honnête sur les opérations réellement disponibles.
- Un système Java qui utiliserait les classes internes casserait à chaque évolution des adaptateurs SCIP, du stockage, de la CLI ou du MCP.
- Le contexte d'un humain ou d'un agent a une taille limitée : une réponse doit rester compacte et prévisible.
- Un contrat publie des constantes, valeurs d'énumération et codes d'erreur, que les clients comparent mot pour mot.

Trois surfaces versionnées publient les mêmes énumérations de `minos-application` sous leur nom Java : l'API HTTP `/api/v1/` de l'explorateur, l'API Java `com.minos.api.SemanticExplorationApi` et la sortie JSON de `minos semantic projection`. Leur contrat v1 mêle deux langues, avec huit valeurs en français :

| Champ | Valeurs françaises | Type |
|---|---|---|
| état de projection | `ABSENTE`, `PRETE`, `PERIMEE`, `ECHOUEE` | `SemanticProjectionService.State` |
| divergence entre l'index et la source | `IDENTIQUE`, `DIFFERENTE`, `SOURCE_INTROUVABLE`, `NON_COMPARABLE` | `SemanticCorpusQueryService` |

### Critères de décision

1. Un client écrit contre un contrat publié ne casse pas. Ce critère prime.
2. Toutes les surfaces donnent le même résultat pour la même question.
3. Une réponse reste bornée, déterministe et explicite sur ce qu'elle omet.
4. Aucune surface supplémentaire n'est à tester et à documenter sans besoin.

### Alternatives

Écartées en juillet 2026 (jalons M4, M9 et M11) :

- **Réécrire dans la CLI des capacités des services internes** — la CLI divergerait de l'API et du MCP.
- **Laisser croire que `minos index` lance un indexeur externe** quand aucun runner, c'est-à-dire aucun lanceur d'indexeur, n'existe — le résultat annoncé serait faux.
- **Laisser les intégrations dépendre des classes internes** — ces classes doivent pouvoir évoluer.
- **Renvoyer implicitement des fichiers entiers ou des graphes non bornés** — le coût et la taille du contexte deviennent imprévisibles.

Langue des constantes, étudiées dans le changement `trancher-la-langue-du-contrat-de-l-explorateur` (2026-11-17) :

- **Publier tout de suite un contrat v2 servi à côté de la v1** — elle double la surface à tester et à documenter.
- **Renommer les huit valeurs dans la v1** — contraire à la règle des surfaces versionnées et additives.

## Decision

**Statut : acceptée (2026-07-24).** Origine : jalon M9 (CLI stabilisée). Réunit aussi BE-0011 (jalon M4, 2026-07-24), ARCH-0018 (jalon M11, 2026-07-24) et ARCH-0086 (choix de l'option A par le propriétaire, constat AUD-QUA-03, 2026-11-17).

Une surface publique délègue au cœur métier, est versionnée et évolue de façon additive.

### CLI

1. La CLI est une surface stable qui délègue au même cœur métier que les autres interfaces. L'administration, l'import SCIP, le statut, la recherche, les symboles, les relations, les tests liés, l'architecture et l'impact utilisent les services existants.
2. Les formats `text` et `json` et les codes de sortie font partie de son contrat. Les erreurs et les limitations sont structurées et déterministes.
3. `minos index` ne simule jamais un runner externe absent. Quand aucun runner qualifié n'est disponible, l'import d'un artefact produit par un fournisseur reste une opération explicite.

### API Java

4. MINOS expose un contrat Java public autour de `MinosApi` et de son implémentation locale, remplaçable derrière le contrat. Il porte une version explicite et couvre les capacités métier déjà stabilisées.
5. Les modèles publics sont séparés des modèles internes et de ceux des fournisseurs.
6. Le contrat évolue de façon additive, ou passe par une nouvelle version explicite.

### Recherche et contexte bornés

7. Les résultats, les profondeurs et les budgets de tokens sont bornés, et les troncatures et limitations sont signalées. Les réponses textuelles et JSON restent compactes et déterministes.
8. La recherche privilégie les extraits et les faits pertinents. La lecture d'un fichier complet est une opération explicite distincte.
9. La CLI, l'API et le MCP conservent ces bornes et ne réimplémentent pas une politique différente.

### Langue des constantes

10. Toute constante nouvelle d'un contrat public (valeur d'énumération sérialisée, code d'erreur) s'écrit en anglais, en majuscules, mots séparés par `_`.
11. Les huit valeurs françaises du contrat v1 de l'explorateur forment une liste close. Aucune n'est ajoutée, renommée ni retirée tant que la v1 est servie. Un test de contrat par surface tient, champ par champ, les valeurs sérialisées, et la liste close d'une taille affirmée.
12. Leur équivalent anglais n'est publié que par la version suivante du contrat, quel que soit le motif de cette version : préfixe `/api/v2/` pour l'API HTTP, valeurs additionnelles pour l'API Java et la CLI. La langue seule ne justifie pas une v2.
13. Une erreur de l'API de l'explorateur porte un `code` pris dans une liste fermée tenue par un test. Son `message` est un diagnostic anglais destiné au développeur. La page de l'explorateur traduit le `code` par un libellé français et n'affiche jamais `message`.

Périmètre : `minos-cli` et sa référence `docs/user/cli.md`, `minos-api`, recherche et contexte de code de `minos-application`, bornes conservées par le MCP, constantes sérialisées par les contrats publics et page de l'explorateur. Hors périmètre : le protocole du plugin IntelliJ ([ARCH-0027](ARCH-0027-intellij-external-client-and-versioned-cli-protocol.md)), le transport MCP ([ARCH-0017](ARCH-0017-mcp-stdio-read-only.md)), la surface HTTP hors langue de ses constantes et codes d'erreur ([ARCH-0082](ARCH-0082-surface-http-locale-optionnelle-de-consultation.md)) et la composition du prompt final d'un modèle de langage, qui revient au consommateur (NEXUS).

## Do's and Don'ts

### Do

- Appeler un service existant depuis toute commande nouvelle ou modifiée.
- Fournir les formats `text` et `json` et un code de sortie documenté dans `docs/user/cli.md`.
- Rendre une erreur ou une limitation structurée, identique pour une même entrée.
- Déclarer une version explicite sur chaque API publique et convertir les modèles internes à la frontière.
- Ajouter une méthode ou un champ sans changer ceux qui existent ; sinon, publier une nouvelle version.
- Donner une limite de résultats, de profondeur et de tokens à toute nouvelle requête, réutiliser les bornes communes et signaler ce qui est tronqué.
- Écrire en anglais toute valeur nouvelle d'une énumération sérialisée, et la tenir par un test de contrat dans le module de la surface.
- Traduire un code d'erreur dans la page de l'explorateur, par une table de libellés.

### Don't

- Ne pas écrire dans la CLI une seconde implémentation d'une capacité des services internes, ni dans une surface une politique de bornes différente.
- Ne pas simuler dans `minos index` un runner externe absent.
- Ne pas changer la valeur d'un code de sortie publié.
- Ne nommer aucun type des adaptateurs SCIP, du stockage local, de la CLI, du MCP ou des classes internes dans une signature publique.
- Ne pas renvoyer implicitement un fichier entier ou un graphe non borné.
- Ne pas renommer, retirer ni ajouter une valeur française dans le contrat v1.
- Ne pas afficher `error.message` dans la page de l'explorateur, ni émettre un code d'erreur absent de la liste fermée.

## Consequences

### Positive

- Les scripts et les intégrations s'appuient sur un comportement cohérent, sans divergence entre surfaces ni couplage au stockage ou à SCIP.
- Un consommateur peut budgéter son contexte et ne reçoit pas de réponse volumineuse sans l'avoir demandée.
- L'écart de langue ne grandit plus, et une dérive des valeurs sérialisées fait échouer un test qui nomme le champ et la valeur.

### Negative

- Un format, un code de sortie ou une constante publiés ne se corrigent plus librement.
- Les modèles publics doublent une partie des modèles internes, et une conversion s'écrit pour chaque donnée exposée.
- Une réponse bornée peut omettre un élément utile : le consommateur doit lire les troncatures et relancer une requête plus ciblée.
- Le contrat v1 reste bilingue tant qu'aucune v2 n'existe.

### Risks

- La délégation au cœur métier n'est tenue que par la revue. Une commande qui calculerait elle-même un résultat pourrait diverger sans qu'un test le signale.
- Une API publique sans test de contrat pourrait laisser fuir un type interne.
- Le budget de tokens repose sur une estimation tirée de la taille en UTF-8, pas sur le tokenizer d'un modèle. Un écart important avec un modèle cible imposerait de revoir l'estimation, pas le principe des bornes.
- Une v2 publiée pour un autre motif doit reprendre les huit valeurs en anglais. La liste close du test de contrat le rappelle.

### Réversibilité

Un contrat publié ne se retire qu'avec une nouvelle version. La règle de langue se change par un ADR, mais une constante déjà publiée garde son nom jusqu'à la version suivante de son contrat.

## Compliance and Enforcement

### Automated Enforcement

- `CliExitCodesTest` (`minos-cli`), par `./mvnw verify` dans les checks `Verify` : les codes de sortie gardent leurs valeurs publiées.
- Règle Archgate `exit-codes-match-cli-reference` (`ARCH-0016-stable-cli-contract.rules.ts`), par `archgate check --adr ARCH-0016` : refuse un code de `CliExitCodes.java` absent de la section « Codes de sortie » de `docs/user/cli.md`, et un code publié là qu'aucune constante ne déclare. Aucun gate Python ne fait ce contrôle : `CliExitCodesTest` fige les valeurs, pas leur publication.
- `MinosApiContractTest` (`minos-api`), par `./mvnw verify` : la version du contrat est explicite, et les signatures publiques et les composants des modèles publics ne nomment aucun type interne de MINOS.
- `MinosMultiRepositoryApiContractTest`, `AdvancedCodeIntelligenceApiContractTest`, `SemanticCodeIntelligenceApiContractTest` et `SemanticExplorationApiContractTest` (`minos-api`) : tests de contrat des autres API publiques. Seul le dernier est détaillé ici : il tient les valeurs sérialisées du contrat v1.
- `ExplorerContractValuesTest` (`minos-explorer`) : valeurs sérialisées, liste close des huit valeurs françaises et liste fermée des codes d'erreur. `SemanticProjectionCommandLineTest` (`minos-cli`) : valeurs sérialisées par la CLI.
- `ExplorerErrorCode` (`minos-explorer`) porte les codes d'erreur, et `ExplorerApi.Answer.error` ne reçoit que ce type : une réponse hors liste ne compile pas.
- `scripts/quality/check-explorer-front.py`, qui exécute les tests de `minos-explorer/src/test/js/` : chaque code de la liste fermée a un libellé, et `error.message` n'apparaît pas dans la page.
- `CodeSearchCriteria` (`minos-application`) refuse à la construction une profondeur, un nombre d'éléments ou un budget de tokens hors limites. `CodeSearchServiceTest` (`minos-application`) : bornes et troncatures de la recherche.
- Aucun contrôle automatique de la délégation au cœur métier ni du refus de simuler un runner absent.

### Manual Enforcement

- Une commande nouvelle ou modifiée délègue à un service existant, garde les formats `text` et `json` et un code de sortie documenté, et ne simule aucun runner.
- Toute évolution d'une API publique est additive ou passe par une nouvelle version explicite.
- Toute nouvelle requête ou surface est bornée, signale ses troncatures et réutilise la politique commune.
- Une énumération nouvelle sérialisée par une surface publique est en anglais.

## References

- Références utilisateur : [`cli.md`](../../user/cli.md), [`java-api.md`](../../user/java-api.md) ; guide : [`semantic-explorer.md`](../../developer/semantic-explorer.md).
- Vues : [`surfaces-publiques.md`](../diagrams/capacites/surfaces-publiques.md), [`exploration-semantique.md`](../diagrams/capacites/exploration-semantique.md).
- Décisions et contrats des jalons : [`DECISION_M4.md`](../../project/history/milestones/m4/DECISION_M4.md), [`TOKEN_POLICY_AND_BENCHMARK.md`](../../project/history/milestones/m4/TOKEN_POLICY_AND_BENCHMARK.md), [`DECISION_M9.md`](../../project/history/milestones/m9/DECISION_M9.md), [`CLI.md`](../../project/history/milestones/m9/CLI.md), [`DECISION_M11.md`](../../project/history/milestones/m11/DECISION_M11.md), [`API.md`](../../project/history/milestones/m11/API.md).
- Changement OpenSpec : `trancher-la-langue-du-contrat-de-l-explorateur` (décisions D1 à D4).
- Mise en œuvre : [fiche ARCH-0086](../../project/history/adr/mise-en-oeuvre/ARCH-0086.md).
- Remplace : [ARCH-0018](../../project/history/adr/ARCH-0018-versioned-public-java-api.md) (points 4 à 6), [BE-0011](../../project/history/adr/BE-0011-bounded-code-search-context.md) (points 7 à 9), [ARCH-0086](../../project/history/adr/ARCH-0086-langue-des-constantes-des-contrats-publics.md) (points 10 à 13).
