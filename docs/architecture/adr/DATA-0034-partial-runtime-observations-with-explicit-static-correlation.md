---
id: DATA-0034
title: "Conserver les observations runtime partielles séparées des faits statiques et corrélées à un snapshot exact"
domain: data
rules: false
---

# Conserver les observations runtime partielles séparées des faits statiques et corrélées à un snapshot exact

## Context

Une trace d'exécution montre ce que le code a réellement fait : symboles exécutés, appels, lignes couvertes. Elle complète l'analyse statique, qui lit le code sans l'exécuter. MINOS doit la rendre utile pour connaître la couverture observée, les chemins les plus fréquentés (« hot paths ») et les appels réels.

Une trace est cependant toujours partielle. L'outil qui la collecte, son instrumentation, sa fenêtre de temps, son environnement et les chemins exercés la limitent. Deux erreurs sont donc à éviter :

- présenter la trace comme exhaustive ferait de l'absence d'un événement une fausse preuve de non-exécution ;
- écrire ces événements dans le snapshot statique brouillerait l'identité, la provenance et les capacités qualifiées des fournisseurs.

### Critères de décision

1. Une observation partielle n'est jamais présentée comme une vérité complète. Ce critère prime.
2. Le snapshot structuré reste la seule autorité sur les faits statiques.
3. Aucune surface conçue pour la lecture n'écrit.

### Alternatives

Écartées par la décision du 2026-07-29 :

- **Marquer une trace comme complète** — écarté : la preuve est insuffisante et ne se transpose pas d'un collecteur à l'autre.
- **Ajouter les appels observés au snapshot statique** — écarté : deux autorités et deux temporalités seraient mélangées.
- **Résoudre une ambiguïté par le premier symbole trouvé** — écarté : le résultat ne serait pas fiable et dépendrait de l'ordre.
- **Exposer l'import par MCP** — écarté : une surface conçue en lecture seule modifierait l'état implicitement.
- **Évincer silencieusement des sessions** — écarté : une preuve disparaîtrait sans décision de l'opérateur.

## Decision

**Statut : acceptée (2026-07-29).** Origine : jalon M26 (observations d'exécution).

1. Le seul format d'entrée est `minos-runtime-observation-v1` : un TSV UTF-8 strict, versionné et borné.
2. Toute session déclare l'UUID du projet, le snapshot exact, la fenêtre de temps, le collecteur et sa version, l'environnement et `completeness=PARTIAL`. Aucune déclaration `COMPLETE` n'est acceptée.
3. Les observations `SYMBOL_EXECUTION`, `CALL` et `LINE_COVERAGE` portent des références neutres vis-à-vis des fournisseurs, avec un nombre d'exécutions et des durées bornés.
4. La corrélation consulte le snapshot actif sans le modifier. Elle cherche par clé exacte, puis par nom qualifié, puis par fichier et ligne. Les états `RESOLVED`, `AMBIGUOUS` et `UNRESOLVED` restent visibles, et aucun choix arbitraire n'est effectué.
5. Les sessions acceptées sont immuables, alignées sur un snapshot, vérifiées par SHA-256, publiées atomiquement et conservées dans un magasin local borné. Aucune session n'est évincée implicitement.
6. Les rapports déclarent `OBSERVED_PARTIAL` et `exhaustive=false`. Une absence signifie `NOT_OBSERVED_IN_SELECTED_PARTIAL_SESSIONS`, c'est-à-dire « non observé dans les sessions partielles sélectionnées ».
7. La CLI porte l'import explicite. Les trois outils MCP (`minos_runtime_sessions`, `minos_runtime_report`, `minos_runtime_symbol`) sont strictement en lecture seule.
8. Les traces ne promeuvent jamais une capacité statique : graphe de contrôle (CFG), définitions et usages (def-use), flux de données interprocédural, sécurité ou toute autre.

Périmètre : modèle et port des observations (`minos-engine`), import, corrélation et rapports (`minos-application`), magasin local (`minos-storage`), commande `runtime` de la CLI et outils MCP. Hors périmètre : la collecte des traces, faite par un outil externe et opérée séparément.

## Do's and Don'ts

### Do

- Refuser toute entrée qui n'est pas du `minos-runtime-observation-v1` valide et dans ses bornes.
- Écrire `completeness=PARTIAL` dans chaque session, `OBSERVED_PARTIAL` et `exhaustive=false` dans chaque rapport.
- Montrer les corrélations ambiguës et non résolues à côté des corrélations résolues.
- Refuser une session déjà enregistrée dont le contenu a changé.
- Passer par la CLI pour importer.

### Don't

- Ne pas accepter une session qui se déclare `COMPLETE`.
- Ne pas modifier le snapshot actif pendant la corrélation.
- Ne pas choisir arbitrairement entre plusieurs symboles candidats.
- Ne pas exposer l'import par MCP.
- Ne pas évincer une session sans décision de l'opérateur.
- Ne pas déduire une capacité statique (CFG, def-use, flux de données interprocédural, sécurité) d'une trace.

## Consequences

### Positive

- Les observations sont exploitables sans affaiblir la confiance dans les faits statiques.
- Les observations d'un ancien snapshot restent auditables, sans être fusionnées avec le snapshot actif.
- Un autre collecteur ou un autre magasin peut implémenter les mêmes contrats sans modifier la découverte des projets ni l'autorité des snapshots.

### Negative

- Les ratios et les hot paths valent pour les sessions sélectionnées, jamais pour l'application entière.
- L'utilisateur doit opérer lui-même un collecteur : MINOS importe un contrat et ne déploie pas d'agent universel.
- Un même identifiant de session ne peut pas être réutilisé avec un contenu différent.
- Un magasin plein refuse une nouvelle session tant que l'opérateur n'a pas fait de place.

### Risks

- Un lecteur peut prendre un symbole non observé pour du code mort. Le libellé de l'absence et `exhaustive=false` réduisent ce risque ; un rapport qui les omettrait impose de réexaminer la décision.

### Réversibilité

Les sessions vivent à part : les supprimer ne touche aucun snapshot. Retirer la commande `runtime` ou les outils MCP romprait en revanche des surfaces publiques versionnées. Accepter un jour des traces complètes demanderait une nouvelle version du format et une décision qui définit la preuve exigée.

## Compliance and Enforcement

### Automated Enforcement

- `scripts/quality/check-runtime-dynamic-consistency.py`, exécuté par `scripts/remediation/check-post-mne.py` (job `invariants`) :
  - il interdit à `RuntimeIntelligenceService` toute publication (`.publish(`) et tout usage de `ProviderCapability` ou de `ProjectDiscoveryService` ;
  - il interdit `minos_runtime_import` dans tous les fichiers du catalogue MCP ;
  - il exige que cet ADR, le suivi du jalon M26 et les guides citent `minos-runtime-observation-v1` et `OBSERVED_PARTIAL`, et que cet ADR cite `NOT_OBSERVED_IN_SELECTED_PARTIAL_SESSIONS`.
- `RuntimeObservationModelTest` (`minos-engine`), `RuntimeIntelligenceServiceTest` (`minos-application`) et `FileRuntimeObservationStoreTest` (`minos-storage`) : refus d'une session non partielle ou mal alignée, corrélation, immuabilité et capacité du magasin.

### Manual Enforcement

- Un nouveau rapport d'exécution déclare son caractère partiel.
- Aucune donnée d'exécution n'entre dans le snapshot structuré.

## References

- Jalon : [`M26_EXECUTION.md`](../../project/roadmap/M26_EXECUTION.md).
- Guides : [utilisateur](../../user/runtime-intelligence.md), [développeur](../../developer/runtime-dynamic-intelligence.md).
- Décisions liées : [ARCH-0017](ARCH-0017-mcp-stdio-read-only.md) (MCP en lecture seule), [ARCH-0072](ARCH-0072-graphe-de-programme-honnete-sur-ses-capacites.md) (capacités du graphe de programme).
- Mise en œuvre et qualification : [fiche DATA-0034](../../project/history/adr/mise-en-oeuvre/DATA-0034.md).
