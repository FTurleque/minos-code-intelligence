# Design

**Profil :** complet, un comportement exécutable change.

## Contexte

`ProjectIgnoreRules` est partagé par la découverte, l'empreinte et les copies de travail des providers.

## État vérifié au HEAD

[Existant vérifié] au commit `245520876`.

| Fait | Preuve |
|---|---|
| La forme stricte a un budget cumulé | `minos-engine/src/main/java/com/minos/source/ProjectIgnoreRules.java:50` |
| La forme de l'index n'en a pas | `minos-engine/src/main/java/com/minos/source/ProjectIgnoreRules.java:85-86` |
| La découverte et l'empreinte la chargent | `minos-engine/src/main/java/com/minos/discovery/ProjectIgnorePolicy.java:54` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Deux formes, une seule bornée | recherche documentaire | indexation | corrigé par ce changement |

## Exigences couvertes

- decouverte-et-negociation › L'évaluation des règles d'exclusion tient dans un budget cumulé à l'indexation : voir Traitements et Décisions.

## Objectifs et non-objectifs

Borner le coût cumulé sans changer aucun verdict.

## Responsabilités et frontières des composants

`minos-engine` porte le budget et la remise du refus (`reportingRefusal`) ; les parcours de `minos-runtime-local` et `minos-provider-scip` l'utilisent.

## Modèle de domaine et invariants

Non applicable : aucun type de domaine, port ni record public ne change.

## Traitements et interactions

Chaque évaluation dépense des étapes ; le dépassement lève un refus que le parcours rend à son appelant.

## États et transitions

Non applicable : aucun cycle de vie ne change.

## Contrats d'interface

Message fixe : `The ignore rules of the project cost too much to evaluate; simplify them`.

## Persistance et intégrité

Non applicable : aucune donnée persistée ne change.

## Transactions, concurrence et idempotence

Non applicable : aucune écriture partagée ni verrou ne change.

## Sécurité et isolation

Fail-closed : aucun index partiel n'est promu (DATA-0006).

## Erreurs et reprise

Une `IOException` à message fixe, sans chemin.

## Observabilité

Le refus est le diagnostic.

## Performance et mesure

Budget de 2 000 000 000 d'étapes par instance, quatre fois celui de la recherche documentaire. Mesure sur ce dépôt : sur ce dépôt (23 869 fichiers), la découverte dépense environ 18 millions d'étapes et l'empreinte environ 5 millions, moins de 1 % du budget.

## Compatibilité, migration et retour arrière

Aucun verdict ne change sous la limite.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui dépend de qui ? | parcours, règles | decouverte-et-negociation › L'évaluation des règles d'exclusion tient dans un budget cumulé à l'indexation | dossier decouverte-et-negociation |
| Séquence nominale et refus | sequenceDiagram (UML) | remplacée par la vue d'activité : la règle est un compteur | - | - | - |
| Activité ou décision | flowchart (activité) | Quand l'évaluation des règles est-elle refusée ? | parcours, règles | decouverte-et-negociation › L'évaluation des règles d'exclusion tient dans un budget cumulé à l'indexation | dossier decouverte-et-negociation |
| Domaine | - | Non applicable : rien de tel ne change | - | - | - |
| États | - | Non applicable : rien de tel ne change | - | - | - |
| Persistance | - | Non applicable : rien de tel ne change | - | - | - |
| Packages | - | Non applicable : rien de tel ne change | - | - | - |
| Cas d'utilisation | - | Non applicable : rien de tel ne change | - | - | - |
| Déploiement | - | Non applicable : rien de tel ne change | - | - | - |
| Contexte externe | - | Non applicable : rien de tel ne change | - | - | - |

### Qui dépend de qui ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant et cible · Exigences : decouverte-et-negociation › L'évaluation des règles d'exclusion tient dans un budget cumulé à l'indexation

```mermaid
flowchart TB
  providers["minos-provider-scip et minos-runtime-local : copies et sondes"] --> rules["minos-engine : ProjectIgnoreRules"]
  discovery["minos-engine : découverte et empreinte"] --> rules
```

Aucune dépendance nouvelle entre modules.

### Quand l'évaluation des règles est-elle refusée ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : decouverte-et-negociation › L'évaluation des règles d'exclusion tient dans un budget cumulé à l'indexation

```mermaid
flowchart TD
  chemin(["Chemin à juger"]) --> depense["Étapes ajoutées au total de l'instance"]
  depense --> limite{"total au-delà du budget ?"}
  limite -->|"oui"| refus["Refus à message fixe"]
  limite -->|"non"| verdict["Verdict inchangé"]
```

Le budget compte des étapes : un même arbre donne la même réponse.

## Décisions

### D1 — Budget plus large qu'en recherche

[Décision] La découverte réévalue les mêmes chemins avec une seule instance.

### D2 — Pas d'arrêt sur interruption pour l'index

[Décision] Ce comportement de la forme stricte n'est pas étendu ici.

## Qualification des capacités

Qualifiée, identique sous Windows et Linux.

## Risques et compromis

[Très grand dépôt aux règles nombreuses] → refus actionnable ; la préparation écarte sans expression les règles dont le texte littéral est absent.

## Vérification

`ProjectIgnoreRulesHostileInputTest` ; tests de découverte et d'empreinte du module.

## Documentation durable à mettre à jour

Dossier `decouverte-et-negociation.md`, notes de version.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| decouverte-et-negociation › L'évaluation des règles d'exclusion tient dans un budget cumulé à l'indexation | Budget dépassé | Activité | 1.2 | `minos-engine/src/test/java/com/minos/source/ProjectIgnoreRulesHostileInputTest.java#theIndexRefusesBeyondABudgetSharedByAllThePaths` |
| decouverte-et-negociation › L'évaluation des règles d'exclusion tient dans un budget cumulé à l'indexation | Refus rendu par le parcours | Activité | 1.2 | `minos-engine/src/test/java/com/minos/source/ProjectIgnoreRulesHostileInputTest.java#theRefusalOfAWalkIsHandedOverAsTheFailureItIs` |

## Questions ouvertes

Aucune.
