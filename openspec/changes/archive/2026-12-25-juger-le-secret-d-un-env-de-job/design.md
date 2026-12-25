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
| `env:` d'un conteneur ou d'un service non lu | les étapes du job peuvent le lire | `find_secret_violations` ne lit que l'`env:` du job | groupe 2 |
| Référence d'étape reconnue sous la seule forme `secrets.NOM` | GitHub accepte d'autres écritures | `_step_secrets`, lu aussi par les règles AUD-DEP-05 et AUD-DEP-20 | groupe 3 |
| Garantie plus forte que la règle | `docs/developer/supply-chain.md:305` : aucun secret hors `DOCKERHUB_USERNAME` | `scripts/quality/check-workflow-pins.py:632` | groupe 1 |

## Exigences couvertes

`controles-de-fusion` › Un env de job ou de workflow ne référence que l'identifiant Docker Hub : D1, D2.
`controles-de-fusion` › L'env d'un conteneur ou d'un service de job suit la règle de l'env de job : D3.
`controles-de-fusion` › Toute référence au contexte secrets compte comme un secret reçu par l'étape : D4.

## Objectifs et non-objectifs

Objectif : aucun jeton remonté au niveau d'un job n'échappe au gate. Non-objectif : lire tout YAML.

## Responsabilités et frontières des composants

Seule la lecture des secrets change dans `check-workflow-pins.py` : `env:` de job, de workflow, de conteneur et de service,
et références d'une étape. Les règles de l'analyse (configuration du scanner, relecture écrite) lisent les étapes par la
même fonction. Aucune étape de CI nouvelle.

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
  L(["Ligne d'un env de workflow, de job, de conteneur ou de service"]) --> E{"Entrée lisible, clé et valeur sur la ligne ?"}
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
- **D3.** [Décision] Juger l'`env:` de `container:` et de chaque service comme celui du job. L'`env:` du conteneur est celui des étapes ; la configuration d'un service reste lisible par les étapes, qui partagent le démon Docker du runner. Les `credentials:` sont admis : le runner les écrit dans un dossier temporaire et le supprime après le téléchargement de l'image, avant de créer le conteneur (`src/Runner.Worker/ContainerOperationProvider.cs` de `actions/runner`, `ContainerRegistryLogout`), ce que la règle de déconnexion de Docker Hub exige déjà d'une étape. GitHub ne donne le contexte `secrets` à aucune autre clé d'un conteneur (page « Contexts » de sa documentation). Un `container:` est un nom d'image ou un bloc de clés simples, `services:` un bloc de tels blocs ; en ligne, par alias ou par expression, il est refusé. Écarté : refuser aussi les `credentials:`, qui interdirait une image privée sans protéger un secret que les étapes peuvent lire.
- **D4.** [Décision] Lire toutes les clés d'une étape, script compris, dans le texte brut : un `#` entre guillemets ou dans un bloc est du contenu. Seules les expressions sont lues, un texte qui nomme `secrets` ne compte pas ; une expression écrite dans un commentaire compte, car GitHub la remplace dans un script. Une valeur dont le texte n'est pas visible (alias, ancre, étiquette, caractère échappé) compte comme un secret. Une référence sans nom lisible, contexte entier compris, compte comme `SONAR_TOKEN` pour les règles de l'analyse. Écarté : refuser ces écritures partout, alors qu'un job sans code du dépôt peut recevoir un secret.

## Qualification des capacités

Qualifié quand l'auto-test est vert sous Windows et Linux.

## Risques et compromis

Une valeur multi-ligne ou un `env:` en ligne sans secret est refusé au niveau d'un job ou d'un workflow : aucun workflow n'en contient, et le message dit quoi écrire.

Le mot `secrets` dans une chaîne d'une expression (`hashFiles('secrets/x')`) compte comme une référence : le refus est de
trop, jamais manquant, et ne touche qu'un job qui lance aussi du code du dépôt.

## Vérification

`python scripts/quality/test_check_workflow_pins.py`, `python scripts/quality/check-workflow-pins.py`, puis `run_gates.py`.

## Documentation durable à mettre à jour

`docs/developer/supply-chain.md`, `docs/developer/quality-gates.md`, dossier `controles-de-fusion`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › Un env de job ou de workflow ne référence que l'identifiant Docker Hub | les quatre scénarios | D1, D2 | 1.1 à 1.3 | `scripts/quality/test_check_workflow_pins.py` : `test_a_token_under_the_name_of_the_identifier_is_refused`, `test_the_identifier_under_another_name_is_refused`, `test_a_line_the_gate_cannot_read_after_the_identifier_is_refused`, `test_an_env_that_is_not_a_block_of_entries_is_refused`, `test_the_docker_hub_identifier_of_each_real_job_env_is_judged_by_its_reference` |
| `controles-de-fusion` › L'env d'un conteneur ou d'un service de job suit la règle de l'env de job | les trois scénarios | D3 | 2.1 à 2.3 | même auto-test : `test_the_env_of_a_container_or_of_a_service_is_judged_like_the_env_of_the_job`, `test_the_registry_credentials_of_a_container_or_of_a_service_are_accepted`, `test_a_container_or_services_the_gate_cannot_read_is_refused` |
| `controles-de-fusion` › Toute référence au contexte secrets compte comme un secret reçu par l'étape | les trois scénarios | D4 | 3.1 à 3.3 | même auto-test : `test_every_form_of_a_reference_counts_as_a_secret_received_by_the_step`, `test_a_mapping_of_a_step_that_is_not_a_block_of_plain_entries_counts_too`, `test_a_secret_written_in_the_script_of_a_step_counts`, `test_a_step_that_only_names_secrets_receives_none`, `test_the_token_is_recognized_in_every_form_of_its_reference`, `test_an_action_that_receives_the_token_in_another_form_needs_a_review_too`, `test_the_analysis_token_of_the_repository_is_seen_in_every_form` |

## Questions ouvertes

Aucune.
