# Design

**Profil :** complet, un gate change.

## Contexte

Constat AUD-DEP-22 de l'audit `docs/project/audits/2026-11-15/`. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `13af5ebb1`. Aucun test exécuté pour cette spécification.

| Fait | Preuve |
|---|---|
| L'expression de `Verify` est `${{ github.ref != 'refs/heads/main' }}` | `.github/workflows/pr-ci.yml:480` |
| L'étape Maven de la release n'a pas de `cache-read-only` | `.github/workflows/release-windows.yml:130-134` |
| La release exige avant la CI réussie de son commit exact | `.github/workflows/release-windows.yml:84-94` |
| Le garde découpe déjà jobs et étapes et reconnaît `pull_request` | `scripts/quality/check-workflow-pins.py:180`, `:218`, `:466` |
| Les listes d'exception existantes refusent une entrée périmée | `DOCKER_LOGIN_KEPT` de `scripts/quality/check-workflow-pins.py` |

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Exception de la release | `supply-chain.md` : `Verify` est le seul à écrire | `.claude/rules/workflows-ci.md` : hors `release-windows.yml` | groupe 2 |
| Raison de l'exception, relue le 2026-12-24 | D2 : la release exige la CI réussie du même commit, donc l'entrée de `Verify` existe | `.github/workflows/release-windows.yml:84` : seuls `windows-installer.yml` et `windows-in-place-upgrade.yml` sont exigés, en lecture seule du cache ; le run de `Verify` n'est pas contrôlé | Exception inchangée ; raison exacte écrite dans `MAVEN_CACHE_WRITERS` et `supply-chain.md` |

## Exigences couvertes

`controles-de-fusion` › Seul le contrôle Verify de main écrit le cache Maven : D1 à D3.

## Objectifs et non-objectifs

Objectif : une régression de la règle rougit la CI. Non-objectif : prouver qu'une entrée du cache est complète.

## Responsabilités et frontières des composants

Une fonction de plus dans `check-workflow-pins.py`, appelée depuis `check`. Aucun gate ni étape de CI nouveau.

## Sections non applicables

Modèle de domaine, persistance, transactions, observabilité, performance, migration : non applicables, le gate lit des
fichiers et rend un verdict. Sécurité : la règle ne lit aucun secret ; GitHub cloisonne déjà les entrées par référence.

## Contrats d'interface

Un refus s'écrit `<workflow>:<ligne>: <raison>`, code 1, comme les autres règles du garde.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Qui lit et qui écrit le cache ? | Qualité et gouvernance, Distribution | `controles-de-fusion` › Seul le contrôle Verify de main écrit le cache Maven | dossier `controles-de-fusion` |
| Activité ou décision | flowchart (activité) | Quand une étape est-elle refusée ? | Qualité et gouvernance | idem | dossier `controles-de-fusion` |
| Séquence nominale et refus | — | Non applicable : gate, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, statut, schéma ni module ne change | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### Qui lit et qui écrit le cache ?

Type : flowchart (vue de composants, adaptation UML) · Portée : existant ; pointillé : cible · Exigences : `controles-de-fusion` › Seul le contrôle Verify de main écrit le cache Maven

```mermaid
flowchart LR
  subgraph QG["Qualité et gouvernance"]
    PR["pr-ci.yml, job Verify"]
    GATE["check-workflow-pins.py"]
    AUTRES["Autres workflows Maven"]
  end
  subgraph DIST["Distribution"]
    REL["release-windows.yml"]
  end
  CACHE[("Cache Maven de main")]
  PR -->|"écrit, sur main seulement"| CACHE
  REL -->|"écrit, exception nommée"| CACHE
  CACHE -->|"lecture seule"| AUTRES
  GATE -.->|"contrôle"| PR
  GATE -.->|"contrôle"| REL
  GATE -.->|"contrôle"| AUTRES
```

Les flèches pointillées sont ce que le changement ajoute : le cache et ses lecteurs ne changent pas.

### Quand une étape est-elle refusée ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : `controles-de-fusion` › Seul le contrôle Verify de main écrit le cache Maven

```mermaid
flowchart TD
  E(["Étape d'un workflow"]) --> S{"setup-java avec cache maven ?"}
  S -->|"oui"| V{"Job Verify de pr-ci.yml ?"}
  V -->|"oui"| X{"Expression exacte sur main ?"}
  X -->|"oui"| OK(["Acceptée"])
  X -->|"non"| KO(["Refusée, fichier et ligne"])
  V -->|"non"| N{"Exception nommée ?"}
  N -->|"oui"| OK
  N -->|"non"| R{"cache-read-only vaut true ?"}
  R -->|"oui"| OK
  R -->|"non"| KO
  S -->|"non"| C{"actions/cache ou cache/save, workflow de pull request ?"}
  C -->|"oui"| KO
  C -->|"non"| OK
```

Une exception qui ne correspond plus à aucune étape est refusée à part, après la lecture de tous les workflows.

## Décisions

- **D1.** [Décision] La règle entre dans `check-workflow-pins.py`, qui lit déjà les étapes. Écarté : un gate de plus à câbler.
- **D2.** [Décision] `release-windows.yml` reste une exception nommée avec sa raison : la release exige la CI réussie du même commit, donc l'entrée complète de `Verify` existe déjà, sauf si GitHub l'a évincée. Écarté : modifier le workflow de release, qui ne se prouve qu'en publiant.
- **D3.** [Décision] Formes lues : `cache: maven` et `cache-read-only` écrits en clair dans le `with:` de l'étape, guillemets admis. Une valeur de `cache` tenue par une expression est refusée. Le contenu d'une action locale n'est pas lu, limite à écrire dans la docstring.

## Qualification des capacités

Qualifié quand l'auto-test est vert sous Windows et Linux.

## Risques et compromis

Un nouveau workflow Maven échoue tant qu'il n'est pas en lecture seule : c'est l'effet voulu, et le message dit quoi écrire.

## Vérification

`python scripts/quality/test_check_workflow_pins.py`, `python scripts/quality/check-workflow-pins.py`, puis `run_gates.py --fast`.

## Documentation durable à mettre à jour

`docs/developer/supply-chain.md` (« Cache Maven des workflows »), `docs/developer/quality-gates.md`, dossier `controles-de-fusion`.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › Seul le contrôle Verify de main écrit le cache Maven | Lecture seule retirée | D1, D3 | 1.1 à 2.2 | `scripts/quality/test_check_workflow_pins.py#RepositoryTest.test_a_maven_cache_of_the_repository_that_is_no_longer_read_only_is_named` |
| `controles-de-fusion` › Seul le contrôle Verify de main écrit le cache Maven | Verify écrit depuis une pull request | D1, D3 | 1.1 à 2.2 | `scripts/quality/test_check_workflow_pins.py#RepositoryTest.test_verify_writing_the_maven_cache_outside_main_is_named` |
| `controles-de-fusion` › Seul le contrôle Verify de main écrit le cache Maven | Cache enregistré par une pull request | D1 | 1.1 à 2.2 | `scripts/quality/test_check_workflow_pins.py#RepositoryTest.test_a_fallback_of_the_repository_that_saves_a_cache_is_named`, `scripts/quality/test_check_workflow_pins.py#MavenCacheTest.test_saving_a_cache_is_refused_only_when_a_pull_request_starts_the_workflow` |
| `controles-de-fusion` › Seul le contrôle Verify de main écrit le cache Maven | Exception périmée | D2 | 1.1 à 2.2 | `scripts/quality/test_check_workflow_pins.py#RepositoryTest.test_a_release_that_no_longer_writes_the_maven_cache_is_a_stale_exception` |
| `controles-de-fusion` › Seul le contrôle Verify de main écrit le cache Maven | Dépôt réel | D1 à D3 | 1.1 à 2.2 | `scripts/quality/test_check_workflow_pins.py#RepositoryTest.test_the_repository_passes_the_gate`, `python scripts/quality/check-workflow-pins.py` |

### Preuves obtenues le 2026-12-24, sous Windows

| Commande | Résultat |
|---|---|
| Auto-test avant la règle (table `MAVEN_CACHE_WRITERS` seule) | échec : 27 sous-cas, tous parmi les tests ajoutés, sur 132 tests |
| Auto-test après la règle | 132 tests verts |
| `python scripts/quality/check-workflow-pins.py` | code 0 (112 actions externes, 30 `runs-on`) |
| Copie temporaire, appel de la règle retiré | auto-test en échec (24 sous-cas) |
| Copie, lecture de la liste périmée retirée | auto-test en échec (4 sous-cas) |
| Copie, `cache-read-only: true` retiré de `m0-java-ci.yml` | gate en échec, ligne 26 nommée |
| Copie, expression de `pr-ci.yml` mise à `false` | gate en échec, ligne 471 nommée |
| Copie, repli de `windows-installer.yml` passé à `actions/cache` | gate en échec, ligne 83 nommée |
| Copie, `cache: maven` retiré de `release-windows.yml` | gate en échec, exception sans objet nommée |
| `python scripts/docs/check-capability-dossiers.py` | 23 dossiers conformes |
| `python .claude/scripts/run_gates.py --fast` | 33 gates sur 33 |
| `python scripts/quality/check-ci-wiring.py` | code 0 |
| `openspec validate --all --strict` | 29 éléments valides, 0 en échec |

La ligne nommée est celle du début de l'étape. L'exécution sous Linux reste à prouver par la CI.

## Questions ouvertes

Aucune.
