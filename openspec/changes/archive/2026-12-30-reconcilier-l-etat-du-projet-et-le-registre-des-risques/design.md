# Design

**Profil :** complet, un gate change.

## Contexte

Constats AUD-DOC-03, AUD-DOC-04, AUD-DOC-05 et AUD-DOC-14 (plan) de la vérification du 27 décembre 2026 de l'audit `docs/project/audits/2026-11-15/`, versionnée par la branche `docs/versionner-la-verification-du-27-12`. Motivation : voir `proposal.md`.

## État vérifié au HEAD

[Existant vérifié] au commit `010973bbd`.

| Fait | Preuve |
|---|---|
| L'état du projet se dit mis à jour le 13 octobre 2026 ; son titre daté le plus récent est du 25 décembre | `docs/project/governance/STATUS.md:3`, `:193` |
| Il ne dit rien des sprints 30 et 31, fusionnés par les PR #951 et #956 | même fichier ; commits de fusion |
| La feuille de route demande de fusionner la PR #956 et compte 126 constats fermés sur 130 | `docs/project/governance/ROADMAP.md:9`, `:21`, `:44`, `:147`, `:152`, `:244` |
| PR #956 fusionnée, tête de l'historique | commit `010973bbd` |
| R-23 et R-24 en qualification ; en-tête qui l'annonce encore ; R-25 dit ouvert dans l'en-tête et clos dans le tableau | `docs/architecture/risks/register.md:20-21`, `:5`, `:7`, `:42` |
| Condition de clôture : qualification de la tête exacte, puis fusion | `docs/architecture/risks/register.md:72` |
| Le workflow `Post-228 Hardening Invariants` n'existe pas | `register.md:69` ; aucune occurrence dans `.github/` |
| Suivi de l'audit : sections des sprints 1 à 21 et 23 | `docs/project/audits/2026-11-15/SUIVI.md` |
| Tableaux de sprint : 19 à 26, 28, 30 à 32 | `docs/project/sprints/` |
| Le plan de l'explorateur dit « Aucun lot n'est implémenté » ; ses trois changements sont archivés le 14 novembre 2026 | `docs/project/roadmap/explorateur-vectoriel-2026-11/README.md:3` ; `openspec/changes/archive/` |
| Le gate passe avec tous ces défauts | `python scripts/docs/check-current-docs.py`, code 0 |

**Preuves de clôture de R-23 et R-24.** PR #229, tête `c24b58b5a94bd50d2b0bfad43a783a38d0ae5e27`, fusion `580f0906bd0b8b2b33cea2dae9a0880b6e1c6813`, contrôles verts sur Ubuntu 24.04 et Windows Server 2022. R-23 : `ProviderWriteQuotaSupervisorTest#lossOfVisibilityIsAContainmentBreach`, sous POSIX. R-24 : `WindowsAppContainerWorkerSandboxBackendTest#realWindowsSandboxUsesAppContainerJobLimitsAndBlocksNetworkHostWriteAndPrivateRegistryWrite`. **Limite de R-24** : aucun test ne dépasse réellement le budget de fichiers privés ; le plan et le texte du lanceur sont seuls contrôlés.

**Fusion des sprints récents.** 22 : #939 · suites 21 et 22 : #941 · 23 : #945 · 24 : #946 · 25 : #947 · 26 : #948 · 28 : #950 · 30 : #951 · 31 et 32 : #956. Les sprints 27 et 29 n'ont pas de tableau : leurs changements sont passés aux sprints 30 et 32.

## Écarts

| Écart | Source A | Source B | Suite proposée |
|---|---|---|---|
| Date et contenu de l'état du projet | `STATUS.md` | fusions jusqu'à #956 | 2.1 |
| Constats ouverts : 4 ou 31 | `ROADMAP.md` | vérification du 27 décembre | 2.2 |
| Statut de R-23, R-24 et R-25 | en-tête et tableau du registre | fusion de la PR #229, ligne R-25 | 2.3 |
| Sprints 22, 24 à 26, 28, 30 à 32, et 33 à 39 de la campagne en cours | `docs/project/sprints/` | `SUIVI.md` | 2.4 |
| Lots de l'explorateur | plan | archive OpenSpec | 2.5 |

AUD-SEC-25 et AUD-PERF-19 ont leur correctif sur `main` depuis la PR #956, mais restent comptés à traiter jusqu'à la prochaine vérification.

## Exigences couvertes

- `controles-de-fusion` › Le registre des risques ne garde ni statut transitoire ni workflow absent : D1, D5
- `controles-de-fusion` › L'état du projet n'est pas daté avant sa section la plus récente : D2
- `controles-de-fusion` › Le suivi d'audit nomme chaque sprint qui a un tableau : D3, D4

## Objectifs et non-objectifs

Objectif : chacun de ces retards rougit la CI au lieu d'attendre un audit. Non-objectif : juger par script si la prose est vraie.

## Responsabilités et frontières des composants

Les trois validateurs s'ajoutent à `check-current-docs.py`, appelés depuis `evaluate`, à côté de la règle des risques ouverts qui lit déjà le même tableau. Aucune étape de CI nouvelle.

## Sections non applicables

Modèle de domaine, états, persistance, transactions, sécurité, observabilité, performance, migration : non applicables, le gate lit des fichiers versionnés et rend un verdict.

## Contrats d'interface

Refus : document, ligne ou titre, valeur lue, code 1, comme les règles existantes.

## Diagrammes

### Vues du changement

| Vue | Type réel | Question traitée | Parties montrées | Exigences (capacité › titre) | Destination durable |
|---|---|---|---|---|---|
| Composants | flowchart (composants) | Quel document d'état est comparé à quelle source ? | Qualité et gouvernance, documentation | les trois exigences | dossier `controles-de-fusion`, vue « Quels fichiers la règle des documents courants lit-elle ? » à compléter |
| Activité ou décision | flowchart (activité) | Quand un document d'état est-il refusé ? | Qualité et gouvernance | les trois exigences | dossier `controles-de-fusion` |
| Séquence nominale et refus | — | Non applicable : un gate, l'activité la remplace | — | — | — |
| Domaine, États, Persistance, Packages | — | Non applicable : aucun type, schéma ni module ne change ; le statut d'un risque est du texte | — | — | — |
| Cas d'utilisation, Déploiement, Contexte externe | — | Non applicable : aucune commande, aucun processus ni système externe nouveau | — | — | — |

### Quel document d'état est comparé à quelle source ?

Type : flowchart (vue de composants, adaptation UML) · Portée : cible · Exigences : `controles-de-fusion` › Le registre des risques ne garde ni statut transitoire ni workflow absent ; › L'état du projet n'est pas daté avant sa section la plus récente ; › Le suivi d'audit nomme chaque sprint qui a un tableau

```mermaid
flowchart LR
  CCD["check-current-docs.py"]
  subgraph etat["Documents d'état"]
    REG["register.md : risques actifs"]
    STATUS["STATUS.md : en-tête et titres"]
    SUIVI["audits/**/SUIVI.md : titres de sprint"]
  end
  subgraph sources["Sources comparées"]
    WF[".github/workflows/"]
    SPR["docs/project/sprints/SPR-n/"]
  end
  CCD --> REG
  CCD --> STATUS
  CCD --> SUIVI
  CCD --> WF
  CCD --> SPR
```

L'état du projet est comparé à lui-même : son en-tête contre ses titres.

### Quand un document d'état est-il refusé ?

Type : flowchart (activité, adaptation UML) · Portée : cible · Exigences : les mêmes

```mermaid
flowchart TD
  S(["evaluate"]) --> R{"Tableau des risques actifs lu, sans statut transitoire ?"}
  R -->|"non"| KO(["Refus : document, ligne ou titre, valeur"])
  R -->|"oui"| W{"Chaque workflow cité existe ?"}
  W -->|"non"| KO
  W -->|"oui"| D{"En-tête daté, pas avant le titre le plus récent ?"}
  D -->|"non"| KO
  D -->|"oui"| P{"Chaque SPR-n a sa section Sprint n ?"}
  P -->|"non"| KO
  P -->|"oui"| OK(["Accepté"])
```

## Décisions

- **D1.** [Décision] Deux formules transitoires seulement, les formes constatées ; « Mitigé », « Résiduel », « Assumé » et « Accepté jusqu'au » restent libres. Écarté : une liste fermée de statuts, qui imposerait de réécrire les dix autres lignes.
- **D2.** [Décision] Seuls les titres `##` datent le contenu : le corps cite des échéances futures.
- **D3.** [Décision] Le suivi de l'audit reste la source de la fusion, comme l'écrit déjà la page des sprints. C'est un écart avec l'exploration, qui prévoyait de modifier l'exigence de cette page : le constat vient du suivi, non de la page.
- **D4.** [Décision] La section d'un sprint est exigée dès que son tableau existe : la pull request qui apporte le tableau apporte la section, dont le résultat se complète à l'archivage. Une campagne FURY écrit le tableau de tous ses sprints dès son départ : les sections 33 à 39 entrent donc avec la règle, et ce changement passe en dernier pour ne pas rougir les autres.
- **D5.** [Décision] Propriétaire, 28 décembre 2026 : R-23 et R-24 sont clos, avec la limite écrite pour R-24. R-11 reste ouvert.
- **D6.** [Décision] L'état du projet est rendu exact par une section sur les sprints 22 à 32 et une sur les sprints 33 à 39, qui renvoient au suivi pour le détail. Écarté : le réduire, hors du constat.
- **D7.** [Décision] Le nombre de constats de la feuille de route se recompte dans la dernière vérification présente dans la branche au moment de la réalisation ; 119 fermés sur 150 est la valeur du 27 décembre. Les constats traités par la campagne sont « implémentés », pas fermés : seule une vérification les ferme. Sans cette vérification dans la branche, le décompte existant garde sa date et le reste est nommé.

Primitives cherchées : `open_risk_rows`, `literal_gate.check` et `STRUCTURED_MUTATIONS` existent ; aucune dépendance nouvelle.

## Qualification des capacités

Qualifiée quand l'auto-test est vert sous Linux par la CI et sous Windows en local. La clôture de R-24 ne qualifie pas le dépassement réel du budget de fichiers privés.

## Risques et compromis

- Une campagne qui écrit un tableau sans section rougit → voulu ; le refus nomme le sprint.
- Une autre pull request met le suivi à jour avant celle-ci → la tâche complète seulement ce qui manque.
- Une fois la règle de date en place, tout titre `##` daté ajouté à `STATUS.md` oblige à avancer l'en-tête → voulu.
- Les repères exigés par d'autres gates (`#227`, `#228`, SHA, ruleset) sont dans les textes réécrits → les chercher avant d'éditer, rejouer les gates listés.

## Vérification

`python scripts/docs/check-current-docs.py --self-test`, `python scripts/quality/check-current-docs-vertical-extension.py --self-test`, `python scripts/remediation/check-post228-hardening.py`, puis `python .claude/scripts/run_gates.py`. Non vérifié : les journaux des contrôles de la PR #229 ne sont plus tous consultables ; la clôture repose sur leur verdict et sur les tests relus.

## Documentation durable à mettre à jour

`docs/project/governance/STATUS.md`, `docs/project/governance/ROADMAP.md`, `docs/architecture/risks/register.md`, `docs/project/audits/2026-11-15/SUIVI.md`, `docs/project/audits/README.md`, `docs/project/roadmap/explorateur-vectoriel-2026-11/README.md`, `docs/developer/quality-gates.md`, dossier `docs/architecture/diagrams/capacites/controles-de-fusion.md` et son index.

## Traçabilité

| Exigence (capacité › titre) | Scénario | Conception ou diagramme | Tâche | Test ou preuve |
|---|---|---|---|---|
| `controles-de-fusion` › Le registre des risques ne garde ni statut transitoire ni workflow absent | Statut transitoire ; Workflow absent ; Tableau illisible | D1, activité | 1.1, 1.2 | `STRUCTURED_MUTATIONS` de `check-current-docs.py`, rejouées par `--self-test` |
| idem | Dépôt après correction | D5 | 2.3 | `check-current-docs.py` |
| `controles-de-fusion` › L'état du projet n'est pas daté avant sa section la plus récente | En-tête en retard ; En-tête sans date | D2, activité | 1.1, 1.2 | mutations de la règle de date, rejouées par `--self-test` |
| idem | Date dans le corps | D2 | 2.1 | `check-current-docs.py` |
| `controles-de-fusion` › Le suivi d'audit nomme chaque sprint qui a un tableau | Sprint sans section | D4, activité | 1.1, 1.2 | mutations de la règle de sprint (section retirée, numéro préfixe), rejouées par `--self-test` |
| idem | Sprint écarté ; Dossier d'une autre forme | D3, D4 | 2.4 | relecture ; `check-current-docs.py` |

## Questions ouvertes

Aucune.
