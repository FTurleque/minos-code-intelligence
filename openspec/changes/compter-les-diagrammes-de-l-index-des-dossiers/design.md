# Design

**Profil :** complet, un gate change.

## Contexte

Constats AUD-QUA-34 et AUD-QUA-35 de l'audit `docs/project/audits/2026-11-15/`. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `fab1f6661`. Aucun test exécuté pour cette spécification.

| Fait | Preuve |
|---|---|
| Le gate n'exige de l'index que son existence | `scripts/docs/check-capability-dossiers.py:627-628` |
| Il lit déjà les blocs Mermaid de chaque vue | `scripts/docs/check-capability-dossiers.py:531-544` |
| L'auto-test du gate sémantique évalue d'abord le dépôt | `scripts/quality/literal_gate.py:314-317` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Décompte périmé | index : 10 et 11 | dossiers : 15 et 12 blocs | groupe 1 |
| Exécution du gate sémantique | BE-0089 : aucun workflow | `.github/workflows/pr-ci.yml:368` | groupe 2 |

## Exigences couvertes

`controles-de-fusion` › L'index des dossiers donne le nombre réel de diagrammes : D1, D2.

## Objectifs et non-objectifs

Objectif : une vue ajoutée sans mise à jour de l'index rougit la CI. Non-objectif : juger la colonne « Vues dessinées ».

## Responsabilités et frontières des composants

Une fonction de plus dans `check-capability-dossiers.py`, appelée depuis `check`. Aucune étape de CI nouvelle.

## Sections non applicables

Modèle de domaine, persistance, transactions, sécurité, observabilité, performance, migration : non applicables, le gate lit des fichiers versionnés et rend un verdict.

## Contrats d'interface

Un refus nomme le dossier, le nombre annoncé et le nombre compté, code 1.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Activité ou décision | flowchart (activité) | Quand l'index est-il refusé ? | Qualité et gouvernance | `controles-de-fusion` › L'index des dossiers donne le nombre réel de diagrammes | dossier `controles-de-fusion` |
| Composants | — | Non applicable : aucun composant ni appel nouveau | — | — | — |
| Séquence nominale et refus | — | Non applicable : un gate ou un script, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, statut, schéma ni module ne change | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### Quand l'index est-il refusé ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `controles-de-fusion` › L'index des dossiers donne le nombre réel de diagrammes

```mermaid
flowchart TD
  D(["Dossier de capacité"]) --> L{"Une seule ligne dans l'index ?"}
  L -->|"non"| KO(["Refusé, dossier nommé"])
  L -->|"oui"| N{"Nombre annoncé égal aux blocs Mermaid ?"}
  N -->|"non"| KO
  N -->|"oui"| OK(["Accepté"])
  I(["Ligne de l'index"]) --> F{"Dossier existant ?"}
  F -->|"non"| KO
  F -->|"oui"| L
```

## Décisions

- **D1.** [Décision] Le gate compte les blocs Mermaid sous `## Vues`. Écarté : retirer la colonne, qui dit au lecteur l'ampleur d'un dossier.
- **D2.** [Décision] Une ligne absente, en double, sans dossier ou au nombre illisible est refusée : le contrôle ne passe jamais faute d'avoir lu.
- **D3.** [Décision] BE-0089 désigne le job `invariants` de `pr-ci.yml` et les scripts `run-final`, sans numéro de ligne.

## Qualification des capacités

Qualifié quand l'auto-test est vert sous Windows et Linux.

## Risques et compromis

Chaque vue ajoutée demande de changer un nombre de l'index : c'est l'effet voulu, le message donne la valeur attendue.

## Vérification

`python scripts/docs/test_check_capability_dossiers.py`, `python scripts/docs/check-capability-dossiers.py`, `python scripts/quality/check-semantic-retrieval-consistency.py --self-test`, `archgate check`, puis `run_gates.py`.

## Documentation durable à mettre à jour

Index et dossier `controles-de-fusion`, `docs/developer/openspec-detailed-uml.md`, `docs/developer/quality-gates.md`, BE-0089.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › L'index des dossiers donne le nombre réel de diagrammes | les trois scénarios | D1, D2 | 1.1 à 1.3 | à écrire |

## Questions ouvertes

Aucune.
