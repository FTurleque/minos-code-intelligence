# Design

**Profil :** complet, un gate change.

## Contexte

Constats AUD-QUA-34 et AUD-QUA-35 de l'audit `docs/project/audits/2026-11-15/`. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `fab1f6661`, avant le changement ; décomptes et exécution du gate sémantique relus au commit `8b913ade8`.

| Fait | Preuve |
|---|---|
| Le gate n'exige de l'index que son existence | `scripts/docs/check-capability-dossiers.py:627-628` |
| Il lit déjà les blocs Mermaid de chaque vue | `scripts/docs/check-capability-dossiers.py:531-544` |
| L'auto-test du gate sémantique évalue d'abord le dépôt | `scripts/quality/literal_gate.py:314-317` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Décompte périmé | index : 10 et 11 | dossiers : 16 et 12 blocs au commit `8b913ade8` | groupe 1 |
| Exécution du gate sémantique | BE-0089 au commit `fab1f6661` : aucun workflow | `.github/workflows/pr-ci.yml:368` | corrigé par le commit `80050b243`, vérifié au groupe 2 |

## Exigences couvertes

`controles-de-fusion` › L'index des dossiers donne le nombre réel de diagrammes : D1, D2.

## Objectifs et non-objectifs

Objectif : une vue ajoutée sans mise à jour de l'index rougit la CI. Non-objectif : juger la colonne « Vues dessinées ».

## Responsabilités et frontières des composants

`check-capability-dossiers.py#check_index`, appelée depuis `check`, juge l'index. `#mermaid_starts` compte les blocs pour l'index et pour la règle « un seul diagramme par vue ». Aucune étape de CI nouvelle.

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
  L -->|"oui"| N{"Nombre lisible et égal aux blocs Mermaid sous Vues ?"}
  N -->|"non"| KO
  N -->|"oui"| OK(["Accepté"])
  I(["Index"]) --> U{"Un seul tableau à colonnes Dossier et Diagrammes ?"}
  U -->|"non"| KO
  U -->|"oui, chaque ligne"| F{"Lien lisible vers un dossier existant ?"}
  F -->|"non"| KO
  F -->|"oui"| L
```

## Décisions

- **D1.** [Décision] Le gate compte les blocs Mermaid sous `## Vues`. Un bloc montré dans un autre bloc de code est un exemple et ne compte pas. Écarté : retirer la colonne, qui dit au lecteur l'ampleur d'un dossier.
- **D2.** [Décision] Une ligne absente, en double, sans dossier ou au nombre illisible est refusée, comme un index sans tableau unique à colonnes « Dossier » et « Diagrammes » : le contrôle ne passe jamais faute d'avoir lu.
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
| `controles-de-fusion` › L'index des dossiers donne le nombre réel de diagrammes | les trois scénarios | D1, D2 | 1.1 à 1.3 | `scripts/docs/test_check_capability_dossiers.py` : `test_rule11_refuses_a_stale_count_and_names_both_numbers`, `test_rule11_refuses_a_dossier_without_a_row`, `test_rule11_refuses_two_rows_for_one_dossier`, `test_rule11_refuses_a_row_without_its_dossier`, `test_rule11_refuses_an_unreadable_number`, `test_rule11_refuses_a_row_that_links_to_no_dossier`, `test_rule11_refuses_an_index_without_exactly_one_table`, `test_rules4_and_11_do_not_count_a_diagram_shown_in_an_example`, `test_rule11_reads_both_line_endings_alike` ; dépôt : `scripts/docs/check-capability-dossiers.py` |

## Questions ouvertes

Aucune.
