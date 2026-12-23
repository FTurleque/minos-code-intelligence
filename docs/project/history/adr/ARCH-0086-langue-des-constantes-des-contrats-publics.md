---
id: ARCH-0086
title: "Écrire en anglais les constantes nouvelles des contrats publics et figer les valeurs françaises de la v1"
domain: architecture
rules: false
---

# Écrire en anglais les constantes nouvelles des contrats publics et figer les valeurs françaises de la v1

> **Archivé le 2026-12-23** : Superseded by [ARCH-0016](../../../architecture/adr/ARCH-0016-stable-cli-contract.md) (points 10 à 13), qui consolide la décision sans en changer le sens. Ce document est conservé pour l'historique ; il n'est plus lu par Archgate.

- **Statut** : Superseded
- **Date** : 2026-11-17
- **Remplacé par** : [ARCH-0016](../../../architecture/adr/ARCH-0016-stable-cli-contract.md), points 10 à 13

## Context

Un contrat public publie des constantes : des valeurs d'énumération et des codes d'erreur que les clients comparent mot pour mot. Trois surfaces versionnées publient les mêmes énumérations de `minos-application` sous leur nom Java : l'API HTTP `/api/v1/` de l'explorateur (`minos-explorer`), l'API Java `com.minos.api.SemanticExplorationApi` et la sortie JSON de `minos semantic projection`.

Or le contrat v1 mêle deux langues. Huit valeurs sont en français :

| Champ | Valeurs françaises | Type |
|---|---|---|
| état de projection | `ABSENTE`, `PRETE`, `PERIMEE`, `ECHOUEE` | `SemanticProjectionService.State` |
| divergence entre l'index et la source | `IDENTIQUE`, `DIFFERENTE`, `SOURCE_INTROUVABLE`, `NON_COMPARABLE` | `SemanticCorpusQueryService` |

L'état d'index, les refus de préparation, les modes de recherche, les natures de score, la nature de document et les codes d'erreur sont en anglais.

Une surface publique de MINOS est versionnée et additive : un client écrit contre la v1 lit les mêmes valeurs tant que la v1 est servie. Le contrat HTTP annonce qu'un changement incompatible publie un nouveau préfixe à côté de `/api/v1/`.

### Critères de décision

1. Un client de la v1 ne casse pas. Ce critère prime.
2. L'écart de langue ne grandit plus.
3. Aucune surface supplémentaire n'est à tester et à documenter sans besoin.

### Alternatives

Étudiées dans le design du changement `trancher-la-langue-du-contrat-de-l-explorateur` (2026-11-17), à côté de l'option A retenue :

- **Option B, publier tout de suite un contrat v2 servi à côté de la v1** — écartée : elle double la surface à tester et à documenter.
- **Option C, renommer les huit valeurs dans la v1 avant la première release qui contient l'explorateur** — écartée : elle est contraire à la règle des surfaces versionnées et additives, et touche trois contrats.

## Decision

**Statut : acceptée (2026-11-17).** Origine : choix de l'option A par le propriétaire, constat AUD-QUA-03 de l'audit du 2026-11-15.

1. Toute constante nouvelle d'un contrat public de MINOS (valeur d'énumération sérialisée, code d'erreur) s'écrit en anglais, en majuscules, mots séparés par `_`.
2. Les huit valeurs françaises du contrat v1 de l'explorateur forment une liste close. Aucune n'est ajoutée, renommée ni retirée tant que la v1 est servie. Un test de contrat par surface tient, champ par champ, les valeurs sérialisées, et la liste close d'une taille affirmée.
3. Leur équivalent anglais n'est publié que par la version suivante du contrat, quel que soit le motif de cette version : préfixe `/api/v2/` pour l'API HTTP, valeurs additionnelles pour l'API Java et la CLI.
4. Une erreur de l'API de l'explorateur porte un `code` pris dans une liste fermée tenue par un test. Son `message` est un diagnostic anglais destiné au développeur. La page de l'explorateur traduit le `code` par un libellé français et n'affiche jamais `message`.

Périmètre : constantes sérialisées par les contrats publics de MINOS, et page de l'explorateur. Hors périmètre : le renommage d'une valeur dans la v1 et la publication d'une v2 au seul motif de la langue, tous deux exclus par cette décision.

## Do's and Don'ts

### Do

- Écrire en anglais toute valeur nouvelle d'une énumération sérialisée par une surface publique.
- Tenir les valeurs sérialisées de chaque champ par un test de contrat dans le module de la surface.
- Traduire un code d'erreur dans la page, par une table de libellés.

### Don't

- Ne pas renommer, retirer ni ajouter une valeur française dans le contrat v1.
- Ne pas afficher `error.message` dans la page de l'explorateur.
- Ne pas émettre un code d'erreur absent de la liste fermée.

## Consequences

### Positive

- Aucun client de la v1 ne casse, et l'écart de langue ne grandit plus.
- Une dérive des valeurs sérialisées fait échouer un test, qui nomme le champ et la valeur.

### Negative

- Le contrat v1 reste bilingue tant qu'aucune v2 n'existe.

### Risks

- Une v2 publiée pour un autre motif doit reprendre les huit valeurs en anglais. La liste close du test de contrat le rappelle.

### Réversibilité

La règle pour les constantes nouvelles se change par un ADR, mais une constante déjà publiée garde son nom jusqu'à la version suivante de son contrat. Le retour arrière ne touche donc que les constantes à venir.

## Compliance and Enforcement

### Automated Enforcement

- Tests de contrat, dans les jobs `Verify` Ubuntu et Windows :
  - `ExplorerContractValuesTest` (`minos-explorer`) : valeurs sérialisées, liste close des huit valeurs françaises et liste fermée des codes d'erreur ;
  - `SemanticExplorationApiContractTest` (`minos-api`) et `SemanticProjectionCommandLineTest` (`minos-cli`) : valeurs sérialisées par ces surfaces.
- `ExplorerErrorCode` (`minos-explorer`) porte les codes d'erreur, et `ExplorerApi.Answer.error` ne reçoit que ce type : une réponse hors liste ne compile pas.
- `scripts/quality/check-explorer-front.py`, qui exécute les tests de `minos-explorer/src/test/js/` : chaque code de la liste fermée a un libellé, et `error.message` n'apparaît pas dans la page.

### Manual Enforcement

- Une énumération nouvelle sérialisée par une surface publique est en anglais.

## References

- Changement OpenSpec : `trancher-la-langue-du-contrat-de-l-explorateur` (décisions D1 à D4).
- Guide : [`semantic-explorer.md`](../../../developer/semantic-explorer.md) ; vue : [`exploration-semantique.md`](../../../architecture/diagrams/capacites/exploration-semantique.md).
- Mise en œuvre : [fiche ARCH-0086](mise-en-oeuvre/ARCH-0086.md).
- Décisions liées : [ARCH-0082](../../../architecture/adr/ARCH-0082-surface-http-locale-optionnelle-de-consultation.md) (surface HTTP d'exploration), [ARCH-0018](ARCH-0018-versioned-public-java-api.md) (API Java).
