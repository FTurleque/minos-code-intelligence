---
id: ARCH-0016
title: "Stabiliser la CLI comme surface d’exposition du cœur métier"
domain: architecture
rules: true
files: ["minos-cli/src/main/java/**/CliExitCodes.java", "docs/user/cli.md"]
---

# Stabiliser la CLI comme surface d’exposition du cœur métier

## Context

Des scripts et des outils pilotent MINOS par sa ligne de commande (CLI). Ils ont besoin d'un comportement qui ne change pas d'une version à l'autre : mêmes formats de sortie, mêmes codes de sortie, mêmes résultats que les autres interfaces. La CLI doit aussi rester honnête sur les opérations réellement disponibles.

Deux alternatives ont été écartées au jalon M9 (juillet 2026) :

- réécrire dans la CLI des capacités déjà présentes dans les services internes : la CLI divergerait de l'API et du MCP ;
- faire croire que `minos index` lance un indexeur externe quand aucun runner, c'est-à-dire aucun lanceur d'indexeur, n'existe : le résultat annoncé serait faux.

## Decision

**Statut : acceptée (2026-07-24).** Origine : jalon M9 (CLI stabilisée).

La CLI MINOS est une surface stable qui délègue au même cœur métier que les autres interfaces.

- L'administration, l'import SCIP, le statut, la recherche, les symboles, les relations, les tests liés, l'architecture et l'impact utilisent les services existants.
- Les formats `text` et `json` et les codes de sortie font partie du contrat de la CLI.
- Les erreurs et les limitations sont structurées et déterministes.
- `minos index` ne simule jamais un runner externe absent. Quand aucun runner qualifié n'est disponible, l'import d'un artefact produit par un fournisseur reste une opération explicite.

Périmètre : `minos-cli` et sa référence `docs/user/cli.md`. Hors périmètre : le protocole du plugin IntelliJ ([ARCH-0027](ARCH-0027-intellij-external-client-and-versioned-cli-protocol.md)), l'API Java ([ARCH-0018](ARCH-0018-versioned-public-java-api.md)) et le MCP ([ARCH-0017](ARCH-0017-mcp-stdio-read-only.md)).

## Do's and Don'ts

### Do

- Appeler un service existant depuis toute commande nouvelle ou modifiée.
- Fournir les formats `text` et `json` et un code de sortie documenté dans `docs/user/cli.md`.
- Rendre une erreur ou une limitation structurée, identique pour une même entrée.

### Don't

- Ne pas écrire dans la CLI une seconde implémentation d'une capacité des services internes.
- Ne pas simuler dans `minos index` un runner externe absent.
- Ne pas changer la valeur d'un code de sortie publié.

## Consequences

### Positive

- Les scripts et les intégrations s'appuient sur un comportement cohérent, sans divergence avec l'API ou le MCP.

### Negative

- Un format ou un code de sortie publié ne se corrige plus librement : le changer casse les scripts qui le lisent.

### Risks

- La délégation au cœur métier n'est tenue que par la revue. Une commande qui calculerait elle-même un résultat pourrait diverger sans qu'un test le signale.

## Compliance and Enforcement

### Automated Enforcement

- `CliExitCodesTest` (`minos-cli`), par `./mvnw verify` dans les checks `Verify` : les codes de sortie gardent leurs valeurs publiées.
- Règle Archgate `exit-codes-match-cli-reference` (`ARCH-0016-stable-cli-contract.rules.ts`), par `archgate check --adr ARCH-0016` : refuse un code de `CliExitCodes.java` absent de la section « Codes de sortie » de `docs/user/cli.md`, et un code publié là qu'aucune constante ne déclare. Aucun gate Python ne fait ce contrôle : `CliExitCodesTest` fige les valeurs, pas leur publication.
- Aucun contrôle automatique de la délégation au cœur métier ni du refus de simuler un runner absent.

### Manual Enforcement

- Une commande nouvelle ou modifiée délègue à un service existant, garde les formats `text` et `json` et un code de sortie documenté, et ne simule aucun runner.

## References

- Référence utilisateur : [`cli.md`](../../user/cli.md) ; vue : [`surfaces-publiques.md`](../diagrams/capacites/surfaces-publiques.md).
- Décision et contrat du jalon : [`DECISION_M9.md`](../../project/history/milestones/m9/DECISION_M9.md), [`CLI.md`](../../project/history/milestones/m9/CLI.md).
