# Design

**Profil :** complet, un gate change.

## Contexte

Constat AUD-SEC-23 de l'audit `docs/project/audits/2026-11-15/`. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `fab1f6661`. Aucun test exécuté pour cette spécification.

| Fait | Preuve |
|---|---|
| Seul nom autorisé : `DOCKERHUB_USERNAME` | `scripts/quality/check-workflow-pins.py:170` |
| Une entrée est lue par `ENV_ENTRY`, clé limitée à lettres, chiffres, `_` et `-` | `scripts/quality/check-workflow-pins.py:172` |
| La règle ne vaut que pour un workflow lancé par une pull request | `scripts/quality/check-workflow-pins.py`, `find_secret_violations` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Garantie plus forte que la règle | `docs/developer/supply-chain.md:305` : aucun secret hors `DOCKERHUB_USERNAME` | `scripts/quality/check-workflow-pins.py:632` | groupe 1 |

## Exigences couvertes

`controles-de-fusion` › Un env de job ou de workflow ne référence que l'identifiant Docker Hub : D1, D2.

## Objectifs et non-objectifs

Objectif : aucun jeton remonté au niveau d'un job n'échappe au gate. Non-objectif : lire tout YAML.

## Responsabilités et frontières des composants

Seule la lecture d'un `env:` de job ou de workflow change dans `check-workflow-pins.py`. Aucune étape de CI nouvelle.

## Sections non applicables

Modèle de domaine, persistance, transactions, observabilité, performance, migration : non applicables, le gate lit des
fichiers et rend un verdict. Sécurité : le gate lit des noms de secrets, jamais une valeur.

## Contrats d'interface

Un refus s'écrit `<workflow>:<ligne>: <raison>`, code 1, comme les autres règles du garde.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Activité ou décision | flowchart (activité) | Quand une ligne d'un `env:` de job est-elle refusée ? | Qualité et gouvernance | `controles-de-fusion` › Un env de job ou de workflow ne référence que l'identifiant Docker Hub | dossier `controles-de-fusion` |
| Composants | — | Non applicable : aucun composant ni appel nouveau | — | — | — |
| Séquence nominale et refus | — | Non applicable : un gate ou un script, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, statut, schéma ni module ne change | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### Quand une ligne d'un env de job est-elle refusée ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `controles-de-fusion` › Un env de job ou de workflow ne référence que l'identifiant Docker Hub

```mermaid
flowchart TD
  L(["Ligne d'un env de job ou de workflow"]) --> E{"Entrée lisible, clé et valeur sur la ligne ?"}
  E -->|"non"| KO(["Refusée, fichier et ligne"])
  E -->|"oui"| S{"Référence un secret ?"}
  S -->|"non"| OK(["Acceptée"])
  S -->|"oui"| D{"Seul secret DOCKERHUB_USERNAME, sous ce nom ?"}
  D -->|"oui"| OK
  D -->|"non"| KO
```

## Décisions

- **D1.** [Décision] Juger la référence et le nom ensemble : la variable `DOCKERHUB_USERNAME` ne porte que `secrets.DOCKERHUB_USERNAME`. Toutes les références de la ligne sont lues, pas la première seule. Écarté : la référence seule, qui laisserait donner l'identifiant sous un nom trompeur.
- **D2.** [Décision] Refuser toute ligne qui n'est pas une entrée lisible : clé hors lettres, chiffres, `_` et `-`, clé complexe `?`, échappement, valeur sur plusieurs lignes, ancre, alias, étiquette ou collection, `env:` écrit en ligne (hors `{}`) ou tenu par une expression, qu'un secret y soit visible ou non. Un accès `secrets['NOM']` ou au contexte `secrets` entier est lu comme une référence autre que l'identifiant, donc refusé. Écarté : un lecteur YAML, la bibliothèque standard n'en a pas.

## Qualification des capacités

Qualifié quand l'auto-test est vert sous Windows et Linux.

## Risques et compromis

Une valeur multi-ligne ou un `env:` en ligne sans secret est refusé au niveau d'un job ou d'un workflow : aucun workflow n'en contient, et le message dit quoi écrire.

## Vérification

`python scripts/quality/test_check_workflow_pins.py`, `python scripts/quality/check-workflow-pins.py`, puis `run_gates.py`.

## Documentation durable à mettre à jour

`docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, dossier `controles-de-fusion`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › Un env de job ou de workflow ne référence que l'identifiant Docker Hub | les quatre scénarios | D1, D2 | 1.1 à 1.3 | `scripts/quality/test_check_workflow_pins.py` : `test_a_token_under_the_name_of_the_identifier_is_refused`, `test_the_identifier_under_another_name_is_refused`, `test_a_line_the_gate_cannot_read_after_the_identifier_is_refused`, `test_an_env_that_is_not_a_block_of_entries_is_refused`, `test_the_docker_hub_identifier_of_each_real_job_env_is_judged_by_its_reference` |

## Questions ouvertes

Aucune.
